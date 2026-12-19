package ma.ensi.messagerie.client.ui;

import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import ma.ensi.messagerie.common.model.Utilisateur;

/** Le profil : la photo en grand, le nom et, pour mon propre profil, le bouton « Modifier la photo ». */
public class ProfilView {

    private final Stage fenetre = new Stage();
    private final Utilisateur u;
    private final StackPane photo = new StackPane();
    private final Label presence = new Label();

    /** modifier = ce que fait le bouton « Modifier la photo » ; null pour le profil d'un contact (pas de bouton). */
    public ProfilView(Stage proprietaire, Utilisateur u, Runnable modifier) {
        this.u = u;
        Label nom = new Label(u.getNomAffiche());
        nom.getStyleClass().add("nom-profil");
        Label username = new Label("@" + u.getUsername());
        username.getStyleClass().add("statut");
        presence.getStyleClass().add("statut");
        VBox racine = new VBox(10, photo, nom, username, presence);
        if (modifier != null) {
            Button changer = new Button("Modifier la photo");
            changer.getStyleClass().add("bouton-principal");
            changer.setOnAction(e -> modifier.run());
            racine.getChildren().add(changer);
            presence.setVisible(false);                      // « en ligne » : inutile sur mon propre profil
            presence.setManaged(false);
        }
        racine.setAlignment(Pos.CENTER);
        racine.getStyleClass().add("profil");
        rafraichir();
        fenetre.initOwner(proprietaire);                     // reste devant la fenêtre principale
        fenetre.setTitle(modifier != null ? "Mon profil" : "Profil de " + u.getNomAffiche());
        fenetre.setScene(Theme.scene(fenetre, racine, 360, modifier != null ? 470 : 440));
        fenetre.setResizable(false);
        fenetre.show();
    }

    /** Redessine la photo (par exemple quand le serveur renvoie la nouvelle). */
    public void rafraichir() {
        photo.getChildren().setAll(Theme.avatar(u, 120));
        presence.setText(Theme.presence(u));
    }

    public boolean estOuvert() {
        return fenetre.isShowing();
    }

    public void montrer() {
        fenetre.show();
        fenetre.toFront();
    }
}
