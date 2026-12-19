package ma.ensi.messagerie.client.ui;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.control.Tooltip;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import ma.ensi.messagerie.client.net.NetworkClient;
import ma.ensi.messagerie.common.ConnexionOk;
import ma.ensi.messagerie.common.Historique;
import ma.ensi.messagerie.common.Packet;
import ma.ensi.messagerie.common.PacketType;
import ma.ensi.messagerie.common.Suppression;
import ma.ensi.messagerie.common.model.Appel;
import ma.ensi.messagerie.common.model.Fichier;
import ma.ensi.messagerie.common.model.Message;
import ma.ensi.messagerie.common.model.TypeAppel;
import ma.ensi.messagerie.common.model.Utilisateur;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.Map;

/** Écran principal : les discussions à gauche, la conversation choisie à droite. */
public class MainView {

    private final Stage stage;
    private final NetworkClient reseau;
    private final Utilisateur moi;
    private final ObservableList<Utilisateur> contacts = FXCollections.observableArrayList();
    private final Map<Integer, Integer> nonLus = new HashMap<>();   // id du contact -> messages non lus
    private final ListView<Utilisateur> liste = new ListView<>(contacts);
    private final BorderPane racine = new BorderPane();
    private final Label statutOuvert = new Label();                 // « en ligne » sous le nom du contact ouvert
    private final StackPane avatarOuvert = new StackPane();         // la photo du contact ouvert
    private final Button monAvatar = new Button();                  // ma photo : cliquer pour ouvrir mon profil
    private ProfilView monProfil;                                   // ma fenêtre de profil, si elle a été ouverte
    private ConversationView conversation;                          // null tant qu'aucun contact n'est choisi
    private Utilisateur contactOuvert;                              // le contact de la conversation affichée
    private CallView appel;                                         // null quand il n'y a pas d'appel

    public MainView(Stage stage, NetworkClient reseau, ConnexionOk ok) {
        this.stage = stage;
        this.reseau = reseau;
        this.moi = ok.moi();
        for (Utilisateur u : ok.contacts()) {
            if (u.getId() != moi.getId()) {                  // on ne s'affiche pas soi-même
                contacts.add(u);
            }
        }
    }

    public void afficher() {
        liste.getStyleClass().add("contacts");
        liste.setCellFactory(v -> new ListCell<>() {
            @Override
            protected void updateItem(Utilisateur u, boolean vide) {
                super.updateItem(u, vide);
                setText(null);
                if (vide || u == null) {
                    setGraphic(null);
                    return;
                }
                int n = nonLus.getOrDefault(u.getId(), 0);
                Label nom = new Label(u.getNomAffiche());
                nom.getStyleClass().add("nom-contact");
                if (n > 0) {
                    nom.getStyleClass().add("non-lu");
                }
                Label statut = new Label(Theme.presence(u));
                statut.getStyleClass().add("statut");
                if (u.isEnLigne()) {
                    statut.getStyleClass().add("statut-en-ligne");
                }
                Region espace = new Region();
                HBox.setHgrow(espace, Priority.ALWAYS);
                HBox ligne = new HBox(12, Theme.avatar(u, 22, u.isEnLigne()),
                        new VBox(2, nom, statut), espace);
                ligne.setAlignment(Pos.CENTER_LEFT);
                if (n > 0) {
                    Label badge = new Label(String.valueOf(n));   // nombre de messages non lus
                    badge.getStyleClass().add("badge");
                    ligne.getChildren().add(badge);
                }
                setGraphic(ligne);
            }
        });
        liste.getSelectionModel().selectedItemProperty().addListener((obs, ancien, choisi) -> {
            if (choisi != null) {
                ouvrir(choisi);
            }
        });

        // Colonne de gauche : logo et nom de l'application, puis la liste des discussions
        Label nomApp = new Label("YUDA");
        nomApp.getStyleClass().add("nom-app");
        Label connecte = new Label("Connecté : " + moi.getNomAffiche());
        connecte.getStyleClass().add("connecte");
        Region espace = new Region();
        HBox.setHgrow(espace, Priority.ALWAYS);
        monAvatar.setGraphic(Theme.avatar(moi, 18));
        monAvatar.getStyleClass().add("bouton-icone");
        monAvatar.setTooltip(new Tooltip("Mon profil"));
        monAvatar.setAccessibleText("Mon profil");
        monAvatar.setOnAction(e -> ouvrirMonProfil());
        HBox entete = new HBox(10, Theme.logo(34), new VBox(1, nomApp, connecte), espace, monAvatar);
        entete.setAlignment(Pos.CENTER_LEFT);
        entete.getStyleClass().add("entete-gauche");
        Label section = new Label("DISCUSSIONS");
        section.getStyleClass().add("titre-section");
        VBox.setVgrow(liste, Priority.ALWAYS);
        VBox gauche = new VBox(entete, section, liste);
        gauche.getStyleClass().add("panneau-gauche");
        gauche.setPrefWidth(320);

        // Paquets reçus pendant que cet écran est affiché
        reseau.setListener(this::recevoir);
        stage.focusedProperty().addListener((obs, avant, auPremierPlan) -> {
            if (auPremierPlan && conversation != null) {
                conversation.signalerLecture();              // je reviens sur la fenêtre : je vois les nouveaux messages
            }
        });

        Label titreAccueil = new Label("YUDA");
        titreAccueil.getStyleClass().add("titre-accueil");
        Label slogan = new Label("CONNECT  •  SHARE  •  BE CLOSER");
        slogan.getStyleClass().add("slogan");
        Label aide = new Label("Choisissez une discussion à gauche pour envoyer des messages, des photos ou appeler.");
        VBox accueil = new VBox(10, Theme.logo(150), titreAccueil, slogan, aide);
        VBox.setMargin(aide, new javafx.geometry.Insets(18, 0, 0, 0));
        accueil.setAlignment(Pos.CENTER);
        accueil.getStyleClass().add("accueil");

        racine.setLeft(gauche);
        racine.setCenter(accueil);
        stage.setTitle("YUDA - " + moi.getNomAffiche());
        stage.setScene(Theme.scene(stage, racine, 1000, 620));
    }

    private void recevoir(Packet p) {
        switch (p.type()) {
            case USER_STATUS -> mettreAJour((Utilisateur) p.data());
            case MESSAGE -> recevoirMessage((Message) p.data());
            case HISTORY -> {
                Historique h = (Historique) p.data();
                if (conversation != null && conversation.getContactId() == h.contactId()) {
                    conversation.afficherHistorique(h.messages());
                    conversation.signalerLecture();          // je viens d'ouvrir la conversation : tout est vu
                }
            }
            case FILE_DATA -> {
                if (conversation != null) {
                    conversation.recevoirFichier((Fichier) p.data());
                }
            }
            case CALL_INVITE -> {
                Appel a = (Appel) p.data();
                appel = new CallView(reseau, a, contactDe(a.getInitiateurId()), true);
            }
            case CALL_STATE -> {
                Appel a = (Appel) p.data();
                if (appel == null) {                         // premier état reçu par l'appelant
                    appel = new CallView(reseau, a, contactDe(a.getDestinataireId()), false);
                }
                if (appel.mettreAJour(a)) {
                    appel = null;                            // appel fini : on peut en lancer un autre
                }
            }
            case MESSAGE_DELETE -> {
                Suppression s = (Suppression) p.data();     // un message a été supprimé pour tout le monde
                if (conversation != null) {
                    conversation.marquerSupprime(s.messageId());
                }
            }
            case MESSAGE_STATUS -> {
                int lecteur = (Integer) p.data();            // ce contact a vu mes messages
                if (conversation != null && conversation.getContactId() == lecteur) {
                    conversation.marquerMesMessagesLus();
                }
            }
            case ERROR -> new Alert(Alert.AlertType.WARNING, (String) p.data()).show();
            default -> { }
        }
    }

    /** Ouvre la conversation avec ce contact, sous un en-tête avec son nom et les boutons d'appel. */
    private void ouvrir(Utilisateur contact) {
        if (conversation != null) {
            conversation.fermer();                           // arrête un vocal en cours d'écoute ou d'enregistrement
        }
        contactOuvert = contact;
        conversation = new ConversationView(moi, contact, reseau);
        nonLus.remove(contact.getId());
        liste.refresh();

        Label nom = new Label(contact.getNomAffiche());
        nom.getStyleClass().add("nom-contact");
        statutOuvert.getStyleClass().setAll("label", "statut");
        majEnteteOuvert();
        Button appelAudio = Theme.boutonIcone(Theme.ICONE_TELEPHONE, "Appel audio", "appel-audio");
        Button appelVideo = Theme.boutonIcone(Theme.ICONE_CAMERA, "Appel vidéo", "appel-video");
        appelAudio.setOnAction(e -> appeler(TypeAppel.AUDIO));
        appelVideo.setOnAction(e -> appeler(TypeAppel.VIDEO));
        Region espace = new Region();
        HBox.setHgrow(espace, Priority.ALWAYS);
        avatarOuvert.setCursor(javafx.scene.Cursor.HAND);
        avatarOuvert.setOnMouseClicked(e -> new ProfilView(stage, contact, null));   // voir sa photo en grand
        Tooltip.install(avatarOuvert, new Tooltip("Voir le profil"));
        HBox entete = new HBox(12, avatarOuvert, new VBox(1, nom, statutOuvert), espace, appelVideo, appelAudio);
        entete.setAlignment(Pos.CENTER_LEFT);
        entete.getStyleClass().add("entete-conversation");

        BorderPane droite = new BorderPane(conversation.getVue());
        droite.setTop(entete);
        racine.setCenter(droite);
    }

    private void majEnteteOuvert() {
        statutOuvert.setText(Theme.presence(contactOuvert));
        avatarOuvert.getChildren().setAll(Theme.avatar(contactOuvert, 20));
    }

    /** Ma photo en grand, avec le bouton « Modifier la photo » ; une seule fenêtre à la fois. */
    private void ouvrirMonProfil() {
        if (monProfil != null && monProfil.estOuvert()) {
            monProfil.montrer();
        } else {
            monProfil = new ProfilView(stage, moi, this::choisirPhoto);
        }
    }

    /** Choisir une photo sur le PC et l'envoyer au serveur, qui la recadre et la montre à tout le monde. */
    private void choisirPhoto() {
        FileChooser choix = new FileChooser();
        choix.setTitle("Choisir ma photo de profil");
        choix.getExtensionFilters().add(new FileChooser.ExtensionFilter("Images", "*.jpg", "*.jpeg", "*.png", "*.gif", "*.bmp"));
        File f = choix.showOpenDialog(stage);
        if (f == null) {
            return;                                          // fenêtre fermée sans choisir
        }
        if (f.length() > 10 * 1024 * 1024) {
            new Alert(Alert.AlertType.WARNING, "Photo de profil : 10 Mo au plus").show();
            return;
        }
        try {
            reseau.send(new Packet(PacketType.PROFILE_PHOTO, Files.readAllBytes(f.toPath())));
        } catch (IOException e) {
            new Alert(Alert.AlertType.WARNING, "Impossible de lire ce fichier").show();
        }
    }

    /** Appelle le contact de la conversation ouverte. */
    private void appeler(TypeAppel type) {
        if (contactOuvert == null || appel != null) {
            return;                                          // pas de contact choisi, ou déjà en appel
        }
        reseau.send(new Packet(PacketType.CALL_START, new Appel(moi.getId(), contactOuvert.getId(), type)));
    }

    /** Le contact qui a cet id (un contact « ? » s'il est inconnu). */
    private Utilisateur contactDe(int id) {
        for (Utilisateur c : contacts) {
            if (c.getId() == id) {
                return c;
            }
        }
        return new Utilisateur(id, "?", "?");
    }

    private void recevoirMessage(Message m) {
        if (conversation != null && conversation.concerne(m)) {
            conversation.ajouter(m);
            if (stage.isFocused()) {
                conversation.signalerLecture();              // message vu tout de suite (sinon : au retour sur la fenêtre)
            }
        } else if (m.getExpediteurId() != moi.getId()) {
            nonLus.merge(m.getExpediteurId(), 1, Integer::sum);   // compteur « non lu » à côté du nom
            liste.refresh();
        }
    }

    /** Un compte s'est connecté, déconnecté, ou a changé de photo. */
    private void mettreAJour(Utilisateur u) {
        if (u.getId() == moi.getId()) {
            moi.setPhoto(u.getPhoto());                      // ma nouvelle photo, renvoyée par le serveur
            monAvatar.setGraphic(Theme.avatar(moi, 18));
            if (monProfil != null) {
                monProfil.rafraichir();
            }
            return;
        }
        for (Utilisateur c : contacts) {
            if (c.getId() == u.getId()) {
                c.setEnLigne(u.isEnLigne());
                c.setVuLe(u.getVuLe());
                c.setPhoto(u.getPhoto());
                liste.refresh();
                if (c == contactOuvert) {
                    majEnteteOuvert();
                }
                return;
            }
        }
        contacts.add(u);                                     // compte créé pendant qu'on était connecté
    }
}
