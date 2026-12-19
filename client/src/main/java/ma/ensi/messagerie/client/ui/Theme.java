package ma.ensi.messagerie.client.ui;

import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Circle;
import javafx.scene.shape.SVGPath;
import javafx.stage.Stage;
import ma.ensi.messagerie.common.model.Utilisateur;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.net.URL;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.WeakHashMap;

/** L'apparence commune : feuille de style style.css, logo logo.png, avatars et icônes. */
public final class Theme {

    // Icônes Material Design (licence Apache 2.0), dessinées sur une grille de 24 × 24
    public static final String ICONE_TELEPHONE = "M6.62 10.79c1.44 2.83 3.76 5.14 6.59 6.59l2.2-2.2c.27-.27.67-.36 1.02-.24 1.12.37 2.33.57 3.57.57.55 0 1 .45 1 1V20c0 .55-.45 1-1 1-9.39 0-17-7.61-17-17 0-.55.45-1 1-1h3.5c.55 0 1 .45 1 1 0 1.25.2 2.45.57 3.57.11.35.03.74-.25 1.02l-2.2 2.2z";
    public static final String ICONE_CAMERA = "M17 10.5V7c0-.55-.45-1-1-1H4c-.55 0-1 .45-1 1v10c0 .55.45 1 1 1h12c.55 0 1-.45 1-1v-3.5l4 4v-11l-4 4z";
    public static final String ICONE_TROMBONE = "M16.5 6v11.5c0 2.21-1.79 4-4 4s-4-1.79-4-4V5c0-1.38 1.12-2.5 2.5-2.5s2.5 1.12 2.5 2.5v10.5c0 .55-.45 1-1 1s-1-.45-1-1V6H10v9.5c0 1.38 1.12 2.5 2.5 2.5s2.5-1.12 2.5-2.5V5c0-2.21-1.79-4-4-4S7 2.79 7 5v12.5c0 3.04 2.46 5.5 5.5 5.5s5.5-2.46 5.5-5.5V6h-1.5z";
    public static final String ICONE_ENVOYER = "M2.01 21L23 12 2.01 3 2 10l15 2-15 2z";
    public static final String ICONE_MICRO = "M12 14c1.66 0 2.99-1.34 2.99-3L15 5c0-1.66-1.34-3-3-3S9 3.34 9 5v6c0 1.66 1.34 3 3 3zm5.3-3c0 3-2.54 5.1-5.3 5.1S6.7 14 6.7 11H5c0 3.41 2.72 6.23 6 6.72V21h2v-3.28c3.28-.48 6-3.3 6-6.72h-1.7z";
    public static final String ICONE_LECTURE = "M8 5v14l11-7z";
    public static final String ICONE_STOP = "M6 6h12v12H6z";
    public static final String ICONE_INTERDIT = "M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zM4 12c0-4.42 3.58-8 8-8 1.85 0 3.55.63 4.9 1.69L5.69 16.9C4.63 15.55 4 13.85 4 12zm8 8c-1.85 0-3.55-.63-4.9-1.69L18.31 7.1C19.37 8.45 20 10.15 20 12c0 4.42-3.58 8-8 8z";
    public static final String ICONE_FERMER = "M19 6.41L17.59 5 12 10.59 6.41 5 5 6.41 10.59 12 5 17.59 6.41 19 12 13.41 17.59 19 19 17.59 13.41 12z";

    private static final String[] COULEURS = {"#0683F7", "#6F2FE8", "#0BB5C9", "#3B5BFF", "#9B4DFF", "#1E9BD7"};
    private static final LinearGradient DEGRADE = new LinearGradient(0, 0, 1, 1, true, CycleMethod.NO_CYCLE,   // couleurs du logo
            new Stop(0, Color.web("#01DFEC")), new Stop(0.5, Color.web("#0683F7")), new Stop(1, Color.web("#6F2FE8")));
    private static final Map<byte[], Image> PHOTOS = new WeakHashMap<>();   // photos de profil déjà décodées
    private static final DateTimeFormatter HEURE = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter JOUR = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static Image logo;

    private Theme() {
    }

    /** Une scène avec la feuille de style ; le logo devient l'icône de la fenêtre. Taille -1 = taille naturelle. */
    public static Scene scene(Stage fenetre, Parent racine, double largeur, double hauteur) {
        Scene scene = new Scene(racine, largeur, hauteur);
        URL css = Theme.class.getResource("style.css");
        if (css != null) {
            scene.getStylesheets().add(css.toExternalForm());
        } else {
            System.err.println("style.css introuvable dans resources/ma/ensi/messagerie/client/ui");
        }
        if (fenetre.getIcons().isEmpty() && logo() != null) {
            fenetre.getIcons().add(logo());
        }
        return scene;
    }

    /** Le logo, chargé une seule fois ; null si logo.png manque (l'application marche quand même). */
    public static Image logo() {
        if (logo == null) {
            InputStream in = Theme.class.getResourceAsStream("logo.png");
            if (in == null) {
                System.err.println("logo.png introuvable dans resources/ma/ensi/messagerie/client/ui");
                return null;
            }
            logo = new Image(in);
        }
        return logo;
    }

    /** Le logo à la taille voulue, sans le déformer s'il n'est pas carré. */
    public static ImageView logo(double taille) {
        ImageView vue = new ImageView(logo());
        vue.setFitWidth(taille);
        vue.setFitHeight(taille);
        vue.setPreserveRatio(true);
        vue.setSmooth(true);
        return vue;
    }

    /** Un rond de couleur avec l'initiale ; la couleur dépend de l'id, donc une personne a toujours la même. */
    public static StackPane avatar(String nom, int id, double rayon) {
        Circle rond = new Circle(rayon, Color.web(COULEURS[Math.floorMod(id, COULEURS.length)]));
        Label initiale = new Label(nom == null || nom.isBlank() ? "?" : nom.strip().substring(0, 1).toUpperCase());
        initiale.getStyleClass().add("initiale");
        initiale.setStyle("-fx-font-size: " + Math.round(rayon * 0.9) + "px;");   // taille liée au rond
        return new StackPane(rond, initiale);
    }

    /** La photo de profil dans un rond ; l'initiale si la personne n'a pas mis de photo. */
    public static StackPane avatar(Utilisateur u, double rayon) {
        byte[] photo = u.getPhoto();
        Image image = photo == null ? null : PHOTOS.computeIfAbsent(photo, b -> new Image(new ByteArrayInputStream(b)));
        if (image == null || image.isError()) {
            return avatar(u.getNomAffiche(), u.getId(), rayon);
        }
        ImageView vue = new ImageView(image);
        vue.setFitWidth(rayon * 2);
        vue.setFitHeight(rayon * 2);
        vue.setSmooth(true);
        vue.setClip(new Circle(rayon, rayon, rayon));       // découpe la photo carrée en rond
        return new StackPane(vue);
    }

    /** L'avatar entouré d'un anneau dégradé quand la personne est en ligne. */
    public static StackPane avatar(Utilisateur u, double rayon, boolean enLigne) {
        StackPane avatar = avatar(u, rayon);
        Circle anneau = new Circle(rayon + 3.5, Color.TRANSPARENT);
        anneau.setStroke(enLigne ? DEGRADE : Color.web("#1C2A63"));
        anneau.setStrokeWidth(2.5);
        avatar.getChildren().add(0, anneau);
        return avatar;
    }

    /** « en ligne », ou la dernière fois qu'on l'a vu : « vu aujourd'hui à 14:32 », « vu hier à 09:10 »… */
    public static String presence(Utilisateur u) {
        if (u.isEnLigne()) {
            return "en ligne";
        }
        LocalDateTime vu = u.getVuLe();
        if (vu == null) {
            return "hors ligne";                             // jamais connecté
        }
        LocalDate jour = vu.toLocalDate();
        LocalDate aujourdhui = LocalDate.now();
        if (jour.equals(aujourdhui)) {
            return "vu aujourd'hui à " + vu.format(HEURE);
        }
        if (jour.equals(aujourdhui.minusDays(1))) {
            return "vu hier à " + vu.format(HEURE);
        }
        return "vu le " + vu.format(JOUR) + " à " + vu.format(HEURE);
    }

    /** Un bouton rond avec une icône ; la bulle d'aide dit à quoi il sert. */
    public static Button boutonIcone(String chemin, String aide, String classe) {
        SVGPath icone = new SVGPath();
        icone.setContent(chemin);
        icone.getStyleClass().add("icone");
        Button bouton = new Button();
        bouton.setGraphic(icone);
        bouton.setTooltip(new Tooltip(aide));
        bouton.setAccessibleText(aide);                     // lu par les lecteurs d'écran
        bouton.getStyleClass().addAll("bouton-icone", classe);
        return bouton;
    }
}
