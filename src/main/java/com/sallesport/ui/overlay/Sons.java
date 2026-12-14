package com.sallesport.ui.overlay;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;

public final class Sons {

    private static final float FREQUENCE = 44_100f;
    private static final AudioFormat FORMAT =
            new AudioFormat(FREQUENCE, 16, 1, true, false);
    private static final double VOLUME = 0.22;

    private Sons() {}

    public static void succes() {
        jouer(new int[]{880, 1318}, 70, 10);
    }

    public static void avertissement() {
        jouer(new int[]{660, 660}, 90, 50);
    }

    public static void erreur() {
        jouer(new int[]{330, 220}, 140, 55);
    }

    private static void jouer(int[] notes, int dureeMs, int pauseMs) {
        Thread fil = new Thread(() -> {
            try (SourceDataLine ligne = AudioSystem.getSourceDataLine(FORMAT)) {
                ligne.open(FORMAT);
                ligne.start();
                for (int i = 0; i < notes.length; i++) {
                    if (i > 0) {
                        silence(ligne, pauseMs);
                    }
                    note(ligne, notes[i], dureeMs);
                }
                ligne.drain();
            } catch (Exception e) {
                // Pas de carte son, pas de peripherique : le bandeau suffit.
            }
        }, "gymfit-retour-sonore");
        fil.setDaemon(true);
        fil.start();
    }

    private static void note(SourceDataLine ligne, int frequence, int dureeMs) {
        int echantillons = Math.max(1, (int) (FREQUENCE * dureeMs / 1000));
        byte[] octets = new byte[echantillons * 2];
        int fondu = Math.max(1, (int) (FREQUENCE * 0.006));
        for (int i = 0; i < echantillons; i++) {
            double enveloppe = 1.0;
            if (i < fondu) {
                enveloppe = i / (double) fondu;
            } else if (i > echantillons - fondu) {
                enveloppe = (echantillons - i) / (double) fondu;
            }
            double onde = Math.sin(2 * Math.PI * frequence * i / FREQUENCE);
            short valeur = (short) (onde * Short.MAX_VALUE * VOLUME * enveloppe);
            octets[2 * i] = (byte) (valeur & 0xff);
            octets[2 * i + 1] = (byte) ((valeur >> 8) & 0xff);
        }
        ligne.write(octets, 0, octets.length);
    }

    private static void silence(SourceDataLine ligne, int dureeMs) {
        int echantillons = Math.max(1, (int) (FREQUENCE * dureeMs / 1000));
        ligne.write(new byte[echantillons * 2], 0, echantillons * 2);
    }
}
