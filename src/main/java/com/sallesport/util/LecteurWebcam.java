package com.sallesport.util;

import com.github.sarxos.webcam.Webcam;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.NotFoundException;
import com.google.zxing.Result;
import com.google.zxing.client.j2se.BufferedImageLuminanceSource;
import com.google.zxing.common.HybridBinarizer;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Lecture des QR codes par webcam dans un thread daemon.
 *
 * <p>La capture et le décodage ZXing ne touchent jamais le thread JavaFX :
 * l'appelant reçoit les images et les contenus via des callbacks et doit
 * lui-même revenir sur le thread JavaFX avec {@code Platform.runLater}.</p>
 */
public final class LecteurWebcam {

    private static final long INTERVALLE_APERCU_MS = 90;
    private static final long INTERVALLE_DECODAGE_MS = 150;
    private static final long PAUSE_APRES_LECTURE_MS = 2_500;
    private static final long ATTENTE_IMAGE_MS = 40;

    private final Consumer<BufferedImage> surImage;
    private final Consumer<String> surLecture;
    private final Consumer<String> surEtat;

    private volatile boolean actif;
    private volatile Webcam webcam;
    private Thread thread;

    public LecteurWebcam(Consumer<BufferedImage> surImage,
                         Consumer<String> surLecture,
                         Consumer<String> surEtat) {
        this.surImage = surImage;
        this.surLecture = surLecture;
        this.surEtat = surEtat;
    }

    /** Noms des caméras détectées, sans les ouvrir. */
    public static List<String> listerCameras() {
        List<String> noms = new ArrayList<>();
        try {
            for (Webcam camera : Webcam.getWebcams()) {
                noms.add(camera.getName());
            }
        } catch (Exception ignoree) {
            // Aucun pilote / aucune caméra : la liste reste vide.
        }
        return noms;
    }

    public boolean estActif() {
        return actif;
    }

    public String nomCamera() {
        Webcam camera = webcam;
        return camera == null ? null : camera.getName();
    }

    /**
     * Ouvre la caméra et démarre la lecture. L'ouverture matérielle se fait
     * dans le thread daemon : elle peut prendre plusieurs secondes et ne doit
     * jamais figer l'interface JavaFX.
     */
    public void demarrer(String nomCamera) {
        arreter();
        actif = true;
        thread = new Thread(() -> ouvrirEtLire(nomCamera), "gymfit-lecteur-qr");
        thread.setDaemon(true);
        thread.start();
    }

    private void ouvrirEtLire(String nomCamera) {
        try {
            Webcam camera = nomCamera == null || nomCamera.isBlank()
                    ? Webcam.getDefault()
                    : Webcam.getWebcamByName(nomCamera);
            if (camera == null) {
                actif = false;
                surEtat.accept("Aucune caméra détectée. Branchez une webcam puis réessayez.");
                return;
            }
            // Publiée avant l'ouverture : arreter() peut ainsi fermer une
            // caméra dont l'ouverture est encore en cours.
            webcam = camera;
            camera.open();
            if (!actif) {
                fermerCamera();
                return;
            }
            surEtat.accept("Caméra active : " + camera.getName()
                    + ". Présentez le QR devant l'objectif.");
            boucle();
        } catch (Exception e) {
            actif = false;
            fermerCamera();
            surEtat.accept("Impossible d'ouvrir la caméra : " + message(e));
        }
    }

    public void arreter() {
        actif = false;
        if (thread != null) {
            thread.interrupt();
            thread = null;
        }
        fermerCamera();
    }

    private void fermerCamera() {
        Webcam camera = webcam;
        webcam = null;
        if (camera != null) {
            try {
                camera.close();
            } catch (Exception ignoree) {
                // La caméra peut déjà être fermée par le pilote.
            }
        }
    }

    private void boucle() {
        MultiFormatReader lecteur = new MultiFormatReader();
        Map<DecodeHintType, Object> indices = new EnumMap<>(DecodeHintType.class);
        indices.put(DecodeHintType.TRY_HARDER, Boolean.TRUE);

        long prochainApercu = 0L;
        long prochainDecodage = 0L;
        while (actif) {
            try {
                Webcam camera = webcam;
                if (camera == null || !camera.isOpen()) {
                    Thread.sleep(ATTENTE_IMAGE_MS);
                    continue;
                }
                BufferedImage image = camera.getImage();
                if (image == null) {
                    Thread.sleep(ATTENTE_IMAGE_MS);
                    continue;
                }

                long maintenant = System.currentTimeMillis();
                if (maintenant >= prochainApercu) {
                    prochainApercu = maintenant + INTERVALLE_APERCU_MS;
                    surImage.accept(image);
                }

                if (maintenant < prochainDecodage) {
                    Thread.sleep(ATTENTE_IMAGE_MS);
                    continue;
                }
                prochainDecodage = maintenant + INTERVALLE_DECODAGE_MS;

                try {
                    Result resultat = lecteur.decode(
                            new BinaryBitmap(new HybridBinarizer(
                                    new BufferedImageLuminanceSource(image))), indices);
                    if (resultat != null && resultat.getText() != null) {
                        surLecture.accept(resultat.getText());
                        // Évite de lire dix fois le même QR pendant que
                        // l'adhérent reste devant la caméra.
                        prochainDecodage = System.currentTimeMillis() + PAUSE_APRES_LECTURE_MS;
                        Thread.sleep(PAUSE_APRES_LECTURE_MS);
                    }
                } catch (NotFoundException rien) {
                    // Aucun QR dans cette image : on continue.
                } finally {
                    lecteur.reset();
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            } catch (Exception e) {
                if (actif) {
                    surEtat.accept("Lecture caméra interrompue : " + message(e));
                }
                return;
            }
        }
    }

    private static String message(Exception e) {
        return e.getMessage() == null || e.getMessage().isBlank()
                ? e.getClass().getSimpleName()
                : e.getMessage();
    }
}
