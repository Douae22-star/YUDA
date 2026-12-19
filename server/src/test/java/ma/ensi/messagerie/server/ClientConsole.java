package ma.ensi.messagerie.server;

import ma.ensi.messagerie.common.ConnexionOk;
import ma.ensi.messagerie.common.Identifiants;
import ma.ensi.messagerie.common.Packet;
import ma.ensi.messagerie.common.PacketType;
import ma.ensi.messagerie.common.model.Utilisateur;

import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;

/** Vérification de l'étape 6 : un faux client qui se connecte au serveur, sans interface. Lancer ServerMain d'abord. */
public class ClientConsole {

    public static void main(String[] args) throws Exception {
        try (Socket socket = new Socket("localhost", 5000)) {
            ObjectOutputStream out = new ObjectOutputStream(socket.getOutputStream());
            out.flush();
            ObjectInputStream in = new ObjectInputStream(socket.getInputStream());

            System.out.println("Essai avec un mauvais mot de passe :");
            out.writeObject(new Packet(PacketType.LOGIN, new Identifiants("amine", "0000", null)));
            out.flush();
            afficher((Packet) in.readObject());

            System.out.println("Essai avec le bon mot de passe :");
            out.writeObject(new Packet(PacketType.LOGIN, new Identifiants("amine", "1234", null)));
            out.flush();
            afficher((Packet) in.readObject());

            out.writeObject(new Packet(PacketType.LOGOUT, null));
            out.flush();
        }
    }

    private static void afficher(Packet p) {
        if (p.type() == PacketType.LOGIN_OK) {
            ConnexionOk ok = (ConnexionOk) p.data();
            System.out.println("  LOGIN_OK : connecté en tant que " + ok.moi());
            for (Utilisateur u : ok.contacts()) {
                System.out.println("  - " + u + (u.isEnLigne() ? " (en ligne)" : " (hors ligne)"));
            }
        } else {
            System.out.println("  " + p.type() + " : " + p.data());
        }
    }
}