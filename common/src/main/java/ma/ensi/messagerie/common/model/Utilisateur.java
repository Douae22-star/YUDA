package ma.ensi.messagerie.common.model;

import java.io.Serializable;
import java.time.LocalDateTime;

/** Un compte, tel qu'il circule sur le réseau. Le mot de passe n'y figure jamais. */
public class Utilisateur implements Serializable {

    private static final long serialVersionUID = 1L;

    private int id;
    private String username;
    private String nomAffiche;
    private byte[] photo;             // photo de profil en JPEG 400 × 400, ou null : on affiche l'initiale
    private boolean enLigne;
    private LocalDateTime vuLe;       // dernière fois en ligne, ou null s'il ne s'est jamais connecté

    public Utilisateur(int id, String username, String nomAffiche) {
        this.id = id;
        this.username = username;
        this.nomAffiche = nomAffiche;
    }

    public int getId() { return id; }
    public String getUsername() { return username; }
    public String getNomAffiche() { return nomAffiche; }
    public byte[] getPhoto() { return photo; }
    public boolean isEnLigne() { return enLigne; }
    public LocalDateTime getVuLe() { return vuLe; }

    public void setPhoto(byte[] photo) { this.photo = photo; }
    public void setEnLigne(boolean enLigne) { this.enLigne = enLigne; }
    public void setVuLe(LocalDateTime vuLe) { this.vuLe = vuLe; }

    @Override
    public String toString() {
        return nomAffiche;   // texte affiché dans la liste des connectés
    }
}
