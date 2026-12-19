package ma.ensi.messagerie.common;

import java.io.*;

/** Un bloc audio de 20 ms ou une image JPEG, échangé sur le canal média (format : section 4). */
public record MediaFrame(int callId, int senderId, byte kind, long timestamp, byte[] data) {
    public static final byte AUDIO = 0, VIDEO = 1;
    private static final int TAILLE_MAX = 1_000_000;   // refuse une frame aberrante au lieu de saturer la mémoire

    public void writeTo(DataOutputStream out) throws IOException {
        out.writeInt(callId);
        out.writeInt(senderId);
        out.writeByte(kind);
        out.writeLong(timestamp);
        out.writeInt(data.length);
        out.write(data);
        out.flush();
    }

    public static MediaFrame readFrom(DataInputStream in) throws IOException {
        int callId = in.readInt();
        int senderId = in.readInt();
        byte kind = in.readByte();
        long timestamp = in.readLong();
        int n = in.readInt();
        if (n < 0 || n > TAILLE_MAX) throw new IOException("Frame invalide : " + n + " octets");
        byte[] data = new byte[n];
        in.readFully(data);
        return new MediaFrame(callId, senderId, kind, timestamp, data);
    }
}
