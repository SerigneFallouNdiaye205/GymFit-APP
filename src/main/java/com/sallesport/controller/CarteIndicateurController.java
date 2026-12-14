package com.sallesport.controller;

import org.kordamp.ikonli.javafx.FontIcon;

import com.sallesport.service.DashboardService;
import com.sallesport.ui.data.MiniCourbe;
import com.sallesport.ui.format.Formats;

import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;

import java.util.List;

/**
 * Carte statistique réutilisable du tableau de bord administrateur.
 *
 * <p>Le même FXML est chargé quatre fois afin de partager la présentation des
 * cartes statistiques des autres écrans.</p>
 */
public class CarteIndicateurController {

    private static final double LARGEUR_COURBE = 84;
    private static final double HAUTEUR_COURBE = 30;
    private static final double EPAISSEUR_COURBE = 2.0;

    @FXML
    private FontIcon icone;
    @FXML
    private StackPane iconeFond;
    @FXML
    private Label libelle;
    @FXML
    private Label valeur;
    @FXML
    private Label devise;
    @FXML
    private Label meta;
    @FXML
    private StackPane slotCourbe;

    /** Renseigne les éléments fixes de la carte. */
    public void configurer(String libelleTexte, String iconeLiteral, String ton) {
        if (libelle != null) {
            libelle.setText(libelleTexte);
        }
        if (icone != null) {
            icone.setIconLiteral(iconeLiteral);
            icone.getStyleClass().add("carte-stat__icone--" + ton);
        }
        if (iconeFond != null) {
            iconeFond.getStyleClass().add("carte-stat__icone-fond--" + ton);
        }
    }

    public void afficherValeur(String texte) {
        masquerDevise();
        if (valeur != null) {
            valeur.setText(texte == null ? Formats.VIDE : texte);
        }
    }

    /**
     * Affiche le montant et sa devise sur une seule ligne. L'espace avant
     * « FCFA » est insécable, comme dans le reste de l'application.
     */
    public void afficherRevenus(double montant) {
        if (valeur != null) {
            valeur.setText(Formats.nombre(Math.round(montant))
                    + Formats.ESPACE_INSECABLE);
        }
        if (devise != null) {
            devise.setText(Formats.DEVISE);
            devise.setVisible(true);
            devise.setManaged(true);
        }
    }

    public void afficherMeta(String texte) {
        if (meta != null) {
            meta.setText(texte == null ? Formats.VIDE : texte);
        }
    }

    public void afficherVariation(DashboardService.Variation variation) {
        if (variation == null) {
            afficherMeta(Formats.VIDE);
            return;
        }
        afficherMeta(variation.texte());
    }

    public void poserMiniCourbe(double... valeurs) {
        if (slotCourbe == null) {
            return;
        }
        slotCourbe.getChildren().clear();
        if (valeurs == null || valeurs.length < 2) {
            return;
        }
        slotCourbe.getChildren().add(MiniCourbe.avecTrait(
                LARGEUR_COURBE, HAUTEUR_COURBE, EPAISSEUR_COURBE, valeurs));
    }

    public void poserMiniCourbe(List<? extends Number> valeurs) {
        if (valeurs == null) {
            poserMiniCourbe();
            return;
        }
        double[] tableau = new double[valeurs.size()];
        for (int i = 0; i < tableau.length; i++) {
            Number n = valeurs.get(i);
            tableau[i] = n == null ? 0 : n.doubleValue();
        }
        poserMiniCourbe(tableau);
    }

    private void masquerDevise() {
        if (devise != null) {
            devise.setVisible(false);
            devise.setManaged(false);
        }
    }
}
