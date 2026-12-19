package ma.ensi.messagerie.server.service;

import ma.ensi.messagerie.common.Packet;
import ma.ensi.messagerie.common.PacketType;
import ma.ensi.messagerie.common.Suppression;
import ma.ensi.messagerie.common.model.Fichier;
import ma.ensi.messagerie.common.model.Message;
import ma.ensi.messagerie.common.model.StatutMessage;
import ma.ensi.messagerie.common.model.TypeMessage;
import ma.ensi.messagerie.server.ChatServer;
import ma.ensi.messagerie.server.dao.FichierDAO;
import ma.ensi.messagerie.server.dao.MessageDAO;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Envoi des messages et des fichiers, historique, livraison des messages reçus hors ligne. */
public class MessageService {

    private static final int TAILLE_MAX = 4000;                   // caractères par message
    private static final long FICHIER_MAX = 10 * 1024 * 1024;     // 10 Mo, comme la contrainte de la base
    private static final Path DOSSIER = Paths.get("uploads");     // dossier des fichiers reçus

    private final MessageDAO messages = new MessageDAO();
    private final FichierDAO fichiers = new FichierDAO();
    private final ChatServer server;

    public MessageService(ChatServer server) {
        this.server = server;
    }

    /**
     * Enregistre le message (et son fichier), le transmet au destinataire s'il est en ligne, et renvoie
     * le message complété. L'expéditeur est celui de la connexion, jamais celui écrit par le client.
     */
    public Message envoyer(Message recu, int expediteurId) throws SQLException, IOException {
        if (recu.getDestinataireId() == expediteurId) {
            throw new IllegalArgumentException("Impossible de s'envoyer un message à soi-même");
        }
        String texte = recu.getContenu() == null ? "" : recu.getContenu().trim();
        if (texte.length() > TAILLE_MAX) {
            throw new IllegalArgumentException("Le message dépasse " + TAILLE_MAX + " caractères");
        }
        Message m;
        if (recu.getFichier() == null) {
            if (texte.isEmpty()) {
                throw new IllegalArgumentException("Le message est vide");
            }
            m = new Message(expediteurId, recu.getDestinataireId(), TypeMessage.TEXTE, texte);
        } else {
            Fichier f = enregistrer(recu.getFichier());
            TypeMessage type = f.estImage() ? TypeMessage.IMAGE : TypeMessage.FICHIER;
            m = new Message(expediteurId, recu.getDestinataireId(), type, texte.isEmpty() ? null : texte);
            m.setFichier(f);
        }
        messages.insert(m);
        if (server.sendTo(m.getDestinataireId(), new Packet(PacketType.MESSAGE, m))) {
            messages.updateStatut(m.getId(), StatutMessage.DISTRIBUE);
            m.setStatut(StatutMessage.DISTRIBUE);
        }
        return m;
    }

    /**
     * Le lecteur a vu sa conversation avec contactId : les messages de contactId deviennent LU,
     * et contactId est prévenu (MESSAGE_STATUS avec l'id du lecteur) pour afficher les ✓✓ bleues.
     */
    public void marquerLus(int lecteurId, int contactId) throws SQLException {
        if (messages.marquerLus(contactId, lecteurId) > 0) {
            server.sendTo(contactId, new Packet(PacketType.MESSAGE_STATUS, lecteurId));
        }
    }

    /**
     * Supprimer pour moi : seul userId ne voit plus le message.
     * Supprimer pour tout le monde : seulement son propre message ; texte et fichier sont effacés,
     * et les deux personnes reçoivent MESSAGE_DELETE pour afficher « Ce message a été supprimé ».
     */
    public void supprimer(int userId, Suppression s) throws SQLException {
        Message m = messages.findById(s.messageId());
        if (m == null || (m.getExpediteurId() != userId && m.getDestinataireId() != userId)) {
            throw new IllegalArgumentException("Message introuvable");
        }
        if (!s.pourTous()) {
            messages.masquer(m.getId(), m.getExpediteurId() == userId);
            return;
        }
        if (m.getExpediteurId() != userId) {
            throw new IllegalArgumentException("Vous ne pouvez supprimer pour tout le monde que vos propres messages");
        }
        if (m.isSupprime()) {
            return;                                          // déjà fait
        }
        if (m.getFichier() != null) {
            String chemin = fichiers.findChemin(m.getFichier().getId());
            try {
                if (chemin != null) {
                    Files.deleteIfExists(Path.of(chemin));   // la photo, le fichier ou le vocal disparaît du disque
                }
            } catch (IOException e) {
                e.printStackTrace();                         // le message est quand même supprimé
            }
        }
        messages.supprimerPourTous(m.getId());
        Packet p = new Packet(PacketType.MESSAGE_DELETE, new Suppression(m.getId(), true));
        server.sendTo(m.getDestinataireId(), p);
        server.sendTo(userId, p);
    }

    /** Le fichier avec son contenu, seulement si l'utilisateur l'a envoyé ou reçu. */
    public Fichier lireFichier(int fichierId, int userId) throws SQLException, IOException {
        if (!fichiers.estAutorise(fichierId, userId)) {
            throw new IllegalArgumentException("Fichier introuvable");
        }
        Path chemin = Paths.get(fichiers.findChemin(fichierId));
        if (!Files.exists(chemin)) {
            throw new IllegalArgumentException("Ce fichier n'est plus sur le serveur");
        }
        Fichier f = fichiers.findById(fichierId);
        f.setDonnees(Files.readAllBytes(chemin));
        return f;
    }

    /** Les 50 messages d'une conversation plus anciens que avantId. */
    public List<Message> historique(int userId, int contactId, long avantId) throws SQLException {
        return messages.historique(userId, contactId, avantId, 50);
    }

    /** Les messages reçus pendant que l'utilisateur était hors ligne, désormais marqués « distribués ». */
    public List<Message> recupererEnAttente(int userId) throws SQLException {
        List<Message> enAttente = messages.enAttente(userId);
        for (Message m : enAttente) {
            messages.updateStatut(m.getId(), StatutMessage.DISTRIBUE);
            m.setStatut(StatutMessage.DISTRIBUE);
        }
        return enAttente;
    }

    /** Écrit le fichier sur le disque du serveur sous un nom aléatoire, puis l'enregistre en base. */
    private Fichier enregistrer(Fichier recu) throws IOException, SQLException {
        byte[] donnees = recu.getDonnees();
        if (donnees == null || donnees.length == 0 || donnees.length > FICHIER_MAX) {
            throw new IllegalArgumentException("Le fichier doit faire entre 1 octet et 10 Mo");
        }
        String nom = nettoyer(recu.getNomOriginal());
        String mime = recu.getTypeMime();
        if (mime == null || mime.isBlank() || mime.length() > 100) {
            mime = "application/octet-stream";
        }
        LocalDate aujourdhui = LocalDate.now();
        Path dossier = DOSSIER.resolve(String.valueOf(aujourdhui.getYear()))
                .resolve(String.format("%02d", aujourdhui.getMonthValue()));
        Files.createDirectories(dossier);
        Path chemin = dossier.resolve(UUID.randomUUID() + extension(nom));   // jamais le nom choisi par le client
        Files.write(chemin, donnees);

        Fichier f = new Fichier(nom, mime, donnees.length);
        f.setDonnees(donnees);                                  // transmis tel quel au destinataire en ligne
        fichiers.insert(f, chemin.toString().replace('\\', '/'));
        return f;
    }

    /** Garde seulement le nom du fichier, sans aucun dossier, 255 caractères au plus. */
    private static String nettoyer(String nom) {
        if (nom == null) {
            return "fichier";
        }
        String court = nom.replace('\\', '/');
        court = court.substring(court.lastIndexOf('/') + 1).trim();
        if (court.isEmpty()) {
            return "fichier";
        }
        return court.length() > 255 ? court.substring(court.length() - 255) : court;
    }

    /** L'extension du nom (".jpg"), seulement si elle ne contient que des lettres et des chiffres. */
    private static String extension(String nom) {
        int point = nom.lastIndexOf('.');
        String ext = point < 0 ? "" : nom.substring(point);
        return ext.matches("\\.[A-Za-z0-9]{1,10}") ? ext.toLowerCase() : "";
    }
}
