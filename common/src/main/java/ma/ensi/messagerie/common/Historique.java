package ma.ensi.messagerie.common;

import ma.ensi.messagerie.common.model.Message;

import java.io.Serializable;
import java.util.ArrayList;

/** Données de HISTORY : les messages d'une conversation, du plus ancien au plus récent. */
public record Historique(int contactId, ArrayList<Message> messages) implements Serializable {
}