package com.sallesport.ui.data;

import java.util.List;

import org.kordamp.ikonli.javafx.FontIcon;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

public final class PanneauSportif extends StackPane {

    private static final double RAYON = 12;
    private static final double HAUTEUR = 220;

    private static final PhotoFond.ZoneInteret CADRE =
            PhotoFond.ZoneInteret.de(0, 0.25, 0.5, 0.25);

    private PanneauSportif() {
        getStyleClass().add("panneau-sportif");
    }

    public static PanneauSportif creer(String titre, String sous, List<Raccourci> raccourcis) {
        PanneauSportif panneau = new PanneauSportif();
        panneau.setPrefHeight(HAUTEUR);

        // 1. La photo, recadree, avec son voile degrade.
        PhotoFond photo = PhotoFond.creer(
                PhotoFond.photoSalle(), PhotoFond.voileDegrade(), RAYON, CADRE);
        panneau.getChildren().add(photo);

        // 2. Le contenu, a droite.
        panneau.getChildren().add(construireContenu(titre, sous, raccourcis));
        return panneau;
    }

    private static VBox construireContenu(String titre, String sous, List<Raccourci> raccourcis) {
        VBox contenu = new VBox(12);
        contenu.getStyleClass().add("panneau-sportif__contenu");
        contenu.setAlignment(Pos.CENTER_LEFT);
        contenu.setMaxWidth(520);
        // Hauteur libre : le contenu garde sa hauteur naturelle et le
        // panneau le centre verticalement, au lieu de l'etirer sur 220 px.
        contenu.setMaxHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
        contenu.setPadding(new Insets(20, 24, 20, 24));

        Label titreLabel = new Label(titre);
        titreLabel.getStyleClass().add("panneau-sportif__titre");
        titreLabel.setWrapText(true);

        Label sousLabel = new Label(sous);
        sousLabel.getStyleClass().add("panneau-sportif__sous");
        sousLabel.setWrapText(true);

        contenu.getChildren().addAll(titreLabel, sousLabel);

        // Les raccourcis : des boutons discrets, l'action principale en or.
        HBox barre = new HBox(8);
        barre.getStyleClass().add("panneau-sportif__raccourcis");
        for (Raccourci raccourci : raccourcis) {
            barre.getChildren().add(bouton(raccourci));
        }
        contenu.getChildren().add(barre);
        return contenu;
    }

    private static Button bouton(Raccourci raccourci) {
        Button bouton = new Button(raccourci.libelle());
        bouton.getStyleClass().addAll("btn", "btn--raccourci");
        if (raccourci.principal()) {
            bouton.getStyleClass().add("btn--primaire");
        } else {
            bouton.getStyleClass().add("btn--secondaire");
        }
        if (raccourci.icone() != null && !raccourci.icone().isBlank()) {
            FontIcon glyph = new FontIcon(raccourci.icone());
            glyph.getStyleClass().add("btn__icone");
            bouton.setGraphic(glyph);
            bouton.getStyleClass().add("btn--icone-avant");
        }
        if (raccourci.explication() != null && !raccourci.explication().isBlank()) {
            bouton.setTooltip(new Tooltip(raccourci.explication()));
        }
        bouton.setOnAction(e -> raccourci.action().run());
        return bouton;
    }

    public record Raccourci(String libelle, String icone, boolean principal,
                            String explication, Runnable action) {

        public static Raccourci de(String libelle, String icone, Runnable action) {
            return new Raccourci(libelle, icone, false, null, action);
        }

        public static Raccourci principal(String libelle, String icone,
                                          String explication, Runnable action) {
            return new Raccourci(libelle, icone, true, explication, action);
        }
    }
}
