package ma.ensi.messagerie.server;

import ma.ensi.messagerie.server.dao.UtilisateurDAO;
import ma.ensi.messagerie.server.media.TcpMediaRelay;

/** Point d'entrée du serveur. */
public class ServerMain {

    public static void main(String[] args) throws Exception {
        new UtilisateurDAO().resetStatuts();   // personne n'est en ligne au démarrage, même après un arrêt brutal
        ChatServer server = new ChatServer();
        new TcpMediaRelay(server.getAppels()).start(5001);   // audio et vidéo, dans son propre thread
        server.start(5000);                                   // messages : bloque ici tant que le serveur tourne
    }
}