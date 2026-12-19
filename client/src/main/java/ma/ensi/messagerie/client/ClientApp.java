package ma.ensi.messagerie.client;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.control.Alert;
import javafx.stage.Stage;
import ma.ensi.messagerie.client.net.NetworkClient;
import ma.ensi.messagerie.client.ui.LoginView;

import java.io.IOException;
import java.util.List;

/** Application JavaFX. Adresse du serveur : premier argument du programme, sinon localhost. */
public class ClientApp extends Application {

    private final NetworkClient reseau = new NetworkClient();

    @Override
    public void start(Stage stage) {
        List<String> args = getParameters().getRaw();
        String hote = args.isEmpty() ? "localhost" : args.get(0);
        try {
            reseau.connect(hote, 5000);
        } catch (IOException e) {
            new Alert(Alert.AlertType.ERROR, "Serveur injoignable sur " + hote + ":5000.\nLancez d'abord ServerMain.")
                    .showAndWait();
            Platform.exit();
            return;
        }
        reseau.setOnDeconnexion(() -> {
            new Alert(Alert.AlertType.ERROR, "La connexion au serveur est perdue.").showAndWait();
            Platform.exit();
        });
        new LoginView(stage, reseau).afficher();
    }

    @Override
    public void stop() {
        reseau.close();   // le serveur voit la déconnexion et prévient les autres
    }
}