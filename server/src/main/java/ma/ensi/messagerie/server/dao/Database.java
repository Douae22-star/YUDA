package ma.ensi.messagerie.server.dao;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/** Ouvre les connexions JDBC avec les paramètres de database.properties (non versionné dans Git). */
public final class Database {

    private static final Properties CONFIG = charger();

    private Database() {
    }

    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(
                CONFIG.getProperty("db.url"),
                CONFIG.getProperty("db.user"),
                CONFIG.getProperty("db.password"));
    }

    private static Properties charger() {
        try (InputStream in = Database.class.getResourceAsStream("/database.properties")) {
            if (in == null) {
                throw new IllegalStateException("database.properties introuvable : copiez "
                        + "server/src/main/resources/database.properties.exemple en database.properties");
            }
            Properties p = new Properties();
            p.load(in);
            return p;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
