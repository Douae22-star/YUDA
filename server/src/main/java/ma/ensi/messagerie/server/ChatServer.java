package ma.ensi.messagerie.server;

import ma.ensi.messagerie.common.Packet;
import ma.ensi.messagerie.server.service.CallManager;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Accepte les clients sur le port TCP et garde la liste des utilisateurs en ligne. */
public class ChatServer {

    private final Map<Integer, ClientHandler> enLigne = new ConcurrentHashMap<>();
    private final ExecutorService pool = Executors.newCachedThreadPool();
    private final CallManager appels = new CallManager(this);   // partagé par tous les clients

    public void start(int port) throws IOException {
        try (ServerSocket serverSocket = new ServerSocket(port)) {
            System.out.println("Serveur démarré sur le port " + port);
            while (true) {
                Socket socket = serverSocket.accept();          // attend un nouveau client
                pool.execute(new ClientHandler(socket, this));  // un thread par client
            }
        }
    }

    public CallManager getAppels() {
        return appels;
    }

    public void register(ClientHandler h) {
        enLigne.put(h.getUtilisateur().getId(), h);
    }

    public void unregister(int userId) {
        enLigne.remove(userId);
    }

    public boolean isOnline(int userId) {
        return enLigne.containsKey(userId);
    }

    /** Envoie à un utilisateur ; false s'il est hors ligne. */
    public boolean sendTo(int userId, Packet p) {
        ClientHandler h = enLigne.get(userId);
        if (h == null) {
            return false;
        }
        h.send(p);
        return true;
    }

    /** Envoie à tous les utilisateurs en ligne. */
    public void broadcast(Packet p) {
        for (ClientHandler h : enLigne.values()) {
            h.send(p);
        }
    }
}