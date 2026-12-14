package com.sallesport.ui.data;

import java.util.ArrayList;
import java.util.List;

import org.kordamp.ikonli.javafx.FontIcon;

import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

public final class EtatVide {

    public enum Ton { NEUTRE, ERREUR, INFO }

    private EtatVide() {
    }

    public static VBox creer(Ton ton, String icone, String titre, String texte, Button action) {
        FontIcon glyphe = new FontIcon(icone);
        glyphe.getStyleClass().add("etat__icone");
        StackPane pave = new StackPane(glyphe);
        pave.getStyleClass().add("etat__pave");
        if (ton == Ton.ERREUR) {
            pave.getStyleClass().add("etat__pave--erreur");
        } else if (ton == Ton.INFO) {
            pave.getStyleClass().add("etat__pave--info");
        }

        Label labelTitre = new Label(titre);
        labelTitre.getStyleClass().add("etat__titre");
        Label labelTexte = new Label(texte);
        labelTexte.getStyleClass().add("etat__texte");
        labelTexte.setWrapText(true);

        VBox contenu = new VBox(pave, labelTitre, labelTexte);
        contenu.getStyleClass().add("etat__contenu");
        contenu.setAlignment(Pos.CENTER);
        if (action != null) {
            VBox enveloppe = new VBox(action);
            enveloppe.setAlignment(Pos.CENTER);
            enveloppe.getStyleClass().add("etat__action");
            contenu.getChildren().add(enveloppe);
        }
        VBox etat = new VBox(contenu);
        etat.getStyleClass().add("etat");
        etat.setAlignment(Pos.CENTER);
        return etat;
    }

    public static Button action(String libelle, Runnable quoi) {
        Button b = new Button(libelle);
        b.getStyleClass().addAll("btn", "btn--secondaire");
        b.setOnAction(e -> quoi.run());
        return b;
    }

    public static VBox squeletteTableau(int lignes, double... colonnes) {
        VBox tableau = new VBox();
        tableau.getStyleClass().add("squelette-tableau");
        HBox entete = new HBox(24);
        entete.getStyleClass().add("squelette-entete");
        for (double c : colonnes) {
            entete.getChildren().add(barre("squelette--ligne-courte", c));
        }
        tableau.getChildren().add(entete);
        for (int i = 0; i < lignes; i++) {
            HBox ligne = new HBox(24);
            ligne.getStyleClass().add("squelette-ligne");
            ligne.setAlignment(Pos.CENTER_LEFT);
            List<Node> cellules = new ArrayList<>();
            for (int c = 0; c < colonnes.length; c++) {
                if (c == 0) {
                    Region avatar = new Region();
                    avatar.getStyleClass().addAll("squelette", "squelette--avatar");
                    VBox textes = new VBox(6, barre("squelette--texte", 1), barre("squelette--ligne-courte", 1));
                    HBox.setHgrow(textes, Priority.ALWAYS);
                    HBox identite = new HBox(12, avatar, textes);
                    identite.setAlignment(Pos.CENTER_LEFT);
                    dimensionner(identite, colonnes[c]);
                    cellules.add(identite);
                } else {
                    cellules.add(barre("squelette--texte", colonnes[c]));
                }
            }
            ligne.getChildren().addAll(cellules);
            tableau.getChildren().add(ligne);
        }
        return tableau;
    }

    private static Region barre(String classe, double poids) {
        Region r = new Region();
        r.getStyleClass().addAll("squelette", classe);
        dimensionner(r, poids);
        return r;
    }

    private static void dimensionner(Region r, double poids) {
        r.setPrefWidth(poids * 100);
        r.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(r, Priority.ALWAYS);
    }
}
