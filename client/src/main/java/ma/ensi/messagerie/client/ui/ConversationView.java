package ma.ensi.messagerie.client.ui;

import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import javafx.util.Duration;
import ma.ensi.messagerie.client.media.AudioCapture;
import ma.ensi.messagerie.client.net.NetworkClient;
import ma.ensi.messagerie.common.DemandeHistorique;
import ma.ensi.messagerie.common.Packet;
import ma.ensi.messagerie.common.PacketType;
import ma.ensi.messagerie.common.Suppression;
import ma.ensi.messagerie.common.model.*;

import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.LineEvent;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.UnsupportedAudioFileException;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.Consumer;

/** La conversation avec un contact : bulles de texte, photos, fichiers, et la zone de saisie. */
public class ConversationView {

    private static final DateTimeFormatter HEURE = DateTimeFormatter.ofPattern("HH:mm");
    private static final long FICHIER_MAX = 10 * 1024 * 1024;   // 10 Mo, la limite du serveur
    private static final int VOCAL_MAX_SECONDES = 180;          // 3 min de son = 5,8 Mo, sous la limite de 10 Mo
    private static final int OCTETS_PAR_SECONDE = 32_000;       // 16 000 échantillons × 2 octets (format du micro)

    private final Utilisateur moi;
    private final Utilisateur contact;
    private final NetworkClient reseau;
    private final ObservableList<Message> messages = FXCollections.observableArrayList();
    private final ListView<Message> liste = new ListView<>(messages);
    private final TextField saisie = new TextField();
    private final VBox racine;
    private final Map<Long, Image> images = new HashMap<>();                    // photos déjà décodées
    private final Map<Integer, Consumer<Fichier>> demandes = new HashMap<>();   // fichiers attendus du serveur
    private final HBox barre = new HBox(8);
    private final Label chronoVocal = new Label();
    private Node[] barreNormale;                                 // trombone, saisie, micro, envoyer
    private Node[] barreEnregistrement;                          // annuler, durée, envoyer le vocal
    private AudioCapture enregistreur;                           // non null pendant un enregistrement
    private ByteArrayOutputStream sonEnregistre;
    private Timeline chrono;
    private long debutEnregistrement;
    private Clip lecture;                                        // le message vocal en train d'être écouté
    private long enLecture = -1;                                 // son id, -1 si aucun

    public ConversationView(Utilisateur moi, Utilisateur contact, NetworkClient reseau) {
        this.moi = moi;
        this.contact = contact;
        this.reseau = reseau;

        liste.getStyleClass().add("fil");
        liste.setCellFactory(v -> new ListCell<>() {
            @Override
            protected void updateItem(Message m, boolean vide) {
                super.updateItem(m, vide);
                setText(null);
                if (vide || m == null) {
                    setGraphic(null);
                    setContextMenu(null);
                    return;
                }
                boolean deMoi = m.getExpediteurId() == moi.getId();
                VBox bulle = new VBox(4);
                bulle.setMaxWidth(360);
                bulle.getStyleClass().addAll("bulle", deMoi ? "bulle-moi" : "bulle-autre");
                MenuItem supprimer = new MenuItem("Supprimer…");
                supprimer.setOnAction(e -> demanderSuppression(m));
                setContextMenu(new ContextMenu(supprimer));  // clic droit sur le message
                if (m.isSupprime()) {
                    javafx.scene.shape.SVGPath icone = new javafx.scene.shape.SVGPath();
                    icone.setContent(Theme.ICONE_INTERDIT);
                    icone.getStyleClass().add("icone-supprime");
                    icone.setScaleX(0.7);
                    icone.setScaleY(0.7);
                    Label texte = new Label(deMoi ? "Vous avez supprimé ce message" : "Ce message a été supprimé");
                    texte.getStyleClass().add("supprime");
                    HBox ligne = new HBox(4, icone, texte);
                    ligne.setAlignment(Pos.CENTER_LEFT);
                    bulle.getChildren().add(ligne);
                } else if (m.getFichier() != null) {
                    bulle.getChildren().add(contenuFichier(m));
                }
                if (m.getContenu() != null && !m.isSupprime()) {
                    Label texte = new Label(m.getContenu());
                    texte.setWrapText(true);
                    texte.getStyleClass().add("texte");
                    bulle.getChildren().add(texte);
                }
                Label heure = new Label(heure(m));
                heure.getStyleClass().add("heure");
                HBox infos = new HBox(4, heure);
                infos.setAlignment(Pos.CENTER_RIGHT);        // l'heure en bas à droite, dans la bulle
                if (deMoi) {
                    Label coches = new Label(m.getStatut() == StatutMessage.ENVOYE ? "✓" : "✓✓");
                    coches.getStyleClass().addAll("heure", "coches");
                    if (m.getStatut() == StatutMessage.LU) {
                        coches.getStyleClass().add("coches-lues");   // ✓✓ bleues : le contact a vu le message
                    }
                    infos.getChildren().add(coches);
                }
                bulle.getChildren().add(infos);
                VBox boite = new VBox(bulle);                // sans cette boîte, le texte long ne passe pas à la ligne
                boite.setAlignment(deMoi ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT);
                boite.setFillWidth(false);                   // la bulle prend la largeur de son texte, 360 au plus
                setAlignment(deMoi ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT);   // mes messages à droite
                setGraphic(boite);
            }
        });

        saisie.setPromptText("Écrire un message");
        saisie.getStyleClass().add("saisie");
        saisie.setOnAction(e -> envoyer());                  // touche Entrée
        HBox.setHgrow(saisie, Priority.ALWAYS);
        Button joindre = Theme.boutonIcone(Theme.ICONE_TROMBONE, "Joindre une photo ou un fichier", "joindre");
        joindre.setOnAction(e -> joindre());
        Button micro = Theme.boutonIcone(Theme.ICONE_MICRO, "Enregistrer un message vocal", "micro");
        micro.setOnAction(e -> commencerVocal());
        Button envoyer = Theme.boutonIcone(Theme.ICONE_ENVOYER, "Envoyer", "bouton-envoyer");
        envoyer.setOnAction(e -> envoyer());
        barreNormale = new Node[]{joindre, saisie, micro, envoyer};

        // Pendant l'enregistrement : annuler, la durée, et envoyer le vocal
        Button annuler = Theme.boutonIcone(Theme.ICONE_FERMER, "Annuler l'enregistrement", "annuler-vocal");
        annuler.setOnAction(e -> terminerVocal(false));
        chronoVocal.getStyleClass().add("enregistrement");
        chronoVocal.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(chronoVocal, Priority.ALWAYS);
        Button envoyerVocal = Theme.boutonIcone(Theme.ICONE_ENVOYER, "Envoyer le message vocal", "bouton-envoyer");
        envoyerVocal.setOnAction(e -> terminerVocal(true));
        barreEnregistrement = new Node[]{annuler, chronoVocal, envoyerVocal};

        barre.getChildren().setAll(barreNormale);
        barre.setAlignment(Pos.CENTER);
        barre.getStyleClass().add("barre-saisie");

        VBox.setVgrow(liste, Priority.ALWAYS);
        racine = new VBox(liste, barre);

        // Demande les derniers messages ; la réponse HISTORY arrive dans MainView
        reseau.send(new Packet(PacketType.HISTORY_REQUEST, new DemandeHistorique(contact.getId(), Long.MAX_VALUE)));
    }

    public Node getVue() {
        return racine;
    }

    public int getContactId() {
        return contact.getId();
    }

    /** Vrai si le message fait partie de cette conversation. */
    public boolean concerne(Message m) {
        return m.getExpediteurId() == contact.getId() || m.getDestinataireId() == contact.getId();
    }

    /** Ajoute un message reçu (ou mon propre message, renvoyé complété par le serveur). */
    public void ajouter(Message m) {
        for (Message deja : messages) {
            if (deja.getId() == m.getId()) {
                return;                                      // déjà affiché
            }
        }
        messages.add(m);
        liste.scrollTo(messages.size() - 1);
    }

    /** Affiche l'historique, en gardant les messages arrivés entre-temps. */
    public void afficherHistorique(List<Message> historique) {
        List<Message> recents = new ArrayList<>(messages);
        messages.setAll(historique);
        for (Message m : recents) {
            ajouter(m);
        }
        if (!messages.isEmpty()) {
            liste.scrollTo(messages.size() - 1);
        }
    }

    /** Prévient le serveur que j'ai vu les messages du contact, s'il en reste que je n'avais pas encore vus. */
    public void signalerLecture() {
        boolean nouveau = false;
        for (Message m : messages) {
            if (m.getExpediteurId() == contact.getId() && m.getStatut() != StatutMessage.LU) {
                m.setStatut(StatutMessage.LU);
                nouveau = true;
            }
        }
        if (nouveau) {
            reseau.send(new Packet(PacketType.MESSAGE_STATUS, contact.getId()));
        }
    }

    /** Le contact a vu mes messages : leurs ✓✓ deviennent bleues. */
    public void marquerMesMessagesLus() {
        for (Message m : messages) {
            if (m.getExpediteurId() == moi.getId()) {
                m.setStatut(StatutMessage.LU);
            }
        }
        liste.refresh();
    }

    /** Un fichier demandé au serveur (FILE_DATA) vient d'arriver. */
    public void recevoirFichier(Fichier f) {
        Consumer<Fichier> action = demandes.remove(f.getId());
        if (action != null) {
            action.accept(f);
        }
    }

    private void envoyer() {
        String texte = saisie.getText().trim();
        if (texte.isEmpty()) {
            return;
        }
        reseau.send(new Packet(PacketType.MESSAGE, new Message(moi.getId(), contact.getId(), TypeMessage.TEXTE, texte)));
        saisie.clear();
    }

    /** Choisit une photo ou un fichier et l'envoie, avec le texte tapé comme légende. */
    private void joindre() {
        FileChooser choix = new FileChooser();
        choix.setTitle("Choisir une photo ou un fichier");
        File fichier = choix.showOpenDialog(racine.getScene().getWindow());
        if (fichier == null) {
            return;                                          // l'utilisateur a annulé
        }
        if (fichier.length() > FICHIER_MAX) {
            new Alert(Alert.AlertType.WARNING, "Le fichier dépasse 10 Mo.").show();
            return;
        }
        try {
            byte[] donnees = Files.readAllBytes(fichier.toPath());
            String mime = Files.probeContentType(fichier.toPath());
            Fichier f = new Fichier(fichier.getName(), mime == null ? "application/octet-stream" : mime, donnees.length);
            f.setDonnees(donnees);
            String legende = saisie.getText().trim();
            Message m = new Message(moi.getId(), contact.getId(), TypeMessage.FICHIER, legende.isEmpty() ? null : legende);
            m.setFichier(f);
            reseau.send(new Packet(PacketType.MESSAGE, m));
            saisie.clear();
        } catch (IOException e) {
            new Alert(Alert.AlertType.ERROR, "Impossible de lire ce fichier.").show();
        }
    }

    /** Démarre l'enregistrement d'un message vocal avec le micro. */
    private void commencerVocal() {
        sonEnregistre = new ByteArrayOutputStream();
        ByteArrayOutputStream son = sonEnregistre;
        try {
            enregistreur = new AudioCapture();
            enregistreur.start(bloc -> {
                synchronized (son) {                         // écrit par le thread du micro, lu à la fin
                    son.write(bloc, 0, bloc.length);
                }
            });
        } catch (LineUnavailableException e) {
            enregistreur = null;
            new Alert(Alert.AlertType.WARNING, "Micro indisponible : vérifiez qu'il est branché et autorisé.").show();
            return;
        }
        debutEnregistrement = System.currentTimeMillis();
        chronoVocal.setText("●  Enregistrement  0:00");
        chrono = new Timeline(new KeyFrame(Duration.seconds(1), e -> {
            long secondes = (System.currentTimeMillis() - debutEnregistrement) / 1000;
            chronoVocal.setText("●  Enregistrement  " + minutes(secondes));
            if (secondes >= VOCAL_MAX_SECONDES) {
                terminerVocal(true);                         // 3 minutes au plus
            }
        }));
        chrono.setCycleCount(Animation.INDEFINITE);
        chrono.play();
        barre.getChildren().setAll(barreEnregistrement);
    }

    /** Arrête l'enregistrement ; envoie le son si envoyer est vrai, sinon le jette. */
    private void terminerVocal(boolean envoyer) {
        if (enregistreur == null) {
            return;
        }
        enregistreur.stop();
        enregistreur = null;
        chrono.stop();
        barre.getChildren().setAll(barreNormale);
        byte[] pcm;
        synchronized (sonEnregistre) {
            pcm = sonEnregistre.toByteArray();
        }
        if (!envoyer || pcm.length < OCTETS_PAR_SECONDE / 2) {
            return;                                          // annulé, ou moins d'une demi-seconde
        }
        try {
            byte[] wav = AudioCapture.enWav(pcm);
            String nom = "vocal_" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")) + ".wav";
            Fichier f = new Fichier(nom, "audio/wav", wav.length);
            f.setDonnees(wav);
            Message m = new Message(moi.getId(), contact.getId(), TypeMessage.FICHIER, null);
            m.setFichier(f);
            reseau.send(new Packet(PacketType.MESSAGE, m));
        } catch (IOException e) {
            new Alert(Alert.AlertType.ERROR, "Impossible de préparer le message vocal.").show();
        }
    }

    /** Clic droit → « Supprimer… » : la même fenêtre que WhatsApp, avec les choix possibles. */
    private void demanderSuppression(Message m) {
        ButtonType pourMoi = new ButtonType("Supprimer pour moi");
        ButtonType pourTous = new ButtonType("Supprimer pour tout le monde");
        ButtonType annuler = new ButtonType("Annuler", ButtonBar.ButtonData.CANCEL_CLOSE);
        boolean possiblePourTous = m.getExpediteurId() == moi.getId() && !m.isSupprime();   // seulement mes messages
        Alert choix = possiblePourTous
                ? new Alert(Alert.AlertType.CONFIRMATION, "Supprimer ce message ?", pourTous, pourMoi, annuler)
                : new Alert(Alert.AlertType.CONFIRMATION, "Supprimer ce message ?", pourMoi, annuler);
        choix.setTitle("Supprimer le message");
        choix.setHeaderText(null);
        choix.initOwner(racine.getScene().getWindow());
        choix.showAndWait().ifPresent(bouton -> {
            if (bouton == pourMoi) {
                reseau.send(new Packet(PacketType.MESSAGE_DELETE, new Suppression(m.getId(), false)));
                if (enLecture == m.getId()) {
                    arreterLecture();
                }
                messages.remove(m);                          // disparaît de mon écran seulement
                images.remove(m.getId());
            } else if (bouton == pourTous) {
                reseau.send(new Packet(PacketType.MESSAGE_DELETE, new Suppression(m.getId(), true)));
                marquerSupprime(m.getId());
            }
        });
    }

    /** Le message a été supprimé pour tout le monde : il ne reste que « Ce message a été supprimé ». */
    public void marquerSupprime(long messageId) {
        for (Message m : messages) {
            if (m.getId() == messageId) {
                if (enLecture == messageId) {
                    arreterLecture();
                }
                m.setSupprime(true);
                m.setFichier(null);
                images.remove(messageId);
                liste.refresh();
                return;
            }
        }
    }

    /** À appeler quand on quitte la conversation : arrête l'écoute et un enregistrement en cours. */
    public void fermer() {
        terminerVocal(false);
        arreterLecture();
    }

    /** Un message vocal : le fichier WAV qu'envoie le bouton micro. */
    private static boolean estVocal(Fichier f) {
        String mime = f.getTypeMime() == null ? "" : f.getTypeMime().toLowerCase();
        return mime.equals("audio/wav") || mime.equals("audio/x-wav") || mime.equals("audio/wave");
    }

    /** La bulle d'un message vocal : lecture / arrêt, une piste, la durée. */
    private Node contenuVocal(Message m) {
        boolean enCours = enLecture == m.getId();
        Button bouton = Theme.boutonIcone(enCours ? Theme.ICONE_STOP : Theme.ICONE_LECTURE,
                enCours ? "Arrêter" : "Écouter le message vocal", "bouton-vocal");
        bouton.setOnAction(e -> ecouterOuArreter(m));
        Region piste = new Region();
        piste.getStyleClass().add("piste-vocal");
        piste.setPrefSize(150, 4);
        piste.setMaxHeight(4);
        long secondes = Math.max(1, (m.getFichier().getTaille() - 44) / OCTETS_PAR_SECONDE);   // 44 = en-tête WAV
        Label duree = new Label(minutes(secondes));
        duree.getStyleClass().add("duree-vocal");
        HBox vocal = new HBox(10, bouton, piste, duree);
        vocal.setAlignment(Pos.CENTER_LEFT);
        return vocal;
    }

    private void ecouterOuArreter(Message m) {
        if (enLecture == m.getId()) {
            arreterLecture();
            return;
        }
        arreterLecture();
        Fichier f = m.getFichier();
        if (f.getDonnees() != null) {
            ecouter(m);
        } else {
            demander(f.getId(), recu -> {                    // son pas encore reçu (historique) : on le demande
                f.setDonnees(recu.getDonnees());
                ecouter(m);
            });
        }
    }

    private void ecouter(Message m) {
        try {
            Clip c = AudioSystem.getClip();
            c.open(AudioSystem.getAudioInputStream(new ByteArrayInputStream(m.getFichier().getDonnees())));
            c.addLineListener(ev -> {
                if (ev.getType() == LineEvent.Type.STOP) {
                    Platform.runLater(() -> {                // fin du son : le bouton redevient ▶
                        if (lecture == c) {
                            arreterLecture();
                        }
                    });
                }
            });
            lecture = c;
            enLecture = m.getId();
            c.start();
            liste.refresh();
        } catch (UnsupportedAudioFileException | LineUnavailableException | IOException | IllegalArgumentException e) {
            new Alert(Alert.AlertType.WARNING, "Impossible de lire ce message vocal (haut-parleur ou fichier).").show();
        }
    }

    private void arreterLecture() {
        if (lecture == null) {
            return;
        }
        Clip c = lecture;
        lecture = null;
        enLecture = -1;
        c.stop();
        c.close();
        liste.refresh();
    }

    private static String minutes(long secondes) {
        return secondes / 60 + ":" + String.format("%02d", secondes % 60);
    }

    /** Ce qu'affiche la bulle d'un message avec fichier : la photo, le lecteur vocal, ou un bouton. */
    private Node contenuFichier(Message m) {
        Fichier f = m.getFichier();
        if (estVocal(f)) {
            return contenuVocal(m);
        }
        if (m.getType() == TypeMessage.IMAGE) {
            Image image = imageDe(m);
            if (image != null) {
                ImageView vue = new ImageView(image);
                vue.setFitWidth(220);
                vue.setPreserveRatio(true);
                vue.setOnMouseClicked(e -> ouvrirImage(f.getNomOriginal(), image));
                return vue;
            }
            Button voir = new Button("Voir la photo : " + f.getNomOriginal());
            voir.setMnemonicParsing(false);                  // affiche les _ du nom tels quels
            voir.setOnAction(e -> demander(f.getId(), recu -> ouvrirImage(recu.getNomOriginal(),
                    new Image(new ByteArrayInputStream(recu.getDonnees())))));
            return voir;
        }
        Button enregistrer = new Button("Enregistrer : " + f.getNomOriginal() + " (" + Math.max(1, f.getTaille() / 1024) + " Ko)");
        enregistrer.setMnemonicParsing(false);               // affiche les _ du nom tels quels
        enregistrer.setOnAction(e -> {
            if (f.getDonnees() != null) {
                enregistrerSurDisque(f);
            } else {
                demander(f.getId(), this::enregistrerSurDisque);
            }
        });
        return enregistrer;
    }

    /** La photo du message, décodée une seule fois ; null si le contenu n'est pas arrivé avec le message. */
    private Image imageDe(Message m) {
        byte[] donnees = m.getFichier().getDonnees();
        if (donnees == null) {
            return null;
        }
        Image image = images.computeIfAbsent(m.getId(), id -> new Image(new ByteArrayInputStream(donnees)));
        return image.isError() ? null : image;
    }

    /** Demande le contenu d'un fichier au serveur ; action s'exécute quand il arrive. */
    private void demander(int fichierId, Consumer<Fichier> action) {
        demandes.put(fichierId, action);
        reseau.send(new Packet(PacketType.FILE_REQUEST, fichierId));
    }

    private void ouvrirImage(String titre, Image image) {
        ImageView vue = new ImageView(image);
        vue.setPreserveRatio(true);
        vue.setFitWidth(Math.min(800, image.getWidth()));
        Stage fenetre = new Stage();
        fenetre.setTitle(titre);
        fenetre.setScene(Theme.scene(fenetre, new StackPane(vue), -1, -1));
        fenetre.show();
    }

    private void enregistrerSurDisque(Fichier f) {
        FileChooser choix = new FileChooser();
        choix.setTitle("Enregistrer le fichier");
        choix.setInitialFileName(f.getNomOriginal());
        File cible = choix.showSaveDialog(racine.getScene().getWindow());
        if (cible == null) {
            return;
        }
        try {
            Files.write(cible.toPath(), f.getDonnees());
        } catch (IOException e) {
            new Alert(Alert.AlertType.ERROR, "Impossible d'enregistrer le fichier.").show();
        }
    }

    private static String heure(Message m) {
        return m.getDateEnvoi() == null ? "" : m.getDateEnvoi().format(HEURE);
    }
}
