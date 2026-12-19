package ma.ensi.messagerie.client.media;

import org.bytedeco.javacpp.BytePointer;
import org.bytedeco.javacpp.IntPointer;
import org.bytedeco.opencv.opencv_core.Mat;
import org.bytedeco.opencv.opencv_core.Size;
import org.bytedeco.opencv.opencv_videoio.VideoCapture;

import java.util.function.Consumer;

import static org.bytedeco.opencv.global.opencv_imgcodecs.IMWRITE_JPEG_QUALITY;
import static org.bytedeco.opencv.global.opencv_imgcodecs.imencode;
import static org.bytedeco.opencv.global.opencv_imgproc.resize;
import static org.bytedeco.opencv.global.opencv_videoio.*;

/** La caméra : environ 12 images JPEG par seconde, de 320 pixels de large, données à sortie. */
public class CameraCapture {

    private static final int LARGEUR = 320;
    private static final long INTERVALLE_MS = 80;            // 1000 / 80 = 12,5 images par seconde

    private volatile boolean actif;

    /** Ouvre la caméra dans son propre thread : cela peut prendre quelques secondes. siEchec est appelé si elle manque. */
    public void start(Consumer<byte[]> sortie, Runnable siEchec) {
        actif = true;
        Thread t = new Thread(() -> {
            VideoCapture camera = null;
            try {
                boolean windows = System.getProperty("os.name").startsWith("Windows");
                camera = new VideoCapture(0, windows ? CAP_DSHOW : CAP_ANY);   // DirectShow s'ouvre plus vite sous Windows
                if (!camera.isOpened()) {
                    siEchec.run();
                    return;
                }
                camera.set(CAP_PROP_FRAME_WIDTH, 640);
                camera.set(CAP_PROP_FRAME_HEIGHT, 480);
                Mat image = new Mat();
                Mat petite = new Mat();
                Size taille = null;
                BytePointer extension = new BytePointer(".jpg");
                IntPointer qualite = new IntPointer(IMWRITE_JPEG_QUALITY, 60);   // 60 % : environ 10 Ko par image
                long dernier = 0;
                while (actif && camera.read(image)) {
                    long maintenant = System.currentTimeMillis();
                    if (image.empty() || maintenant - dernier < INTERVALLE_MS) {
                        continue;                            // on lit toutes les images pour ne pas prendre de retard
                    }
                    dernier = maintenant;
                    if (taille == null) {
                        taille = new Size(LARGEUR, image.rows() * LARGEUR / image.cols());   // garde les proportions
                    }
                    resize(image, petite, taille);
                    try (BytePointer jpeg = new BytePointer()) {
                        if (imencode(extension, petite, jpeg, qualite)) {
                            byte[] octets = new byte[(int) jpeg.limit()];
                            jpeg.get(octets);
                            sortie.accept(octets);
                        }
                    }
                }
            } catch (Exception | LinkageError e) {
                siEchec.run();                               // OpenCV absent ou caméra débranchée
            } finally {
                if (camera != null) {
                    camera.release();
                }
            }
        }, "capture-video");
        t.setDaemon(true);
        t.start();
    }

    /** Le thread s'arrête à la prochaine image et libère la caméra lui-même. */
    public void stop() {
        actif = false;
    }
}