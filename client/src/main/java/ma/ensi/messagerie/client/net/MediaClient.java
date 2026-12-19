package ma.ensi.messagerie.client.net;

import ma.ensi.messagerie.common.MediaFrame;

import java.io.*;
import java.net.Socket;
import java.util.function.Consumer;

/** Le canal audio/vidéo d'un appel (port TCP 5001 du serveur). */
public class MediaClient {

    private Socket socket;
    private DataOutputStream out;
    private volatile Consumer<MediaFrame> listener = f -> { };

    /** Se connecte au relais et se présente : appel, utilisateur, jeton reçu dans CALL_STATE. */
    public void open(String hote, int port, int appelId, int userId, long jeton) throws IOException {
        socket = new Socket();
        socket.connect(new java.net.InetSocketAddress(hote, port), 3000);   // 3 s au plus : la fenêtre d'appel ne reste pas figée si le port 5001 est bloqué
        socket.setTcpNoDelay(true);                          // envoie chaque bloc tout de suite : moins de retard
        out = new DataOutputStream(new BufferedOutputStream(socket.getOutputStream()));
        out.writeInt(appelId);
        out.writeInt(userId);
        out.writeLong(jeton);
        out.flush();
        DataInputStream in = new DataInputStream(new BufferedInputStream(socket.getInputStream()));
        Thread reception = new Thread(() -> {
            try {
                while (true) {
                    listener.accept(MediaFrame.readFrom(in)); // appelé dans ce thread, pas dans celui de JavaFX
                }
            } catch (IOException e) {
                // appel terminé
            }
        }, "reception-media");
        reception.setDaemon(true);
        reception.start();
    }

    /** Appelée par le thread du micro (et par celui de la caméra à l'étape 12). */
    public synchronized void sendFrame(MediaFrame f) {
        if (out == null) {
            return;
        }
        try {
            f.writeTo(out);
        } catch (IOException e) {
            close();
        }
    }

    public void setFrameListener(Consumer<MediaFrame> listener) {
        this.listener = listener;
    }

    public void close() {
        try {
            if (socket != null) {
                socket.close();
            }
        } catch (IOException ignored) {
        }
    }
}