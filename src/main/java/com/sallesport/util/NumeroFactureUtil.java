package com.sallesport.util;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Format du numéro de facture : {@code FAC-AAAA-NNNN}.
 *
 * <p>Le compteur repart de 1 chaque année. Il est stocké dans
 * {@code compteurs_facture} et incrémenté sous verrou
 * ({@code SELECT ... FOR UPDATE}) dans la transaction de création.
 * Au-delà de 9999, le numéro passe naturellement à cinq chiffres
 * ({@code FAC-2026-10000}), sans casser le format.</p>
 */
public final class NumeroFactureUtil {

    public static final String PREFIXE = "FAC";

    /**
     * Année sur exactement quatre chiffres, séquence sur au moins quatre.
     * Ce motif rejette notamment {@code FAC-26-0042} et {@code FAC-2026-42}.
     */
    private static final Pattern FORMAT =
            Pattern.compile("^" + PREFIXE + "-(\\d{4})-(\\d{4,})$");

    private NumeroFactureUtil() {
    }

    public static String formater(int annee, int sequence) {
        if (annee < 1000 || annee > 9999) {
            throw new IllegalArgumentException("Année invalide : " + annee);
        }
        if (sequence <= 0) {
            throw new IllegalArgumentException("Séquence invalide : " + sequence);
        }
        int largeur = Math.max(4, String.valueOf(sequence).length());
        return String.format(Locale.ROOT, "%s-%04d-%0" + largeur + "d", PREFIXE, annee, sequence);
    }

    /** Extrait l'année d'un numéro valide, sinon -1. */
    public static int extraireAnnee(String numero) {
        Matcher matcher = correspondre(numero);
        return matcher == null ? -1 : Integer.parseInt(matcher.group(1));
    }

    /** Extrait la séquence d'un numéro valide, sinon -1. */
    public static int extraireSequence(String numero) {
        Matcher matcher = correspondre(numero);
        return matcher == null ? -1 : Integer.parseInt(matcher.group(2));
    }

    public static boolean estValide(String numero) {
        return correspondre(numero) != null;
    }

    private static Matcher correspondre(String numero) {
        if (numero == null) {
            return null;
        }
        Matcher matcher = FORMAT.matcher(numero);
        return matcher.matches() ? matcher : null;
    }
}
