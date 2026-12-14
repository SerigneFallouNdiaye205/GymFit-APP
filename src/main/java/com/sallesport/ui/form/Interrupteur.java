package com.sallesport.ui.form;

import javafx.animation.Interpolator;
import javafx.animation.TranslateTransition;
import javafx.geometry.Pos;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.util.Duration;


public class Interrupteur extends ToggleButton {

    private static final Duration DUREE = Duration.millis(120);

    private static final double COURSE = 16;

    private final Region pouce = new Region();
    private final TranslateTransition glissement = new TranslateTransition(DUREE, pouce);

    public Interrupteur() {
        this("");
    }

    public Interrupteur(String texte) {
        super(texte);
        getStyleClass().setAll("interrupteur");

        pouce.getStyleClass().add("interrupteur__pouce");
        StackPane piste = new StackPane(pouce);
        piste.getStyleClass().add("interrupteur__piste");
        piste.setAlignment(Pos.CENTER_LEFT);
        setGraphic(piste);

        glissement.setInterpolator(Interpolator.EASE_BOTH);
        selectedProperty().addListener((o, a, actif) -> {
            glissement.stop();
            glissement.setToX(actif ? COURSE : 0);
            glissement.playFromStart();
        });
    }

    public void setSelectedSansAnimation(boolean actif) {
        setSelected(actif);
        glissement.stop();
        pouce.setTranslateX(actif ? COURSE : 0);
    }
}
