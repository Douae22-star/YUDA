package ma.ensi.messagerie.common.model;

import java.io.Serializable;

/** Un fichier ou une photo joint à un message. */
public class Fichier implements Serializable {

    private static final long serialVersionUID = 1L;

    private int id;
    private String nomOriginal;
    private String typeMime;
    private long taille;
    private byte[] donnees;   // rempli seulement pendant un envoi ou un téléchargement

    public Fichier(String nomOriginal, String typeMime, long taille) {
        this.nomOriginal = nomOriginal;
        this.typeMime = typeMime;
        this.taille = taille;
    }

    public int getId() { return id; }
    public String getNomOriginal() { return nomOriginal; }
    public String getTypeMime() { return typeMime; }
    public long getTaille() { return taille; }
    public byte[] getDonnees() { return donnees; }

    public void setId(int id) { this.id = id; }
    public void setDonnees(byte[] donnees) { this.donnees = donnees; }

    public boolean estImage() {
        return typeMime != null && typeMime.startsWith("image/");
    }
}