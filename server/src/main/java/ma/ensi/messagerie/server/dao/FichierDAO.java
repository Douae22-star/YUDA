package ma.ensi.messagerie.server.dao;

import ma.ensi.messagerie.common.model.Fichier;

import java.sql.*;

/** Lit et écrit la table fichier. Le contenu est sur le disque du serveur, la table garde le chemin. */
public class FichierDAO {

    /** Enregistre un fichier déjà écrit sur le disque, et lui donne son id. */
    public Fichier insert(Fichier f, String chemin) throws SQLException {
        String sql = "INSERT INTO fichier (nom_original, chemin, type_mime, taille) VALUES (?, ?, ?, ?)";
        try (Connection c = Database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, f.getNomOriginal());
            ps.setString(2, chemin);
            ps.setString(3, f.getTypeMime());
            ps.setLong(4, f.getTaille());
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                rs.next();
                f.setId(rs.getInt(1));
            }
            return f;
        }
    }

    /** Les informations du fichier (sans son contenu), ou null. */
    public Fichier findById(int id) throws SQLException {
        String sql = "SELECT id, nom_original, type_mime, taille FROM fichier WHERE id = ?";
        try (Connection c = Database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                Fichier f = new Fichier(rs.getString("nom_original"), rs.getString("type_mime"), rs.getLong("taille"));
                f.setId(rs.getInt("id"));
                return f;
            }
        }
    }

    /** Le chemin du fichier sur le disque du serveur, ou null. */
    public String findChemin(int id) throws SQLException {
        String sql = "SELECT chemin FROM fichier WHERE id = ?";
        try (Connection c = Database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getString(1) : null;
            }
        }
    }

    /** Vrai si l'utilisateur a envoyé ou reçu un message avec ce fichier : lui seul peut le télécharger. */
    public boolean estAutorise(int fichierId, int userId) throws SQLException {
        String sql = "SELECT 1 FROM message WHERE fichier_id = ? AND (expediteur_id = ? OR destinataire_id = ?) "
                   + "AND NOT supprime_pour_tous LIMIT 1";
        try (Connection c = Database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, fichierId);
            ps.setInt(2, userId);
            ps.setInt(3, userId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }
}
