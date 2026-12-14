package com.sallesport.ui.facture;

import com.sallesport.model.FactureDetail;

import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.layout.StackPane;

import java.io.IOException;

/**
 * Composant réutilisable « aperçu de facture ».
 * Charge facture-view.fxml + facture.css et expose une API simple.
 */
public final class FactureView extends StackPane {

    private final FactureViewController controleur;

    public FactureView() {
        FXMLLoader loader = new FXMLLoader(FactureView.class.getResource("/fxml/facture-view.fxml"));
        try {
            Parent vue = loader.load();
            this.controleur = loader.getController();
            getChildren().add(vue);
        } catch (IOException e) {
            throw new IllegalStateException("Impossible de charger l'aperçu de facture.", e);
        }
        var feuille = FactureView.class.getResource("/css/facture.css");
        if (feuille != null) {
            getStylesheets().add(feuille.toExternalForm());
        }
    }

    public void afficher(FactureDetail detail) {
        controleur.afficher(detail);
    }

    /** Carte blanche 760 px, à imprimer sur une page A4. */
    public Node getCarteFacture() {
        return controleur.getCarteFacture();
    }
}
