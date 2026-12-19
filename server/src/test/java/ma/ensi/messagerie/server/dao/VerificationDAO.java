package ma.ensi.messagerie.server.dao;

import ma.ensi.messagerie.common.model.*;
import org.mindrot.jbcrypt.BCrypt;

import java.util.List;

/** Programme de vérification de l'étape 5 : utilise chaque DAO sur la vraie base et affiche le résultat. */
public class VerificationDAO {

    public static void main(String[] args) throws Exception {
        UtilisateurDAO utilisateurs = new UtilisateurDAO();
        MessageDAO messages = new MessageDAO();
        AppelDAO appels = new AppelDAO();

        // 1. Connexion : le compte amine existe et son mot de passe est 1234
        Utilisateur amine = utilisateurs.findByUsername("amine");
        Utilisateur sara = utilisateurs.findByUsername("sara");
        String hash = utilisateurs.findMotDePasse("amine");
        System.out.println("1. Compte trouvé : " + amine + " (id " + amine.getId() + ")");
        System.out.println("   Mot de passe 1234 correct : " + BCrypt.checkpw("1234", hash));
        System.out.println("   Mot de passe 0000 correct : " + BCrypt.checkpw("0000", hash));
        System.out.println("   Compte inconnu : " + utilisateurs.findByUsername("personne"));

        // 2. Liste des contacts
        System.out.println("2. Tous les comptes : " + utilisateurs.findAll());

        // 3. Envoi d'un message, puis lecture de la conversation
        Message m = messages.insert(new Message(amine.getId(), sara.getId(), TypeMessage.TEXTE, "Test de l'étape 5"));
        System.out.println("3. Message enregistré avec l'id " + m.getId());
        List<Message> conversation = messages.historique(amine.getId(), sara.getId(), Long.MAX_VALUE, 50);
        System.out.println("   Conversation amine-sara : " + conversation.size() + " messages");
        for (Message x : conversation) {
            String piece = x.getFichier() == null ? "" : " [fichier : " + x.getFichier().getNomOriginal() + "]";
            System.out.println("   - " + x.getExpediteurId() + " -> " + x.getDestinataireId() + " : " + x.getContenu() + piece);
        }

        // 4. Messages reçus hors ligne par amine
        System.out.println("4. Messages en attente pour amine : " + messages.enAttente(amine.getId()).size());

        // 5. Un appel vidéo accepté puis terminé
        Appel a = appels.creer(new Appel(amine.getId(), sara.getId(), TypeAppel.VIDEO));
        appels.updateParticipant(a.getId(), sara.getId(), "REJOINT");
        appels.updateStatut(a.getId(), StatutAppel.EN_COURS);
        appels.updateStatut(a.getId(), StatutAppel.TERMINE);
        System.out.println("5. Appel enregistré avec l'id " + a.getId() + ", puis terminé");

        System.out.println("Tous les DAO fonctionnent.");
    }
}