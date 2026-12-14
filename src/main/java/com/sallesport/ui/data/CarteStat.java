package com.sallesport.ui.data;

import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import org.kordamp.ikonli.javafx.FontIcon;

public class CarteStat extends HBox {

    public enum Ton {
        PRIMAIRE(""),
        SUCCES("succes"),
        ALERTE("alerte"),
        ERREUR("erreur"),
        INFO("info");

        private final String suffixe;

        Ton(String suffixe) {
            this.suffixe = suffixe;
        }
    }

    private final Label meta;

    public CarteStat(String libelle, String valeur, String texteMeta, String icone,
                     Ton ton, double... tendance) {
        super(12);
        setAlignment(Pos.CENTER_LEFT);
        getStyleClass().add("carte-stat");

        StackPane fondIcone = new StackPane();
        fondIcone.getStyleClass().add("carte-stat__icone-fond");
        FontIcon glyphe = new FontIcon(icone);
        glyphe.getStyleClass().add("carte-stat__icone");
        if (ton != null && !ton.suffixe.isEmpty()) {
            fondIcone.getStyleClass().add("carte-stat__icone-fond--" + ton.suffixe);
            glyphe.getStyleClass().add("carte-stat__icone--" + ton.suffixe);
        }
        fondIcone.getChildren().add(glyphe);

        Label titre = new Label(libelle);
        titre.setWrapText(true);
        titre.getStyleClass().add("carte-stat__label");

        Label chiffre = new Label(valeur);
        chiffre.getStyleClass().add("carte-stat__valeur");

        meta = new Label(texteMeta);
        meta.setWrapText(true);
        meta.getStyleClass().add("carte-stat__meta");

        VBox textes = new VBox(2, titre, chiffre, meta);
        textes.setMinWidth(0);
        HBox.setHgrow(textes, Priority.ALWAYS);

        getChildren().addAll(fondIcone, textes);

        if (tendance != null && tendance.length >= 2) {
            StackPane emplacement = new StackPane(new MiniCourbe(64, 40, tendance));
            emplacement.setAlignment(Pos.CENTER_RIGHT);
            emplacement.setMinSize(64, 40);
            emplacement.setMaxSize(64, 40);
            getChildren().add(emplacement);
        }

        setAccessibleText(libelle + " : " + valeur + ". " + texteMeta);
    }

    public CarteStat tonMeta(Ton ton) {
        if (ton == Ton.SUCCES) {
            meta.getStyleClass().add("carte-stat__meta--succes");
        } else if (ton == Ton.ERREUR) {
            meta.getStyleClass().add("carte-stat__meta--erreur");
        }
        return this;
    }

    public CarteStat largeur(double largeur) {
        setPrefWidth(largeur);
        setMaxWidth(Region.USE_PREF_SIZE);
        return this;
    }
}
