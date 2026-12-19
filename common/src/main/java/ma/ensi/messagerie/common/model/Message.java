package ma.ensi.messagerie.common.model;

import java.io.Serializable;
import java.time.LocalDateTime;

/** Un message privé (V1) : du texte, et éventuellement un fichier joint. */
public class Message implements Serializable {

    private static final long serialVersionUID = 1L;

    private long id;
    private int expediteurId;
    private int destinataireId;
    private TypeMessage type;
    private String contenu;
    private Fichier fichier;
    private LocalDateTime dateEnvoi;
    private StatutMessage statut = StatutMessage.ENVOYE;
    private boolean supprime;          // supprimé pour tout le monde : il ne reste que « Ce message a été supprimé »

    public Message(int expediteurId, int destinataireId, TypeMessage type, String contenu) {
        this.expediteurId = expediteurId;
        this.destinataireId = destinataireId;
        this.type = type;
        this.contenu = contenu;
    }

    public long getId() { return id; }
    public int getExpediteurId() { return expediteurId; }
    public int getDestinataireId() { return destinataireId; }
    public TypeMessage getType() { return type; }
    public String getContenu() { return contenu; }
    public Fichier getFichier() { return fichier; }
    public LocalDateTime getDateEnvoi() { return dateEnvoi; }
    public StatutMessage getStatut() { return statut; }
    public boolean isSupprime() { return supprime; }

    public void setId(long id) { this.id = id; }
    public void setFichier(Fichier fichier) { this.fichier = fichier; }
    public void setDateEnvoi(LocalDateTime dateEnvoi) { this.dateEnvoi = dateEnvoi; }
    public void setStatut(StatutMessage statut) { this.statut = statut; }
    public void setSupprime(boolean supprime) { this.supprime = supprime; }
}
