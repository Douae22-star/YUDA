package ma.ensi.messagerie.client;

import javafx.application.Application;

/**
 * Classe à lancer depuis IntelliJ et dans client.jar.
 * Lancer directement ClientApp hors de Maven donne « JavaFX runtime components are missing ».
 */
public class Launcher {

    public static void main(String[] args) {
        Application.launch(ClientApp.class, args);
    }
}
