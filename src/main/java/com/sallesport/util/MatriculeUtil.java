package com.sallesport.util;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Point unique de normalisation et de conversion des matricules.
 *
 * <p>Deux écritures coexistent : le matricule technique stocké en base
 * ({@code MB0001}) et la référence affichée sur les cartes ({@code GYM-000001}).
 * La saisie au comptoir accepte les deux, avec ou sans espaces, en minuscules
 * comme en majuscules. Toute règle de format doit passer par cette classe :
 * une correction future (nouveau préfixe, longueur différente) ne se fait
 * alors qu'à un seul endroit.</p>
 *
 * <p><strong>Migration.</strong> La base historique utilisait {@code MB0001}.
 * Le format officiel stocké et affiché est désormais {@code GYM-000001}. Les
 * deux formes restent acceptées en saisie et en recherche, pour les cartes et
 * les liens déjà imprimés.</p>
 */
public final class MatriculeUtil {

    private static final Pattern TECHNIQUE =
            Pattern.compile("^MB\\s*0*(\\d+)$", Pattern.CASE_INSENSITIVE);
    private static final Pattern AFFICHE =
            Pattern.compile("^GYM\\s*-?\\s*0*(\\d+)$", Pattern.CASE_INSENSITIVE);

    private MatriculeUtil() {
    }

    /** Majuscules, sans espace intérieur ni extérieur. */
    public static String normaliser(String saisie) {
        if (saisie == null) {
            return "";
        }
        return saisie.trim().replaceAll("\\s+", "").toUpperCase(Locale.ROOT);
    }

    /** Vrai si la saisie peut désigner un matricule (forme technique ou affichée). */
    public static boolean formatValide(String saisie) {
        String brut = normaliser(saisie);
        return TECHNIQUE.matcher(brut).matches() || AFFICHE.matcher(brut).matches();
    }

    /** Vrai si la saisie est déjà au format technique {@code MB0001}. */
    public static boolean estTechnique(String saisie) {
        return TECHNIQUE.matcher(normaliser(saisie)).matches();
    }

    /** Vrai si la saisie est au format affiché {@code GYM-000001}. */
    public static boolean estAffichage(String saisie) {
        return AFFICHE.matcher(normaliser(saisie)).matches();
    }

    /**
     * Convertit une saisie libre en matricule technique pour la base.
     * {@code GYM-000001}, {@code gym 1} et {@code MB1} donnent {@code MB0001}.
     */
    public static String versTechnique(String saisie) {
        String brut = normaliser(saisie);
        Matcher affiche = AFFICHE.matcher(brut);
        if (affiche.matches()) {
            return String.format(Locale.ROOT, "MB%04d", Long.parseLong(affiche.group(1)));
        }
        Matcher technique = TECHNIQUE.matcher(brut);
        if (technique.matches()) {
            return String.format(Locale.ROOT, "MB%04d", Long.parseLong(technique.group(1)));
        }
        return brut;
    }

    /**
     * Convertit un matricule technique en référence affichée.
     * {@code MB0001} et {@code GYM-1} donnent {@code GYM-000001}.
     */
    public static String versAffichage(String saisie) {
        String brut = normaliser(saisie);
        Matcher technique = TECHNIQUE.matcher(brut);
        if (technique.matches()) {
            return String.format(Locale.ROOT, "GYM-%06d", Long.parseLong(technique.group(1)));
        }
        Matcher affiche = AFFICHE.matcher(brut);
        if (affiche.matches()) {
            return String.format(Locale.ROOT, "GYM-%06d", Long.parseLong(affiche.group(1)));
        }
        return brut;
    }

    /** Les deux formes d'un matricule, pour une recherche SQL tolérante. */
    public static String pourRecherche(String saisie) {
        if (!formatValide(saisie)) {
            return normaliser(saisie);
        }
        return versTechnique(saisie) + " " + versAffichage(saisie);
    }
}
