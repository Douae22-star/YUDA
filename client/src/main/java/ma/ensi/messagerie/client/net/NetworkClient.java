package ma.ensi.messagerie.client.net;

import javafx.application.Platform;
import ma.ensi.messagerie.common.Packet;

import java.io.*;
import java.net.Socket;
import java.util.function.Consumer;

/** La connexion du client au serveur (port TCP 5000). */
public class NetworkClient {

    private static final ObjectInputFilter FILTRE =
            ObjectInputFilter.Config.createFilter("ma.ensi.messagerie.common.**;java.base/*;!*");

    private String hote;
    private Socket socket;
    private ObjectOutputStream out;
    private volatile Consumer<Packet> listener = p -> { };
    private volatile Runnable onDeconnexion = () -> { };
    private volatile boolean fermeVolontairement;

    public void connect(String hote, int port) throws IOException {
        this.hote = hote;
        socket = new Socket();
        socket.connect(new java.net.InetSocketAddress(hote, port), 5000);   // 5 s au plus : adresse fausse ou pare-feu = message d'erreur rapide
        out = new ObjectOutputStream(socket.getOutputStream());
        out.flush();                                         // toujours AVANT de créer l'ObjectInputStream
        ObjectInputStream in = new ObjectInputStream(socket.getInputStream());
        in.setObjectInputFilter(FILTRE);
        Thread lecteur = new Thread(() -> lire(in), "lecteur-reseau");
        lecteur.setDaemon(true);                             // s'arrête tout seul quand on ferme l'application
        lecteur.start();
    }

    /** Boucle du thread de lecture : chaque paquet reçu est confié à l'écran affiché. */
    private void lire(ObjectInputStream in) {
        try {
            while (true) {
                Packet p = (Packet) in.readObject();
                Platform.runLater(() -> listener.accept(p)); // l'interface ne se modifie que dans le thread JavaFX
            }
        } catch (IOException | ClassNotFoundException e) {
            if (!fermeVolontairement) {
                Platform.runLater(onDeconnexion);
            }
        }
    }

    public synchronized void send(Packet p) {
        if (out == null) {
            return;                                          // pas encore connecté
        }
        try {
            out.writeObject(p);
            out.reset();
            out.flush();
        } catch (IOException e) {
            close();
            Platform.runLater(onDeconnexion);
        }
    }

    /** L'adresse du serveur, pour ouvrir aussi le canal audio/vidéo. */
    public String getHote() {
        return hote;
    }

    /** Qui reçoit les paquets : l'écran de connexion, puis l'écran principal. */
    public void setListener(Consumer<Packet> listener) {
        this.listener = listener;
    }

    /** Ce qu'il faut faire si le serveur s'arrête ou si le réseau est coupé. */
    public void setOnDeconnexion(Runnable onDeconnexion) {
        this.onDeconnexion = onDeconnexion;
    }

    public void close() {
        fermeVolontairement = true;
        try {
            if (socket != null) {
                socket.close();
            }
        } catch (IOException ignored) {
        }
    }
}