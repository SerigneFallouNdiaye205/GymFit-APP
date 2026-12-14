package com.sallesport.ui.form;

import javafx.collections.ListChangeListener;
import javafx.scene.Node;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;


public class LigneFormulaire extends HBox {

    public LigneFormulaire() {
        getStyleClass().add("formulaire-ligne");
        getChildren().addListener((ListChangeListener<Node>) c -> {
            while (c.next()) {
                for (Node n : c.getAddedSubList()) {
                    HBox.setHgrow(n, Priority.ALWAYS);
                    if (n instanceof Region r) {
                        // Largeur preferee nulle + croissance egale = colonnes egales,
                        // quel que soit le contenu de chaque champ.
                        r.setPrefWidth(0);
                        r.setMinWidth(0);
                        r.setMaxWidth(Double.MAX_VALUE);
                    }
                }
            }
        });
    }
}
