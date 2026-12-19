package ma.ensi.messagerie.common.model;

import java.io.Serializable;
import java.time.LocalDateTime;

/** Un appel audio ou vidéo entre deux utilisateurs (V1). */
public class Appel implements Serializable {

    private static final long serialVersionUID = 1L;

    private int id;
    private int initiateurId;
    private int destinataireId;
    private TypeAppel type;
    private StatutAppel statut = StatutAppel.EN_ATTENTE;
    private LocalDateTime debut;
    private LocalDateTime fin;
    private long jeton;   // secret du canal audio/vidéo, donné aux deux participants quand l'appel commence

    public Appel(int initiateurId, int destinataireId, TypeAppel type) {
        this.initiateurId = initiateurId;
        this.destinataireId = destinataireId;
        this.type = type;
    }

    public int getId() { return id; }
    public int getInitiateurId() { return initiateurId; }
    public int getDestinataireId() { return destinataireId; }
    public TypeAppel getType() { return type; }
    public StatutAppel getStatut() { return statut; }
    public LocalDateTime getDebut() { return debut; }
    public LocalDateTime getFin() { return fin; }
    public long getJeton() { return jeton; }

    public void setId(int id) { this.id = id; }
    public void setStatut(StatutAppel statut) { this.statut = statut; }
    public void setDebut(LocalDateTime debut) { this.debut = debut; }
    public void setFin(LocalDateTime fin) { this.fin = fin; }
    public void setJeton(long jeton) { this.jeton = jeton; }

    /** L'autre personne de l'appel, vue par userId. */
    public int autreParticipant(int userId) {
        return userId == initiateurId ? destinataireId : initiateurId;
    }
}