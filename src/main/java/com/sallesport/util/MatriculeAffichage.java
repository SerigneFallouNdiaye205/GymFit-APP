package com.sallesport.util;

/**
 * Traduit un ancien matricule technique {@code MB0001} en reference officielle
 * {@code GYM-000001}.
 *
 * <p>Depuis la migration, la base stocke directement {@code GYM-000001} : la
 * conversion ne sert plus qu'aux fiches historiques encore au format MB. La
 * valeur brute de la table reste prioritaire pour l'affichage d'une carte ou
 * d'une fiche.</p>
 *
 * <p>Conserve pour la compatibilité des appelants existants : les règles de
 * format vivent désormais dans {@link MatriculeUtil}.</p>
 */
public final class MatriculeAffichage {

    private MatriculeAffichage() {}

    /** {@code MB0001} devient {@code GYM-000001}. */
    public static String deNumero(String numeroMembre) {
        if (numeroMembre == null) {
            return "";
        }
        String brut = numeroMembre.trim();
        return MatriculeUtil.estTechnique(brut)
                ? MatriculeUtil.versAffichage(brut)
                : brut;
    }

    /** {@code GYM-000001} redonne {@code MB0001}. */
    public static String versNumero(String matricule) {
        if (matricule == null) {
            return "";
        }
        String brut = matricule.trim();
        return MatriculeUtil.estAffichage(brut)
                ? MatriculeUtil.versTechnique(brut)
                : brut;
    }

    /** Texte indexe pour que la recherche trouve les deux ecritures. */
    public static String pourRecherche(String numeroMembre) {
        String brut = numeroMembre == null ? "" : numeroMembre.trim();
        String affiche = deNumero(brut);
        return affiche.equals(brut) ? brut : brut + " " + affiche;
    }
}
