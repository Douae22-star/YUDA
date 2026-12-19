package ma.ensi.messagerie.server;

import ma.ensi.messagerie.common.ConnexionOk;
import ma.ensi.messagerie.common.DemandeHistorique;
import ma.ensi.messagerie.common.Historique;
import ma.ensi.messagerie.common.Identifiants;
import ma.ensi.messagerie.common.Packet;
import ma.ensi.messagerie.common.PacketType;
import ma.ensi.messagerie.common.Suppression;
import ma.ensi.messagerie.common.model.Appel;
import ma.ensi.messagerie.common.model.Message;
import ma.ensi.messagerie.common.model.Utilisateur;
import ma.ensi.messagerie.server.service.AuthService;
import ma.ensi.messagerie.server.service.MessageService;

import java.io.*;
import java.net.Socket;
import java.net.SocketException;
import java.sql.SQLException;
import java.util.ArrayList;

/** Le thread d'un client : lit ses paquets un par un et lui répond. */
public class ClientHandler implements Runnable {

    // N'accepte que les classes du projet et celles de Java, et des tableaux de 11 millions d'octets au plus :
    // bloque les objets piégés et les envois géants qui satureraient la mémoire du serveur
    private static final ObjectInputFilter FILTRE =
            ObjectInputFilter.Config.createFilter("maxarray=11000000;ma.ensi.messagerie.common.**;java.base/*;!*");

    private final Socket socket;
    private final ChatServer server;
    private final AuthService auth = new AuthService();
    private final MessageService messages;
    private ObjectOutputStream out;
    private Utilisateur utilisateur;   // null tant que le client n'est pas connecté

    public ClientHandler(Socket socket, ChatServer server) {
        this.socket = socket;
        this.server = server;
        this.messages = new MessageService(server);
    }

    public Utilisateur getUtilisateur() {
        return utilisateur;
    }

    @Override
    public void run() {
        try {
            out = new ObjectOutputStream(socket.getOutputStream());
            out.flush();                                     // toujours AVANT de créer l'ObjectInputStream
            ObjectInputStream in = new ObjectInputStream(socket.getInputStream());
            in.setObjectInputFilter(FILTRE);
            while (true) {
                Packet p = (Packet) in.readObject();
                try {
                    handle(p);
                } catch (SQLException | RuntimeException e) {
                    e.printStackTrace();                     // une erreur sur un paquet ne coupe pas le client
                    send(new Packet(PacketType.ERROR, "Erreur du serveur, réessayez"));
                }
            }
        } catch (EOFException | SocketException e) {
            // le client a fermé l'application, s'est déconnecté ou a perdu le réseau
        } catch (IOException | ClassNotFoundException e) {
            e.printStackTrace();
        } finally {
            close();
        }
    }

    private void handle(Packet p) throws SQLException, IOException {
        if (utilisateur == null && p.type() != PacketType.LOGIN && p.type() != PacketType.REGISTER) {
            send(new Packet(PacketType.ERROR, "Connectez-vous d'abord"));
            return;
        }
        switch (p.type()) {
            case REGISTER -> {
                Identifiants id = (Identifiants) p.data();
                try {
                    connecter(auth.register(id.username(), id.motDePasse(), id.nomAffiche()));
                } catch (IllegalArgumentException e) {
                    send(new Packet(PacketType.ERROR, e.getMessage()));
                }
            }
            case LOGIN -> {
                Identifiants id = (Identifiants) p.data();
                Utilisateur u = auth.login(id.username(), id.motDePasse());
                if (u == null) {
                    send(new Packet(PacketType.ERROR, "Nom d'utilisateur ou mot de passe incorrect"));
                } else if (server.isOnline(u.getId())) {
                    send(new Packet(PacketType.ERROR, "Ce compte est déjà connecté sur un autre poste"));
                } else {
                    connecter(u);
                }
            }
            case MESSAGE -> {
                try {
                    Message m = messages.envoyer((Message) p.data(), utilisateur.getId());
                    send(new Packet(PacketType.MESSAGE, m));     // l'expéditeur reçoit son message complété
                } catch (IllegalArgumentException e) {
                    send(new Packet(PacketType.ERROR, e.getMessage()));
                } catch (IOException e) {
                    e.printStackTrace();
                    send(new Packet(PacketType.ERROR, "Le serveur n'a pas pu enregistrer le fichier"));
                }
            }
            case FILE_REQUEST -> {
                try {
                    send(new Packet(PacketType.FILE_DATA, messages.lireFichier((Integer) p.data(), utilisateur.getId())));
                } catch (IllegalArgumentException e) {
                    send(new Packet(PacketType.ERROR, e.getMessage()));
                } catch (IOException e) {
                    e.printStackTrace();
                    send(new Packet(PacketType.ERROR, "Le serveur n'a pas pu lire le fichier"));
                }
            }
            case HISTORY_REQUEST -> {
                DemandeHistorique d = (DemandeHistorique) p.data();
                send(new Packet(PacketType.HISTORY, new Historique(d.contactId(),
                        new ArrayList<>(messages.historique(utilisateur.getId(), d.contactId(), d.avantId())))));
            }
            case CALL_START -> {
                try {
                    server.getAppels().demarrer(utilisateur.getId(), (Appel) p.data());
                } catch (IllegalArgumentException e) {
                    send(new Packet(PacketType.ERROR, e.getMessage()));
                }
            }
            case MESSAGE_STATUS -> messages.marquerLus(utilisateur.getId(), (Integer) p.data());   // « j'ai lu ce contact »
            case MESSAGE_DELETE -> {
                try {
                    messages.supprimer(utilisateur.getId(), (Suppression) p.data());
                } catch (IllegalArgumentException e) {
                    send(new Packet(PacketType.ERROR, e.getMessage()));
                }
            }
            case PROFILE_PHOTO -> {
                try {
                    utilisateur.setPhoto(auth.changerPhoto(utilisateur.getId(), (byte[]) p.data()));
                    server.broadcast(new Packet(PacketType.USER_STATUS, utilisateur));   // tout le monde voit la nouvelle photo
                } catch (IllegalArgumentException e) {
                    send(new Packet(PacketType.ERROR, e.getMessage()));
                } catch (IOException e) {
                    e.printStackTrace();
                    send(new Packet(PacketType.ERROR, "Le serveur n'a pas pu enregistrer la photo"));
                }
            }
            case CALL_ACCEPT -> server.getAppels().accepter((Integer) p.data(), utilisateur.getId());
            case CALL_REJECT -> server.getAppels().refuser((Integer) p.data(), utilisateur.getId());
            case CALL_LEAVE -> server.getAppels().quitter((Integer) p.data(), utilisateur.getId());
            case LOGOUT -> socket.close();                   // la boucle de run() s'arrête et appelle close()
            default -> send(new Packet(PacketType.ERROR, "Pas encore disponible : " + p.type()));
        }
    }

    /** Après un LOGIN ou un REGISTER réussi. */
    private void connecter(Utilisateur u) throws SQLException {
        utilisateur = u;
        server.register(this);
        send(new Packet(PacketType.LOGIN_OK, new ConnexionOk(u, new ArrayList<>(auth.contacts()))));
        server.broadcast(new Packet(PacketType.USER_STATUS, u));   // les autres le voient en ligne
        for (Message m : messages.recupererEnAttente(u.getId())) {
            send(new Packet(PacketType.MESSAGE, m));           // messages reçus pendant qu'il était hors ligne
        }
        System.out.println(u.getNomAffiche() + " s'est connecté");
    }

    public synchronized void send(Packet p) {
        try {
            out.writeObject(p);
            out.reset();                                     // évite de garder en mémoire tous les objets envoyés
            out.flush();
        } catch (IOException e) {
            try {
                socket.close();                              // le thread de lecture s'arrête et fait le ménage
            } catch (IOException ignored) {
            }
        }
    }

    /** Appelée une seule fois, par le thread de ce client, quand la connexion se termine. */
    private void close() {
        if (utilisateur != null) {
            server.unregister(utilisateur.getId());
            server.getAppels().deconnecte(utilisateur.getId());   // son appel éventuel se termine
            try {
                auth.logout(utilisateur.getId());
            } catch (SQLException e) {
                e.printStackTrace();
            }
            utilisateur.setEnLigne(false);
            utilisateur.setVuLe(java.time.LocalDateTime.now());       // « vu aujourd'hui à … » chez les autres
            server.broadcast(new Packet(PacketType.USER_STATUS, utilisateur));   // les autres le voient hors ligne
            System.out.println(utilisateur.getNomAffiche() + " s'est déconnecté");
        }
        try {
            socket.close();
        } catch (IOException ignored) {
        }
    }
}
