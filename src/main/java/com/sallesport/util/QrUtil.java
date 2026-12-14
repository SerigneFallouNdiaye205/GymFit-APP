package com.sallesport.util;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;

import javafx.scene.image.PixelWriter;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Génération et lecture du contenu des QR codes de pointage.
 *
 * <p>Contenu : {@code GYM-000001|<jeton>} où le jeton est un UUID sans tirets
 * (32 caractères hexadécimaux). Le matricule seul ne suffit pas : sans le
 * jeton, un QR fabriqué à la main est refusé.</p>
 */
public final class QrUtil {

    /** Format exact attendu par le lecteur : 6 chiffres + jeton de 32 hexa. */
    public static final String FORMAT = "^GYM-\\d{6}\\|[0-9a-f]{32}$";

    private static final Pattern FORMAT_COMPILE = Pattern.compile(FORMAT);
    private static final Pattern CONTENU =
            Pattern.compile("^GYM-(\\d{6})\\|([0-9a-f]{32})$");
    private static final int MARGE = 1;
    private static final ErrorCorrectionLevel NIVEAU = ErrorCorrectionLevel.M;

    private QrUtil() {
    }

    /** Résultat de l'analyse d'un contenu scanné. */
    public record Contenu(String matriculeAffiche, String matriculeTechnique, String jeton) {
    }

    /** Un nouveau jeton opaque, non devinable. */
    public static String nouveauJeton() {
        return UUID.randomUUID().toString().replace("-", "").toLowerCase(Locale.ROOT);
    }

    /** Construit le texte encodé dans le QR d'une carte. */
    public static String contenuPresence(String numeroMembre, String jeton) {
        if (numeroMembre == null || numeroMembre.isBlank()) {
            throw new IllegalArgumentException("Le matricule est obligatoire pour générer le QR.");
        }
        if (jeton == null || jeton.isBlank()) {
            throw new IllegalArgumentException("Le jeton QR est obligatoire pour générer le QR.");
        }
        return MatriculeUtil.versAffichage(numeroMembre) + "|" + jeton.trim();
    }

    /** Vrai si le texte respecte strictement le format du QR de pointage. */
    public static boolean formatValide(String contenu) {
        return contenu != null && FORMAT_COMPILE.matcher(contenu.trim()).matches();
    }

    /**
     * Analyse un contenu scanné.
     *
     * @return le matricule affiché/technique et le jeton, ou {@code null} si
     *         le format ne correspond pas.
     */
    public static Contenu analyser(String contenu) {
        if (contenu == null) {
            return null;
        }
        Matcher correspondance = CONTENU.matcher(contenu.trim());
        if (!correspondance.matches()) {
            return null;
        }
        String matriculeAffiche = "GYM-" + correspondance.group(1);
        return new Contenu(
                matriculeAffiche,
                MatriculeUtil.versTechnique(matriculeAffiche),
                correspondance.group(2)
        );
    }

    /** Encode le texte en QR et renvoie les octets d'un PNG noir sur blanc. */
    public static byte[] genererPng(String texte, int taille) {
        if (texte == null || texte.isBlank()) {
            throw new IllegalArgumentException("Le contenu du code QR ne peut pas être vide.");
        }
        if (taille <= 0) {
            throw new IllegalArgumentException("La taille du QR doit être positive.");
        }
        try {
            BitMatrix matrice = matrice(texte, taille);
            BufferedImage image = new BufferedImage(
                    matrice.getWidth(), matrice.getHeight(), BufferedImage.TYPE_INT_RGB);
            for (int y = 0; y < matrice.getHeight(); y++) {
                for (int x = 0; x < matrice.getWidth(); x++) {
                    image.setRGB(x, y, matrice.get(x, y) ? 0x000000 : 0xFFFFFF);
                }
            }
            ByteArrayOutputStream sortie = new ByteArrayOutputStream();
            ImageIO.write(image, "png", sortie);
            return sortie.toByteArray();
        } catch (WriterException | IOException e) {
            throw new IllegalStateException("Génération du code QR impossible.", e);
        }
    }

    /** Encode le texte en QR et renvoie une image JavaFX. */
    public static WritableImage versImageFx(String texte, int taille) {
        if (texte == null || texte.isBlank()) {
            throw new IllegalArgumentException("Le contenu du code QR ne peut pas être vide.");
        }
        if (taille <= 0) {
            throw new IllegalArgumentException("La taille du QR doit être positive.");
        }
        try {
            BitMatrix matrice = matrice(texte, taille);
            int largeur = matrice.getWidth();
            int hauteur = matrice.getHeight();
            WritableImage image = new WritableImage(largeur, hauteur);
            PixelWriter pixel = image.getPixelWriter();
            for (int y = 0; y < hauteur; y++) {
                for (int x = 0; x < largeur; x++) {
                    pixel.setColor(x, y, matrice.get(x, y) ? Color.BLACK : Color.WHITE);
                }
            }
            return image;
        } catch (WriterException e) {
            throw new IllegalStateException("Génération du code QR impossible.", e);
        }
    }

    private static BitMatrix matrice(String texte, int taille) throws WriterException {
        Map<EncodeHintType, Object> indices = new EnumMap<>(EncodeHintType.class);
        indices.put(EncodeHintType.ERROR_CORRECTION, NIVEAU);
        indices.put(EncodeHintType.MARGIN, MARGE);
        indices.put(EncodeHintType.CHARACTER_SET, StandardCharsets.UTF_8.name());
        return new QRCodeWriter().encode(texte, BarcodeFormat.QR_CODE, taille, taille, indices);
    }
}
