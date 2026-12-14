package com.sallesport.ui.theme;

import javafx.beans.value.ObservableValue;
import javafx.scene.Node;
import javafx.scene.paint.Color;

public final class Jetons {

    // ---- Surfaces -------------------------------------------------------
    public static final String FOND = "-gy-fond";
    public static final String SURFACE = "-gy-surface";
    public static final String SURFACE_2 = "-gy-surface-2";
    public static final String SURFACE_CREUSE = "-gy-surface-creuse";

    // ---- Bordures -------------------------------------------------------
    public static final String BORDURE = "-gy-bordure";
    public static final String BORDURE_LEGERE = "-gy-bordure-legere";
    public static final String BORDURE_FORTE = "-gy-bordure-forte";

    // ---- Texte ----------------------------------------------------------
    public static final String TEXTE = "-gy-texte";
    public static final String TEXTE_2 = "-gy-texte-2";
    public static final String TEXTE_3 = "-gy-texte-3";
    public static final String TEXTE_FORT = "-gy-texte-fort";
    public static final String TEXTE_INVERSE = "-gy-texte-inverse";

    // ---- Action ---------------------------------------------------------
    public static final String PRIMAIRE = "-gy-primaire";
    public static final String PRIMAIRE_SURVOL = "-gy-primaire-survol";
    public static final String PRIMAIRE_PRESSE = "-gy-primaire-presse";
    public static final String PRIMAIRE_FOND = "-gy-primaire-fond";
    public static final String FOCUS = "-gy-focus";

    // ---- Etats semantiques : chaque etat expose 3 canaux ---------------
    public static final String SUCCES_FOND = "-gy-succes-fond";
    public static final String SUCCES_BORDURE = "-gy-succes-bordure";
    public static final String SUCCES_TEXTE = "-gy-succes-texte";
    public static final String SUCCES_VIF = "-gy-succes-vif";

    public static final String ALERTE_FOND = "-gy-alerte-fond";
    public static final String ALERTE_BORDURE = "-gy-alerte-bordure";
    public static final String ALERTE_TEXTE = "-gy-alerte-texte";
    public static final String ALERTE_VIF = "-gy-alerte-vif";

    public static final String ERREUR_FOND = "-gy-erreur-fond";
    public static final String ERREUR_BORDURE = "-gy-erreur-bordure";
    public static final String ERREUR_TEXTE = "-gy-erreur-texte";
    public static final String ERREUR_VIF = "-gy-erreur-vif";

    public static final String INFO_FOND = "-gy-info-fond";
    public static final String INFO_BORDURE = "-gy-info-bordure";
    public static final String INFO_TEXTE = "-gy-info-texte";
    public static final String INFO_VIF = "-gy-info-vif";

    public static final String NEUTRE_FOND = "-gy-neutre-fond";
    public static final String NEUTRE_BORDURE = "-gy-neutre-bordure";
    public static final String NEUTRE_TEXTE = "-gy-neutre-texte";

    // ---- Ombres ---------------------------------------------------------
    public static final String OMBRE_FLOTTANTE = "-gy-ombre-flottante";
    public static final String OMBRE_DIALOGUE = "-gy-ombre-dialogue";
    public static final String OMBRE_VOILE = "-gy-ombre-voile";


    private static final Color REPLI = Color.BLACK;

    private Jetons() {}

    public static Color couleur(Node contexte, String jeton) {
        if (contexte == null) {
            throw new IllegalArgumentException("Le noeud de contexte ne peut pas etre nul.");
        }
        if (contexte.getScene() == null) {
            throw new IllegalStateException(
                    "Le noeud n'est pas encore attache a une scene : "
                    + "ThemeManager.appliquer(scene) doit avoir ete appele avant.");
        }
        Color valeur = lire(contexte, jeton);
        if (valeur == null) {
            throw new IllegalStateException(
                    "Jeton de couleur introuvable : " + jeton
                    + ". Declarez-le dans tokens.css sur .root.");
        }
        return valeur;
    }

    public static Color couleurOu(Node contexte, String jeton, Color repli) {
        if (contexte == null || contexte.getScene() == null) {
            return repli == null ? REPLI : repli;
        }
        Color valeur = lire(contexte, jeton);
        return valeur == null ? (repli == null ? REPLI : repli) : valeur;
    }

    @SuppressWarnings("unchecked")
    private static Color lire(Node contexte, String jeton) {
        Object lu = contexte.lookup(jeton);
        if (lu instanceof ObservableValue<?> observable) {
            Object valeur = observable.getValue();
            return valeur instanceof Color couleur ? couleur : null;
        }
        return null;
    }
}
