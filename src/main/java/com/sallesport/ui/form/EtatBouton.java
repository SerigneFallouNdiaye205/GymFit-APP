package com.sallesport.ui.form;

import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.ProgressIndicator;


public final class EtatBouton {

    private EtatBouton() {}

    public static Runnable enCours(Button bouton, String libelle) {
        String texte = bouton.getText();
        var graphique = bouton.getGraphic();
        ContentDisplay affichage = bouton.getContentDisplay();
        boolean desactive = bouton.isDisable();
        double largeurMin = bouton.getMinWidth();

        ProgressIndicator roue = new ProgressIndicator();
        roue.getStyleClass().add("btn__chargement");
        roue.setPrefSize(14, 14);
        roue.setMaxSize(14, 14);

        bouton.setMinWidth(bouton.getWidth());
        bouton.setGraphic(roue);
        bouton.setContentDisplay(ContentDisplay.LEFT);
        bouton.setText(libelle);
        bouton.getStyleClass().add("btn--en-cours");
        bouton.setDisable(true);

        return () -> {
            bouton.getStyleClass().remove("btn--en-cours");
            bouton.setText(texte);
            bouton.setGraphic(graphique);
            bouton.setContentDisplay(affichage);
            bouton.setDisable(desactive);
            bouton.setMinWidth(largeurMin);
        };
    }
}
