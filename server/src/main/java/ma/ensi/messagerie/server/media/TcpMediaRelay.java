package ma.ensi.messagerie.server.media;

import ma.ensi.messagerie.common.MediaFrame;
import ma.ensi.messagerie.server.service.CallManager;

import java.io.*;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Relais audio/vidéo de la V1 (port TCP 5001) : renvoie chaque MediaFrame à l'autre personne de l'appel. */
public class TcpMediaRelay {

    private final CallManager appels;
    private final Map<Integer, DataOutputStream> flux = new ConcurrentHashMap<>();   // id utilisateur -> flux vers son client

    public TcpMediaRelay(CallManager appels) {
        this.appels = appels;
    }

    /** Attend les connexions média dans un thread à part (ne bloque pas le serveur). */
    public void start(int port) throws IOException {
        ServerSocket serverSocket = new ServerSocket(port);
        System.out.println("Relais audio/vidéo démarré sur le port " + port);
        Thread attente = new Thread(() -> {
            while (true) {
                try {
                    Socket s = serverSocket.accept();
                    new Thread(() -> servir(s), "media-" + s.getPort()).start();   // un thread par participant
                } catch (IOException e) {
                    e.printStackTrace();
                }
            }
        }, "media-accept");
        attente.setDaemon(true);
        attente.start();
    }

    /** Une connexion média : vérifie l'en-tête, puis relaie les frames jusqu'à la fin de l'appel. */
    private void servir(Socket s) {
        int userId = -1;
        DataOutputStream out = null;
        try (s) {
            s.setTcpNoDelay(true);                           // envoie chaque bloc tout de suite : moins de retard
            s.setSoTimeout(10_000);                          // l'en-tête doit arriver en moins de 10 s
            DataInputStream in = new DataInputStream(new BufferedInputStream(s.getInputStream()));
            out = new DataOutputStream(new BufferedOutputStream(s.getOutputStream()));
            int appelId = in.readInt();
            userId = in.readInt();
            long jeton = in.readLong();
            if (!appels.jetonValide(appelId, userId, jeton)) {
                return;                                      // inconnu, mauvais jeton ou appel fini : refusé
            }
            s.setSoTimeout(0);
            flux.put(userId, out);
            while (true) {
                MediaFrame f = MediaFrame.readFrom(in);
                if (f.senderId() != userId || f.callId() != appelId) {
                    continue;                                // frame usurpée : ignorée
                }
                Integer autre = appels.autreParticipant(appelId, userId);
                if (autre == null) {
                    break;                                   // l'appel est terminé
                }
                DataOutputStream o = flux.get(autre);
                if (o != null) {
                    try {
                        synchronized (o) {                   // un seul écrivain à la fois par flux
                            f.writeTo(o);
                        }
                    } catch (IOException e) {
                        flux.remove(autre, o);               // l'autre est parti : on arrête de lui écrire
                    }
                }
            }
        } catch (IOException e) {
            // appel terminé ou client déconnecté
        } finally {
            if (out != null) {
                flux.remove(userId, out);
            }
        }
    }
}