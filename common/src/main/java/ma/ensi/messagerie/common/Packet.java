package ma.ensi.messagerie.common;

import java.io.Serializable;

/** Enveloppe de tout ce qui circule sur le canal TCP 5000 : un type et ses données. */
public record Packet(PacketType type, Serializable data) implements Serializable {
}
