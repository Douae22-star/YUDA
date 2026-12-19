package ma.ensi.messagerie.server.service;

import ma.ensi.messagerie.common.model.Utilisateur;
import ma.ensi.messagerie.server.dao.UtilisateurDAO;
import org.mindrot.jbcrypt.BCrypt;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.Iterator;
import java.util.List;

/** Inscription, connexion et déconnexion. Les mots de passe ne sont stockés que hachés avec BCrypt. */
public class AuthService {

    private final UtilisateurDAO utilisateurs = new UtilisateurDAO();

    /** Crée le compte et le met en ligne. Lève IllegalArgumentException avec un message lisible si refusé. */
    public Utilisateur register(String username, String motDePasse, String nomAffiche) throws SQLException {
        if (username == null || !username.matches("[a-zA-Z0-9_]{3,50}")) {
            throw new IllegalArgumentException("Nom d'utilisateur : de 3 à 50 lettres, chiffres ou _");
        }
        if (motDePasse == null || motDePasse.length() < 4) {
            throw new IllegalArgumentException("Mot de passe : au moins 4 caractères");
        }
        if (nomAffiche == null || nomAffiche.isBlank() || nomAffiche.length() > 100) {
            throw new IllegalArgumentException("Nom affiché : de 1 à 100 caractères");
        }
        if (utilisateurs.findByUsername(username) != null) {
            throw new IllegalArgumentException("Ce nom d'utilisateur est déjà pris");
        }
        Utilisateur u = utilisateurs.insert(username, BCrypt.hashpw(motDePasse, BCrypt.gensalt()), nomAffiche.trim());
        utilisateurs.updateStatut(u.getId(), true);
        u.setEnLigne(true);
        return u;
    }

    /** Le compte si le mot de passe est bon (et le met en ligne), sinon null. */
    public Utilisateur login(String username, String motDePasse) throws SQLException {
        if (username == null || motDePasse == null) {
            return null;
        }
        String hash = utilisateurs.findMotDePasse(username);
        if (hash == null || !BCrypt.checkpw(motDePasse, hash)) {
            return null;
        }
        Utilisateur u = utilisateurs.findByUsername(username);
        utilisateurs.updateStatut(u.getId(), true);
        u.setEnLigne(true);
        return u;
    }

    public void logout(int userId) throws SQLException {
        utilisateurs.updateStatut(userId, false);
    }

    /**
     * Nouvelle photo de profil : vérifie que c'est une vraie image, la recadre en carré 400 × 400 (assez grand pour l'afficher en grand),
     * l'enregistre dans uploads/profils/<id>.jpg et renvoie la miniature JPEG.
     */
    public byte[] changerPhoto(int userId, byte[] image) throws SQLException, IOException {
        if (image == null || image.length == 0) {
            throw new IllegalArgumentException("Cette photo est vide");
        }
        if (image.length > 10 * 1024 * 1024) {
            throw new IllegalArgumentException("Photo de profil : 10 Mo au plus");
        }
        BufferedImage source;
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(image))) {
            Iterator<ImageReader> lecteurs = ImageIO.getImageReaders(in);
            if (!lecteurs.hasNext()) {
                throw new IllegalArgumentException("Ce fichier n'est pas une image (JPEG, PNG, GIF ou BMP)");
            }
            ImageReader lecteur = lecteurs.next();
            try {
                lecteur.setInput(in);
                if (lecteur.getWidth(0) > 8000 || lecteur.getHeight(0) > 8000) {   // lu avant de décoder : protège la mémoire
                    throw new IllegalArgumentException("Photo trop grande : 8000 × 8000 pixels au plus");
                }
                source = lecteur.read(0);
            } finally {
                lecteur.dispose();
            }
        } catch (IOException e) {
            throw new IllegalArgumentException("Cette image est illisible");
        }
        int cote = Math.min(source.getWidth(), source.getHeight());   // carré du milieu de la photo
        int taille = 400;
        BufferedImage miniature = new BufferedImage(taille, taille, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = miniature.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setColor(Color.WHITE);                                       // fond des images transparentes
        g.fillRect(0, 0, taille, taille);
        g.drawImage(source, 0, 0, taille, taille, (source.getWidth() - cote) / 2, (source.getHeight() - cote) / 2,
                (source.getWidth() + cote) / 2, (source.getHeight() + cote) / 2, null);
        g.dispose();
        ByteArrayOutputStream jpeg = new ByteArrayOutputStream();
        ImageIO.write(miniature, "jpg", jpeg);
        Path chemin = Path.of("uploads", "profils", userId + ".jpg");  // nom choisi par le serveur, jamais par le client
        Files.createDirectories(chemin.getParent());
        Files.write(chemin, jpeg.toByteArray());
        utilisateurs.updatePhoto(userId, "uploads/profils/" + userId + ".jpg");
        return jpeg.toByteArray();
    }

    /** Tous les comptes, avec leur statut en ligne. */
    public List<Utilisateur> contacts() throws SQLException {
        return utilisateurs.findAll();
    }
}
