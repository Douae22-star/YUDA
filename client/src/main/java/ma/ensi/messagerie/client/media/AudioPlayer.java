package ma.ensi.messagerie.client.media;

import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.SourceDataLine;

/** Le haut-parleur : joue les blocs de son reçus, avec 200 ms de réserve au plus pour garder peu de retard. */
public class AudioPlayer {

    private final SourceDataLine hautParleur;

    public AudioPlayer() throws LineUnavailableException {
        hautParleur = AudioSystem.getSourceDataLine(AudioCapture.FORMAT);
        hautParleur.open(AudioCapture.FORMAT, 640 * 10);    // 10 blocs de 20 ms
        hautParleur.start();
    }

    public void play(byte[] pcm) {
        try {
            if (hautParleur.available() >= pcm.length) {     // réserve pleine : on saute le bloc, le retard ne grandit pas
                hautParleur.write(pcm, 0, pcm.length);
            }
        } catch (RuntimeException e) {
            // haut-parleur fermé : fin de l'appel
        }
    }

    public void stop() {
        hautParleur.stop();
        hautParleur.close();
    }
}