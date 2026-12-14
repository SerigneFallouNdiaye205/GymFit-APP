package com.sallesport.util;

import javafx.scene.image.WritableImage;

/**
 * Ancien point d'entrée de génération QR, conservé pour les appelants
 * historiques. Toute nouvelle génération doit passer par {@link QrUtil}.
 *
 * @deprecated utiliser {@link QrUtil}
 */
@Deprecated
public final class QRCodeUtil {

    private QRCodeUtil() {
    }

    /** Génère l'image JavaFX d'un QR à partir d'un contenu déjà construit. */
    public static WritableImage generer(String contenu, int taille) {
        return QrUtil.versImageFx(contenu, taille);
    }

    /** Ancien format {@code GYMFIT:MB0001} : ne contient pas de jeton. */
    public static String contenuPresence(String numeroMembre) {
        return "GYMFIT:" + numeroMembre;
    }

    /** Extrait le matricule d'un ancien contenu {@code GYMFIT:...}. */
    public static String extraireNumero(String contenu) {
        if (contenu == null) {
            return null;
        }
        String texte = contenu.trim();
        if (texte.toUpperCase(java.util.Locale.ROOT).startsWith("GYMFIT:")) {
            texte = texte.substring("GYMFIT:".length()).trim();
        }
        return texte.isEmpty() ? null : texte;
    }
}
