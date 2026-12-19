package ma.ensi.messagerie.client.ui;

import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.PauseTransition;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.Duration;
import ma.ensi.messagerie.client.media.AudioCapture;
import ma.ensi.messagerie.client.media.AudioPlayer;
import ma.ensi.messagerie.client.media.CameraCapture;
import ma.ensi.messagerie.client.net.MediaClient;
import ma.ensi.messagerie.client.net.NetworkClient;
import ma.ensi.messagerie.common.MediaFrame;
import ma.ensi.messagerie.common.Packet;
import ma.ensi.messagerie.common.PacketType;
import ma.ensi.messagerie.common.model.Appel;
import ma.ensi.messagerie.common.model.TypeAppel;
import ma.ensi.messagerie.common.model.Utilisateur;

import javax.sound.sampled.LineUnavailableException;
import java.io.ByteArrayInputStream;
import java.io.IOException;

/** La fenêtre d'un appel : sonnerie, Accepter / Refuser, durée, Raccrocher, le son et, en vidéo, l'image de l'autre. */
public class CallView {

    private static final int PORT_MEDIA = 5001;

    private final Stage fenetre = new Stage();
    private final NetworkClient reseau;
    private final int moiId;
    private final Label etat = new Label();
    private final Label info = new Label();                  // problèmes de micro, de haut-parleur, de caméra ou de réseau
    private final ImageView video = new ImageView();         // l'image de l'autre personne (appel vidéo)
    private final Button accepter = new Button("Accepter");
    private final Button refuser = new Button("Refuser");
    private final Button raccrocher = new Button("Raccrocher");
    private final Timeline chrono;
    private Appel appel;
    private long debut;          // heure de début de la conversation, en millisecondes
    private boolean fini;
    private MediaClient media;
    private AudioCapture micro;
    private AudioPlayer hautParleur;
    private CameraCapture camera;

    /** entrant = true chez la personne appelée, false chez celle qui appelle. */
    public CallView(NetworkClient reseau, Appel appel, Utilisateur contact, boolean entrant) {
        this.reseau = reseau;
        this.appel = appel;
        this.moiId = entrant ? appel.getDestinataireId() : appel.getInitiateurId();

        Label titre = new Label((appel.getType() == TypeAppel.VIDEO ? "Appel vidéo" : "Appel audio") + " avec " + contact.getNomAffiche());
        titre.getStyleClass().add("titre-appel");
        etat.getStyleClass().add("etat-appel");
        etat.setText(entrant ? "Appel entrant…" : "Sonnerie…");
        info.getStyleClass().add("info-appel");
        info.setWrapText(true);
        boolean enVideo = appel.getType() == TypeAppel.VIDEO;

        accepter.getStyleClass().add("bouton-vert");
        refuser.getStyleClass().add("bouton-rouge");
        raccrocher.getStyleClass().add("bouton-rouge");
        accepter.setOnAction(e -> reseau.send(new Packet(PacketType.CALL_ACCEPT, this.appel.getId())));
        refuser.setOnAction(e -> reseau.send(new Packet(PacketType.CALL_REJECT, this.appel.getId())));
        raccrocher.setOnAction(e -> raccrocher());
        montrer(accepter, entrant);
        montrer(refuser, entrant);
        montrer(raccrocher, !entrant);                       // l'appelant peut annuler pendant la sonnerie

        chrono = new Timeline(new KeyFrame(Duration.seconds(1), e -> etat.setText("En cours  " + duree())));
        chrono.setCycleCount(Animation.INDEFINITE);

        HBox boutons = new HBox(12, accepter, refuser, raccrocher);
        boutons.setAlignment(Pos.CENTER);
        VBox racine = new VBox(14, titre, etat, info, boutons);
        racine.getStyleClass().add("appel");
        if (!enVideo) {
            racine.getChildren().add(0, Theme.avatar(contact, 40));   // en audio, la photo à la place de l'image
        } else {
            video.setFitWidth(320);
            video.setFitHeight(240);
            video.setPreserveRatio(true);
            StackPane ecran = new StackPane(video);
            ecran.getStyleClass().add("ecran-video");
            ecran.setMinSize(320, 240);
            ecran.setMaxSize(320, 240);
            racine.getChildren().add(0, ecran);              // l'image de l'autre, en haut
        }
        racine.setAlignment(Pos.CENTER);
        fenetre.setTitle("Appel");
        fenetre.setScene(Theme.scene(fenetre, racine, 400, enVideo ? 500 : 340));
        fenetre.setOnCloseRequest(e -> raccrocher());        // fermer la fenêtre = raccrocher
        fenetre.show();
    }

    /** CALL_STATE reçu du serveur. Renvoie true quand l'appel est fini. */
    public boolean mettreAJour(Appel a) {
        appel = a;
        switch (a.getStatut()) {
            case EN_ATTENTE -> { }
            case EN_COURS -> {
                debut = System.currentTimeMillis();
                montrer(accepter, false);
                montrer(refuser, false);
                montrer(raccrocher, true);
                etat.setText("En cours  00:00");
                chrono.play();
                demarrerMedia();
            }
            case TERMINE -> terminer("Appel terminé (" + duree() + ")");
            case REFUSE -> terminer("Appel refusé");
            case MANQUE -> terminer("Sans réponse");
        }
        return fini;
    }

    private void raccrocher() {
        if (!fini) {
            reseau.send(new Packet(PacketType.CALL_LEAVE, appel.getId()));
        }
    }

    /** Ouvre le canal média, puis lance haut-parleur, micro et caméra. Un appareil manquant n'arrête pas l'appel. */
    private void demarrerMedia() {
        media = new MediaClient();
        try {
            media.open(reseau.getHote(), PORT_MEDIA, appel.getId(), moiId, appel.getJeton());
        } catch (IOException e) {
            info.setText("Canal audio/vidéo injoignable (port " + PORT_MEDIA + ")");
            return;
        }
        try {
            hautParleur = new AudioPlayer();
        } catch (LineUnavailableException e) {
            info.setText("Haut-parleur indisponible");
        }
        AudioPlayer hp = hautParleur;                        // copie lue par le thread de réception (peut être null)
        media.setFrameListener(f -> {
            if (f.kind() == MediaFrame.AUDIO && hp != null) {
                hp.play(f.data());
            } else if (f.kind() == MediaFrame.VIDEO) {
                afficherVideo(f.data());
            }
        });
        try {
            micro = new AudioCapture();
            micro.start(pcm -> media.sendFrame(
                    new MediaFrame(appel.getId(), moiId, MediaFrame.AUDIO, System.currentTimeMillis(), pcm)));
        } catch (LineUnavailableException e) {
            info.setText("Micro indisponible : vous entendez sans être entendu");
        }
        if (appel.getType() == TypeAppel.VIDEO) {
            camera = new CameraCapture();
            camera.start(jpeg -> media.sendFrame(
                            new MediaFrame(appel.getId(), moiId, MediaFrame.VIDEO, System.currentTimeMillis(), jpeg)),
                    () -> Platform.runLater(() -> info.setText("Caméra indisponible : l'autre ne vous voit pas")));
        }
    }

    /** Appelée par le thread de réception : décode le JPEG ici, puis l'affiche dans le thread JavaFX. */
    private void afficherVideo(byte[] jpeg) {
        Image image = new Image(new ByteArrayInputStream(jpeg));
        if (!image.isError()) {
            Platform.runLater(() -> video.setImage(image));
        }
    }

    private void arreterMedia() {
        if (camera != null) {
            camera.stop();
        }
        if (micro != null) {
            micro.stop();
        }
        if (media != null) {
            media.close();
        }
        if (hautParleur != null) {
            hautParleur.stop();
        }
    }

    /** Affiche le résultat, puis ferme la fenêtre au bout de 2 secondes. */
    private void terminer(String texte) {
        fini = true;
        arreterMedia();
        chrono.stop();
        etat.setText(texte);
        montrer(accepter, false);
        montrer(refuser, false);
        montrer(raccrocher, false);
        PauseTransition attente = new PauseTransition(Duration.seconds(2));
        attente.setOnFinished(e -> fenetre.close());
        attente.play();
    }

    private String duree() {
        long secondes = debut == 0 ? 0 : (System.currentTimeMillis() - debut) / 1000;
        return String.format("%02d:%02d", secondes / 60, secondes % 60);
    }

    private static void montrer(Button bouton, boolean visible) {
        bouton.setVisible(visible);
        bouton.setManaged(visible);                          // un bouton caché ne prend pas de place
    }
}
