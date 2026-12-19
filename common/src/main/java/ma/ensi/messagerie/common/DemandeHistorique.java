package ma.ensi.messagerie.common;

import java.io.Serializable;

/** Données de HISTORY_REQUEST : la conversation voulue, et les messages plus anciens que avantId. */
public record DemandeHistorique(int contactId, long avantId) implements Serializable {
}