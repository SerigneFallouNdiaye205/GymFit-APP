package com.sallesport.ui.form;

import javafx.beans.value.ObservableBooleanValue;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;

public class BarreActions extends HBox {

    private final Label statut = new Label("* Champs obligatoires");

    public BarreActions() {
        getStyleClass().add("barre-actions");
        setAlignment(Pos.CENTER_RIGHT);
        statut.getStyleClass().add("barre-actions__statut");
        Region pousse = new Region();
        HBox.setHgrow(pousse, Priority.ALWAYS);
        getChildren().addAll(statut, pousse);
    }

    public void suivre(ObservableBooleanValue modifie) {
        modifie.addListener((o, a, oui) -> majStatut(oui));
        majStatut(modifie.get());
    }

    private void majStatut(boolean modifie) {
        statut.setText(modifie ? "Modifications non enregistrées · * Champs obligatoires"
                : "* Champs obligatoires");
        statut.getStyleClass().remove("barre-actions__statut--modifie");
        if (modifie) {
            statut.getStyleClass().add("barre-actions__statut--modifie");
        }
    }

    public String getLegende() {
        return statut.getText();
    }

    public void setLegende(String texte) {
        statut.setText(texte);
    }
}
