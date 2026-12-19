package ma.ensi.messagerie.server.service;

import ma.ensi.messagerie.common.Packet;
import ma.ensi.messagerie.common.PacketType;
import ma.ensi.messagerie.common.model.Appel;
import ma.ensi.messagerie.common.model.StatutAppel;
import ma.ensi.messagerie.common.model.TypeAppel;
import ma.ensi.messagerie.server.ChatServer;
import ma.ensi.messagerie.server.dao.AppelDAO;

import java.security.SecureRandom;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Le cycle de vie des appels : sonnerie, accepté, refusé, sans réponse, terminé.
 * Une seule instance pour tout le serveur ; ses méthodes sont synchronized car plusieurs threads l'appellent.
 */
public class CallManager {

    private static final int SONNERIE_SECONDES = 30;

    private final ChatServer server;
    private final AppelDAO dao = new AppelDAO();
    private final Map<Integer, Appel> appels = new HashMap<>();     // appels en sonnerie ou en cours, par id
    private final Map<Integer, Integer> occupes = new HashMap<>();  // id d'un utilisateur -> id de son appel
    private final ScheduledExecutorService minuteur = Executors.newSingleThreadScheduledExecutor();
    private final SecureRandom hasard = new SecureRandom();

    public CallManager(ChatServer server) {
        this.server = server;
    }

    /** CALL_START : fait sonner le destinataire. Lève IllegalArgumentException si l'appel est impossible. */
    public synchronized void demarrer(int initiateurId, Appel demande) throws SQLException {
        int destinataireId = demande.getDestinataireId();
        if (destinataireId == initiateurId) {
            throw new IllegalArgumentException("Impossible de s'appeler soi-même");
        }
        if (!server.isOnline(destinataireId)) {
            throw new IllegalArgumentException("Ce contact n'est pas connecté");
        }
        if (occupes.containsKey(initiateurId)) {
            throw new IllegalArgumentException("Vous êtes déjà en appel");
        }
        if (occupes.containsKey(destinataireId)) {
            throw new IllegalArgumentException("Ce contact est déjà en appel");
        }
        TypeAppel type = demande.getType() == null ? TypeAppel.AUDIO : demande.getType();
        Appel a = dao.creer(new Appel(initiateurId, destinataireId, type));
        appels.put(a.getId(), a);
        occupes.put(initiateurId, a.getId());
        occupes.put(destinataireId, a.getId());
        server.sendTo(initiateurId, new Packet(PacketType.CALL_STATE, a));    // l'appelant voit « Sonnerie… »
        server.sendTo(destinataireId, new Packet(PacketType.CALL_INVITE, a)); // le destinataire voit Accepter / Refuser
        minuteur.schedule(() -> sansReponse(a.getId()), SONNERIE_SECONDES, TimeUnit.SECONDS);
    }

    /** CALL_ACCEPT : seul le destinataire d'un appel qui sonne peut l'accepter. */
    public synchronized void accepter(int appelId, int userId) {
        Appel a = appels.get(appelId);
        if (a == null || a.getDestinataireId() != userId || a.getStatut() != StatutAppel.EN_ATTENTE) {
            return;
        }
        a.setStatut(StatutAppel.EN_COURS);
        a.setJeton(hasard.nextLong());                   // secret du canal audio/vidéo, envoyé aux deux seulement
        try {
            dao.updateParticipant(appelId, userId, "REJOINT");
            dao.updateStatut(appelId, StatutAppel.EN_COURS);
        } catch (SQLException e) {
            e.printStackTrace();
        }
        envoyerEtat(a);
    }

    /** CALL_REJECT : seul le destinataire d'un appel qui sonne peut le refuser. */
    public synchronized void refuser(int appelId, int userId) {
        Appel a = appels.get(appelId);
        if (a == null || a.getDestinataireId() != userId || a.getStatut() != StatutAppel.EN_ATTENTE) {
            return;
        }
        finir(a, StatutAppel.REFUSE);
    }

    /** CALL_LEAVE : raccrocher (ou annuler pendant la sonnerie). */
    public synchronized void quitter(int appelId, int userId) {
        Appel a = appels.get(appelId);
        if (a == null || (a.getInitiateurId() != userId && a.getDestinataireId() != userId)) {
            return;
        }
        finir(a, a.getStatut() == StatutAppel.EN_COURS ? StatutAppel.TERMINE : StatutAppel.MANQUE);
    }

    /** Le client s'est déconnecté : son appel éventuel se termine. */
    public synchronized void deconnecte(int userId) {
        Integer appelId = occupes.get(userId);
        if (appelId != null) {
            quitter(appelId, userId);
        }
    }

    /** Pour le relais audio/vidéo : vrai si l'appel est en cours, l'utilisateur y participe et le jeton est le bon. */
    public synchronized boolean jetonValide(int appelId, int userId, long jeton) {
        Appel a = appels.get(appelId);
        return a != null && a.getStatut() == StatutAppel.EN_COURS && a.getJeton() == jeton
                && (a.getInitiateurId() == userId || a.getDestinataireId() == userId);
    }

    /** L'autre personne de l'appel, ou null si l'appel est terminé. */
    public synchronized Integer autreParticipant(int appelId, int userId) {
        Appel a = appels.get(appelId);
        return a == null ? null : a.autreParticipant(userId);
    }

    /** Après 30 secondes : si personne n'a répondu, l'appel est manqué. */
    private synchronized void sansReponse(int appelId) {
        Appel a = appels.get(appelId);
        if (a != null && a.getStatut() == StatutAppel.EN_ATTENTE) {
            finir(a, StatutAppel.MANQUE);
        }
    }

    private void finir(Appel a, StatutAppel statut) {
        a.setStatut(statut);
        a.setFin(LocalDateTime.now());
        appels.remove(a.getId());
        occupes.remove(a.getInitiateurId());
        occupes.remove(a.getDestinataireId());
        try {
            dao.updateStatut(a.getId(), statut);
            dao.updateParticipant(a.getId(), a.getInitiateurId(), "PARTI");
            if (statut == StatutAppel.TERMINE) {
                dao.updateParticipant(a.getId(), a.getDestinataireId(), "PARTI");
            } else if (statut == StatutAppel.REFUSE) {
                dao.updateParticipant(a.getId(), a.getDestinataireId(), "REFUSE");
            }
        } catch (SQLException e) {
            e.printStackTrace();                             // l'appel se termine quand même pour les deux
        }
        envoyerEtat(a);
    }

    /** Envoie l'état de l'appel aux deux participants. */
    private void envoyerEtat(Appel a) {
        Packet p = new Packet(PacketType.CALL_STATE, a);
        server.sendTo(a.getInitiateurId(), p);
        server.sendTo(a.getDestinataireId(), p);
    }
}