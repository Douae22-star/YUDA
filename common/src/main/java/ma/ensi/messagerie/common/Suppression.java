package ma.ensi.messagerie.common;

import java.io.Serializable;

/** MESSAGE_DELETE : supprimer le message messageId pour moi seulement, ou pour tout le monde (pourTous). */
public record Suppression(long messageId, boolean pourTous) implements Serializable {
}
