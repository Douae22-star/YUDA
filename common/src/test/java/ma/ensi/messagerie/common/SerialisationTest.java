package ma.ensi.messagerie.common;

import ma.ensi.messagerie.common.model.Message;
import ma.ensi.messagerie.common.model.StatutMessage;
import ma.ensi.messagerie.common.model.TypeMessage;
import org.junit.jupiter.api.Test;

import java.io.*;

import static org.junit.jupiter.api.Assertions.*;

/** Vérifie que les objets traversent le réseau sans perdre de données. */
class SerialisationTest {

    @Test
    void unPacketAvecUnMessageArriveIntact() throws Exception {
        Message m = new Message(1, 2, TypeMessage.TEXTE, "Bonjour Sara");
        m.setId(42);
        Packet envoye = new Packet(PacketType.MESSAGE, m);

        // Écrit le paquet comme sur une socket, puis le relit
        ByteArrayOutputStream octets = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(octets)) {
            out.writeObject(envoye);
        }
        Packet recu;
        try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(octets.toByteArray()))) {
            recu = (Packet) in.readObject();
        }

        assertEquals(PacketType.MESSAGE, recu.type());
        Message r = (Message) recu.data();
        assertEquals(42, r.getId());
        assertEquals(1, r.getExpediteurId());
        assertEquals(2, r.getDestinataireId());
        assertEquals("Bonjour Sara", r.getContenu());
        assertEquals(StatutMessage.ENVOYE, r.getStatut());
    }

    @Test
    void uneMediaFrameArriveIntacte() throws Exception {
        MediaFrame envoyee = new MediaFrame(7, 2, MediaFrame.AUDIO, 123L, new byte[]{1, 2, 3});

        ByteArrayOutputStream octets = new ByteArrayOutputStream();
        envoyee.writeTo(new DataOutputStream(octets));
        MediaFrame recue = MediaFrame.readFrom(new DataInputStream(new ByteArrayInputStream(octets.toByteArray())));

        assertEquals(7, recue.callId());
        assertEquals(2, recue.senderId());
        assertEquals(MediaFrame.AUDIO, recue.kind());
        assertArrayEquals(new byte[]{1, 2, 3}, recue.data());
    }
}