package ma.ensi.messagerie.server.dao;

import ma.ensi.messagerie.common.model.Utilisateur;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/** Lit et écrit la table utilisateur. */
public class UtilisateurDAO {

    /** Crée un compte. motDePasseHash = BCrypt.hashpw(motDePasse, BCrypt.gensalt()). */
    public Utilisateur insert(String username, String motDePasseHash, String nomAffiche) throws SQLException {
        String sql = "INSERT INTO utilisateur (username, mot_de_passe, nom_affiche) VALUES (?, ?, ?)";
        try (Connection c = Database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, username);
            ps.setString(2, motDePasseHash);
            ps.setString(3, nomAffiche);
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                rs.next();
                return new Utilisateur(rs.getInt(1), username, nomAffiche);
            }
        }
    }

    /** Le compte de ce username, ou null s'il n'existe pas. */
    public Utilisateur findByUsername(String username) throws SQLException {
        String sql = "SELECT id, username, nom_affiche, photo, statut, derniere_connexion FROM utilisateur WHERE username = ?";
        try (Connection c = Database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? lire(rs) : null;
            }
        }
    }

    /** Le hash BCrypt du mot de passe, ou null si le compte n'existe pas. */
    public String findMotDePasse(String username) throws SQLException {
        String sql = "SELECT mot_de_passe FROM utilisateur WHERE username = ?";
        try (Connection c = Database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getString(1) : null;
            }
        }
    }

    /** Tous les comptes, triés par nom : la liste des contacts du client. */
    public List<Utilisateur> findAll() throws SQLException {
        String sql = "SELECT id, username, nom_affiche, photo, statut, derniere_connexion FROM utilisateur ORDER BY nom_affiche";
        List<Utilisateur> liste = new ArrayList<>();
        try (Connection c = Database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                liste.add(lire(rs));
            }
        }
        return liste;
    }

    /** Passe un compte en ligne ou hors ligne ; derniere_connexion garde l'heure, pour « vu aujourd'hui à 14:32 ». */
    public void updateStatut(int id, boolean enLigne) throws SQLException {
        String sql = "UPDATE utilisateur SET statut = ?, derniere_connexion = NOW() WHERE id = ?";
        try (Connection c = Database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, enLigne ? "EN_LIGNE" : "HORS_LIGNE");
            ps.setInt(2, id);
            ps.executeUpdate();
        }
    }

    /** Enregistre le chemin de la photo de profil (fichier sur le disque du serveur). */
    public void updatePhoto(int id, String chemin) throws SQLException {
        String sql = "UPDATE utilisateur SET photo = ? WHERE id = ?";
        try (Connection c = Database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, chemin);
            ps.setInt(2, id);
            ps.executeUpdate();
        }
    }

    /** Au démarrage du serveur : personne n'est en ligne, même après un arrêt brutal. */
    public void resetStatuts() throws SQLException {
        try (Connection c = Database.getConnection();
             Statement st = c.createStatement()) {
            st.executeUpdate("UPDATE utilisateur SET statut = 'HORS_LIGNE'");
        }
    }

    private Utilisateur lire(ResultSet rs) throws SQLException {
        Utilisateur u = new Utilisateur(rs.getInt("id"), rs.getString("username"), rs.getString("nom_affiche"));
        u.setPhoto(lirePhoto(rs.getString("photo")));
        u.setEnLigne("EN_LIGNE".equals(rs.getString("statut")));
        Timestamp vu = rs.getTimestamp("derniere_connexion");
        u.setVuLe(vu == null ? null : vu.toLocalDateTime());
        return u;
    }

    /** Le contenu de la photo ; null s'il n'y en a pas ou si le fichier a disparu (on affichera l'initiale). */
    private static byte[] lirePhoto(String chemin) {
        if (chemin == null) {
            return null;
        }
        try {
            return Files.readAllBytes(Path.of(chemin));
        } catch (IOException e) {
            return null;
        }
    }
}
