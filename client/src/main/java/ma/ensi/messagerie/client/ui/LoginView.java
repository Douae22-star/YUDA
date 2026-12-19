package ma.ensi.messagerie.client.ui;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.text.TextAlignment;
import javafx.stage.Stage;
import ma.ensi.messagerie.client.net.NetworkClient;
import ma.ensi.messagerie.common.ConnexionOk;
import ma.ensi.messagerie.common.Identifiants;
import ma.ensi.messagerie.common.Packet;
import ma.ensi.messagerie.common.PacketType;

/** Premier écran : la page de connexion, et une page à part pour créer son compte (comme sur Instagram). */
public class LoginView {

    private final Stage stage;
    private final NetworkClient reseau;
    private final StackPane racine = new StackPane();
    private final Label erreurConnexion = erreur();
    private final Label erreurInscription = erreur();
    private Label erreur = erreurConnexion;                 // le message d'erreur de la page affichée
    private VBox pageConnexion;
    private VBox pageInscription;
    private Button boutonConnexion;
    private Button boutonInscription;

    public LoginView(Stage stage, NetworkClient reseau) {
        this.stage = stage;
        this.reseau = reseau;
    }

    public void afficher() {
        pageConnexion = pageConnexion();
        pageInscription = pageInscription();

        // Réponses du serveur : LOGIN_OK après une connexion OU une inscription réussie
        reseau.setListener(p -> {
            if (p.type() == PacketType.LOGIN_OK) {
                new MainView(stage, reseau, (ConnexionOk) p.data()).afficher();
            } else if (p.type() == PacketType.ERROR) {
                erreur.setText((String) p.data());
            }
        });

        racine.getStyleClass().add("connexion");
        racine.setPadding(new Insets(24));
        montrer(pageConnexion);
        stage.setScene(Theme.scene(stage, racine, 420, 660));
        stage.show();
    }

    private VBox pageConnexion() {
        Label titre = new Label("YUDA");
        titre.getStyleClass().add("titre-app");
        Label slogan = new Label("CONNECT  •  SHARE  •  BE CLOSER");
        slogan.getStyleClass().add("sous-titre");
        TextField username = champ("Nom d'utilisateur");
        PasswordField motDePasse = new PasswordField();
        motDePasse.setPromptText("Mot de passe");

        boutonConnexion = bouton("Se connecter");
        boutonConnexion.setOnAction(e -> {
            if (username.getText().isBlank() || motDePasse.getText().isEmpty()) {
                erreur.setText("Entrez votre nom d'utilisateur et votre mot de passe");
                return;
            }
            erreur.setText("");
            reseau.send(new Packet(PacketType.LOGIN, new Identifiants(username.getText().trim(), motDePasse.getText(), null)));
        });

        VBox page = carte(Theme.logo(96), titre, slogan, new Separator(), username, motDePasse, boutonConnexion,
                erreurConnexion, lien("Vous n'avez pas de compte ?", "Inscrivez-vous", () -> montrer(pageInscription)));
        VBox.setMargin(slogan, new Insets(-6, 0, 4, 0));
        return page;
    }

    private VBox pageInscription() {
        Label titre = new Label("Créer un compte");
        titre.getStyleClass().add("titre-page");
        Label explication = new Label("Inscrivez-vous pour discuter, partager des photos et appeler vos amis.");
        explication.getStyleClass().add("sous-titre");
        explication.setWrapText(true);
        explication.setTextAlignment(TextAlignment.CENTER);
        TextField nomAffiche = champ("Nom complet (affiché aux autres)");
        TextField username = champ("Nom d'utilisateur");
        Label aide = new Label("3 à 50 caractères : lettres, chiffres ou _");
        aide.getStyleClass().add("petit-titre");
        PasswordField motDePasse = new PasswordField();
        motDePasse.setPromptText("Mot de passe (4 caractères au moins)");
        PasswordField confirmation = new PasswordField();
        confirmation.setPromptText("Confirmer le mot de passe");

        boutonInscription = bouton("S'inscrire");
        boutonInscription.setOnAction(e -> {
            String probleme = verifier(nomAffiche.getText(), username.getText().trim(), motDePasse.getText(), confirmation.getText());
            if (probleme != null) {
                erreur.setText(probleme);
                return;
            }
            erreur.setText("");
            reseau.send(new Packet(PacketType.REGISTER,
                    new Identifiants(username.getText().trim(), motDePasse.getText(), nomAffiche.getText().trim())));
        });

        VBox page = carte(Theme.logo(64), titre, explication, new Separator(), nomAffiche, username, aide,
                motDePasse, confirmation, boutonInscription, erreurInscription,
                lien("Vous avez un compte ?", "Connectez-vous", () -> montrer(pageConnexion)));
        VBox.setMargin(aide, new Insets(-6, 0, 0, 4));
        return page;
    }

    /** Les mêmes règles que le serveur, pour répondre tout de suite ; le serveur vérifie quand même. Null si tout va bien. */
    static String verifier(String nomAffiche, String username, String motDePasse, String confirmation) {
        if (nomAffiche.isBlank() || username.isEmpty() || motDePasse.isEmpty()) {
            return "Remplissez tous les champs";
        }
        if (nomAffiche.trim().length() > 100) {
            return "Nom complet : 100 caractères au plus";
        }
        if (!username.matches("[a-zA-Z0-9_]{3,50}")) {
            return "Nom d'utilisateur : de 3 à 50 lettres, chiffres ou _";
        }
        if (motDePasse.length() < 4) {
            return "Mot de passe : au moins 4 caractères";
        }
        if (!motDePasse.equals(confirmation)) {
            return "Les deux mots de passe ne sont pas identiques";
        }
        return null;
    }

    /** Affiche une des deux pages ; la touche Entrée clique sur son bouton. */
    private void montrer(VBox page) {
        boolean connexion = page == pageConnexion;
        racine.getChildren().setAll(page);
        erreur = connexion ? erreurConnexion : erreurInscription;
        erreur.setText("");
        boutonConnexion.setDefaultButton(connexion);
        boutonInscription.setDefaultButton(!connexion);
        stage.setTitle(connexion ? "YUDA - Connexion" : "YUDA - Créer un compte");
    }

    private static VBox carte(Node... contenu) {
        VBox carte = new VBox(10, contenu);
        carte.getStyleClass().add("carte");
        carte.setAlignment(Pos.CENTER);
        carte.setMaxWidth(360);
        carte.setMaxHeight(Region.USE_PREF_SIZE);            // la carte garde sa taille, le fond remplit le reste
        return carte;
    }

    private static TextField champ(String indication) {
        TextField champ = new TextField();
        champ.setPromptText(indication);
        return champ;
    }

    private static Button bouton(String texte) {
        Button bouton = new Button(texte);
        bouton.setMaxWidth(Double.MAX_VALUE);
        bouton.getStyleClass().add("bouton-principal");
        return bouton;
    }

    private static Label erreur() {
        Label erreur = new Label();
        erreur.getStyleClass().add("erreur");
        erreur.setWrapText(true);
        erreur.setTextAlignment(TextAlignment.CENTER);
        return erreur;
    }

    /** « Vous n'avez pas de compte ? Inscrivez-vous », en bas de la carte. */
    private static HBox lien(String question, String action, Runnable quandClic) {
        Label texte = new Label(question);
        texte.getStyleClass().add("texte-lien");
        Hyperlink lien = new Hyperlink(action);
        lien.setOnAction(e -> quandClic.run());
        texte.setMinWidth(Region.USE_PREF_SIZE);             // jamais coupé en « … »
        lien.setMinWidth(Region.USE_PREF_SIZE);
        HBox ligne = new HBox(4, texte, lien);
        ligne.setAlignment(Pos.CENTER);
        ligne.setPadding(new Insets(6, 0, 0, 0));
        return ligne;
    }
}
