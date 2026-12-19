package ma.ensi.messagerie.server.dao;

import ma.ensi.messagerie.common.model.Fichier;
import ma.ensi.messagerie.common.model.Message;
import ma.ensi.messagerie.common.model.StatutMessage;
import ma.ensi.messagerie.common.model.TypeMessage;

import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Lit et écrit la table message. */
public class MessageDAO {

    private static final String SELECT =
            "SELECT m.*, f.nom_original, f.type_mime, f.taille "
          + "FROM message m LEFT JOIN fichier f ON f.id = m.fichier_id ";

    /** Enregistre un message, lui donne son id et sa date d'envoi. */
    public Message insert(Message m) throws SQLException {
        String sql = "INSERT INTO message (expediteur_id, destinataire_id, type, contenu, fichier_id, date_envoi) "
                   + "VALUES (?, ?, ?, ?, ?, ?)";
        m.setDateEnvoi(LocalDateTime.now());
        try (Connection c = Database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, m.getExpediteurId());
            ps.setInt(2, m.getDestinataireId());
            ps.setString(3, m.getType().name());
            ps.setString(4, m.getContenu());
            ps.setObject(5, m.getFichier() == null ? null : m.getFichier().getId(), Types.INTEGER);
            ps.setObject(6, m.getDateEnvoi());
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                rs.next();
                m.setId(rs.getLong(1));
            }
            return m;
        }
    }

    /**
     * Les derniers messages entre deux personnes, du plus ancien au plus récent.
     * avantId : ne prend que les messages plus anciens (Long.MAX_VALUE pour les tout derniers).
     */
    public List<Message> historique(int userId, int contactId, long avantId, int limite) throws SQLException {
        String sql = SELECT
                + "WHERE ((m.expediteur_id = ? AND m.destinataire_id = ?) OR (m.expediteur_id = ? AND m.destinataire_id = ?)) "
                + "AND NOT (m.expediteur_id = ? AND m.supprime_expediteur) "        // « supprimer pour moi »
                + "AND NOT (m.destinataire_id = ? AND m.supprime_destinataire) "
                + "AND m.id < ? ORDER BY m.id DESC LIMIT ?";
        List<Message> liste = new ArrayList<>();
        try (Connection c = Database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, userId);
            ps.setInt(2, contactId);
            ps.setInt(3, contactId);
            ps.setInt(4, userId);
            ps.setInt(5, userId);
            ps.setInt(6, userId);
            ps.setLong(7, avantId);
            ps.setInt(8, limite);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    liste.add(lire(rs));
                }
            }
        }
        Collections.reverse(liste);   // la requête prend les plus récents ; l'écran les veut dans l'ordre
        return liste;
    }

    /** Les messages reçus pendant que l'utilisateur était hors ligne. */
    public List<Message> enAttente(int destinataireId) throws SQLException {
        String sql = SELECT + "WHERE m.destinataire_id = ? AND m.statut = 'ENVOYE' ORDER BY m.id";
        List<Message> liste = new ArrayList<>();
        try (Connection c = Database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, destinataireId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    liste.add(lire(rs));
                }
            }
        }
        return liste;
    }

    /** Passe un message à DISTRIBUE ou LU ; un message déjà LU le reste (le destinataire a pu le lire très vite). */
    public void updateStatut(long messageId, StatutMessage statut) throws SQLException {
        String sql = "UPDATE message SET statut = ? WHERE id = ? AND statut <> 'LU'";
        try (Connection c = Database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, statut.name());
            ps.setLong(2, messageId);
            ps.executeUpdate();
        }
    }

    /** Passe à LU les messages d'expediteurId vers destinataireId qui ne le sont pas encore ; renvoie leur nombre. */
    public int marquerLus(int expediteurId, int destinataireId) throws SQLException {
        String sql = "UPDATE message SET statut = 'LU' WHERE expediteur_id = ? AND destinataire_id = ? AND statut <> 'LU'";
        try (Connection c = Database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, expediteurId);
            ps.setInt(2, destinataireId);
            return ps.executeUpdate();
        }
    }

    /** Un message par son id (sans le contenu du fichier), ou null s'il n'existe pas. */
    public Message findById(long id) throws SQLException {
        try (Connection c = Database.getConnection();
             PreparedStatement ps = c.prepareStatement(SELECT + "WHERE m.id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? lire(rs) : null;
            }
        }
    }

    /** Supprimer pour tout le monde : le texte est effacé de la base, seule la trace « supprimé » reste. */
    public void supprimerPourTous(long id) throws SQLException {
        String sql = "UPDATE message SET supprime_pour_tous = TRUE, "
                   + "contenu = CASE WHEN type = 'TEXTE' THEN '' ELSE NULL END WHERE id = ?";   // '' : la contrainte veut un texte
        try (Connection c = Database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, id);
            ps.executeUpdate();
        }
    }

    /** Supprimer pour moi : le message disparaît de l'historique de l'expéditeur, ou de celui du destinataire. */
    public void masquer(long id, boolean pourExpediteur) throws SQLException {
        String sql = pourExpediteur
                ? "UPDATE message SET supprime_expediteur = TRUE WHERE id = ?"
                : "UPDATE message SET supprime_destinataire = TRUE WHERE id = ?";
        try (Connection c = Database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, id);
            ps.executeUpdate();
        }
    }

    private Message lire(ResultSet rs) throws SQLException {
        boolean supprime = rs.getBoolean("supprime_pour_tous");
        Message m = new Message(rs.getInt("expediteur_id"), rs.getInt("destinataire_id"),
                TypeMessage.valueOf(rs.getString("type")), supprime ? null : rs.getString("contenu"));
        m.setSupprime(supprime);
        m.setId(rs.getLong("id"));
        m.setDateEnvoi(rs.getObject("date_envoi", LocalDateTime.class));
        m.setStatut(StatutMessage.valueOf(rs.getString("statut")));
        int fichierId = rs.getInt("fichier_id");
        if (!rs.wasNull() && !supprime) {                   // un message supprimé ne montre plus son fichier
            Fichier f = new Fichier(rs.getString("nom_original"), rs.getString("type_mime"), rs.getLong("taille"));
            f.setId(fichierId);
            m.setFichier(f);
        }
        return m;
    }
}
