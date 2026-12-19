package ma.ensi.messagerie.server.dao;

import ma.ensi.messagerie.common.model.Appel;
import ma.ensi.messagerie.common.model.StatutAppel;

import java.sql.*;
import java.time.LocalDateTime;

/** Lit et écrit les tables appel et participant_appel. */
public class AppelDAO {

    /** Crée l'appel et ses 2 participants, en une seule transaction. */
    public Appel creer(Appel a) throws SQLException {
        a.setDebut(LocalDateTime.now());
        try (Connection c = Database.getConnection()) {
            c.setAutoCommit(false);   // tout est enregistré, ou rien
            try {
                try (PreparedStatement ps = c.prepareStatement(
                        "INSERT INTO appel (initiateur_id, type, statut, date_debut) VALUES (?, ?, ?, ?)",
                        Statement.RETURN_GENERATED_KEYS)) {
                    ps.setInt(1, a.getInitiateurId());
                    ps.setString(2, a.getType().name());
                    ps.setString(3, a.getStatut().name());
                    ps.setObject(4, a.getDebut());
                    ps.executeUpdate();
                    try (ResultSet rs = ps.getGeneratedKeys()) {
                        rs.next();
                        a.setId(rs.getInt(1));
                    }
                }
                try (PreparedStatement ps = c.prepareStatement(
                        "INSERT INTO participant_appel (appel_id, utilisateur_id, statut, date_entree) VALUES (?, ?, ?, ?)")) {
                    ps.setInt(1, a.getId());
                    ps.setInt(2, a.getInitiateurId());
                    ps.setString(3, "REJOINT");
                    ps.setObject(4, a.getDebut());
                    ps.executeUpdate();

                    ps.setInt(1, a.getId());
                    ps.setInt(2, a.getDestinataireId());
                    ps.setString(3, "INVITE");
                    ps.setObject(4, null);
                    ps.executeUpdate();
                }
                c.commit();
                return a;
            } catch (SQLException e) {
                c.rollback();
                throw e;
            }
        }
    }

    /** Change le statut de l'appel ; un appel fini (TERMINE, REFUSE, MANQUE) reçoit sa date de fin. */
    public void updateStatut(int appelId, StatutAppel statut) throws SQLException {
        boolean fini = statut == StatutAppel.TERMINE || statut == StatutAppel.REFUSE || statut == StatutAppel.MANQUE;
        String sql = fini
                ? "UPDATE appel SET statut = ?, date_fin = NOW() WHERE id = ?"
                : "UPDATE appel SET statut = ? WHERE id = ?";
        try (Connection c = Database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, statut.name());
            ps.setInt(2, appelId);
            ps.executeUpdate();
        }
    }

    /** statut : REJOINT (note l'heure d'entrée), REFUSE, ou PARTI (note l'heure de sortie). */
    public void updateParticipant(int appelId, int userId, String statut) throws SQLException {
        String sql = switch (statut) {
            case "REJOINT" -> "UPDATE participant_appel SET statut = ?, date_entree = NOW() WHERE appel_id = ? AND utilisateur_id = ?";
            case "PARTI" -> "UPDATE participant_appel SET statut = ?, date_sortie = NOW() WHERE appel_id = ? AND utilisateur_id = ?";
            default -> "UPDATE participant_appel SET statut = ? WHERE appel_id = ? AND utilisateur_id = ?";
        };
        try (Connection c = Database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, statut);
            ps.setInt(2, appelId);
            ps.setInt(3, userId);
            ps.executeUpdate();
        }
    }
}