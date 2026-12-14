package com.sallesport.util;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;

/**
 * Petits signaux sonores du comptoir. Aucun fichier externe : les tonalités
 * sont synthétisées, ce qui évite un asset manquant sur un poste donné.
 */
public final class SonScan {

    private static final float FREQUENCE = 44_100f;
    private static final int ECHANTILLONS_PAR_MS = (int) (FREQUENCE / 1000f);

    private SonScan() {
    }

    /** Deux notes montantes : pointage accepté. */
    public static void succes() {
        jouer(new double[]{880.0, 1318.5}, 80);
    }

    /** Note basse et descendante : pointage refusé. */
    public static void refus() {
        jouer(new double[]{233.1, 196.0}, 150);
    }

    /** Note médiane unique : déjà pointé. */
    public static void dejaPointe() {
        jouer(new double[]{440.0}, 140);
    }

    private static void jouer(double[] notes, int dureeMs) {
        Thread fil = new Thread(() -> {
            try {
                int total = notes.length * dureeMs * ECHANTILLONS_PAR_MS;
                byte[] donnees = new byte[total * 2];
                int position = 0;
                for (double note : notes) {
                    int echantillons = dureeMs * ECHANTILLONS_PAR_MS;
                    int fondu = Math.max(1, ECHANTILLONS_PAR_MS / 4);
                    for (int i = 0; i < echantillons; i++) {
                        double enveloppe = 1.0;
                        if (i < fondu) {
                            enveloppe = (double) i / fondu;
                        } else if (i > echantillons - fondu) {
                            enveloppe = (double) (echantillons - i) / fondu;
                        }
                        double angle = 2.0 * Math.PI * note * i / FREQUENCE;
                        short valeur = (short) (Math.sin(angle) * enveloppe * Short.MAX_VALUE * 0.28);
                        donnees[position++] = (byte) (valeur & 0xff);
                        donnees[position++] = (byte) ((valeur >> 8) & 0xff);
                    }
                }
                AudioFormat format = new AudioFormat(FREQUENCE, 16, 1, true, false);
                try (SourceDataLine ligne = AudioSystem.getSourceDataLine(format)) {
                    ligne.open(format);
                    ligne.start();
                    ligne.write(donnees, 0, donnees.length);
                    ligne.drain();
                }
            } catch (Exception ignoree) {
                // Pas de carte son, ou ligne occupée : le visuel reste la source
                // d'information principale.
            }
        }, "gymfit-son-scan");
        fil.setDaemon(true);
        fil.start();
    }
}
