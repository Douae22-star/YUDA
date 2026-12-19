package ma.ensi.messagerie.client.media;

import javax.sound.sampled.*;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.function.Consumer;

/** Le micro : découpe le son en blocs de 20 ms et les donne à sortie. */
public class AudioCapture {

    /** 16 000 échantillons par seconde, 16 bits, mono, signé, little-endian. */
    public static final AudioFormat FORMAT = new AudioFormat(16000f, 16, 1, true, false);

    private volatile boolean actif;
    private TargetDataLine micro;

    public void start(Consumer<byte[]> sortie) throws LineUnavailableException {
        micro = AudioSystem.getTargetDataLine(FORMAT);
        micro.open(FORMAT);
        micro.start();
        actif = true;
        Thread t = new Thread(() -> {
            byte[] bloc = new byte[640];                      // 20 ms = 16 000 × 0,02 × 2 octets
            try {
                while (actif) {
                    int n = micro.read(bloc, 0, bloc.length);
                    if (n > 0) {
                        sortie.accept(Arrays.copyOf(bloc, n));
                    }
                }
            } catch (RuntimeException e) {
                // micro fermé pendant la lecture : fin de l'appel
            }
        }, "capture-audio");
        t.setDaemon(true);
        t.start();
    }

    /** Le son enregistré, mis dans un fichier WAV : lisible par javax.sound et par tous les lecteurs. */
    public static byte[] enWav(byte[] pcm) throws IOException {
        ByteArrayOutputStream wav = new ByteArrayOutputStream();
        AudioSystem.write(new AudioInputStream(new ByteArrayInputStream(pcm), FORMAT, pcm.length / FORMAT.getFrameSize()),
                AudioFileFormat.Type.WAVE, wav);
        return wav.toByteArray();
    }

    public void stop() {
        actif = false;
        if (micro != null) {
            micro.stop();
            micro.close();
        }
    }
}
