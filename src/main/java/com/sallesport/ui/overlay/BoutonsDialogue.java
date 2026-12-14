package com.sallesport.ui.overlay;

import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.DialogPane;

import com.sallesport.ui.theme.ThemeManager;

public final class BoutonsDialogue {

    private static final String ORDRE_PRINCIPAL_A_DROITE = "L_E+U+FBXI_YNC_O_A_H_R";

    private BoutonsDialogue() {}

    public static void habiller(DialogPane panneau, ButtonType valider) {
        if (panneau == null || valider == null) {
            return;
        }
        Node principal = panneau.lookupButton(valider);
        if (principal == null) {
            return;
        }
        principal.getStyleClass().addAll("btn", "btn--primaire");

        Node annulation = chercherAnnulation(panneau, valider);
        if (annulation != null) {
            annulation.getStyleClass().addAll("btn", "btn--secondaire");
        }

        // Les classes s'appliquent tout de suite ; l'ordre, non : le ButtonBar
        // n'existe qu'a l'affichage. On le corrige alors.
        poserOrdre(panneau);
        panneau.sceneProperty().addListener((obs, avant, apres) -> {
            if (apres != null) {
                poserOrdre(panneau);
            }
        });
    }

    public static void habiller(DialogPane panneau) {
        if (panneau == null) {
            return;
        }
        for (ButtonType type : panneau.getButtonTypes()) {
            if (type.getButtonData() == ButtonBar.ButtonData.OK_DONE) {
                habiller(panneau, type);
                return;
            }
        }
    }

    public static Alert thematiser(Alert alerte, Node source) {
        if (alerte == null) {
            return null;
        }
        if (source != null && source.getScene() != null) {
            alerte.getDialogPane().getStylesheets().addAll(source.getScene().getStylesheets());
            if (alerte.getOwner() == null) {
                alerte.initOwner(source.getScene().getWindow());
            }
        } else {
            alerte.getDialogPane().getStylesheets().addAll(ThemeManager.feuilles());
        }
        habiller(alerte.getDialogPane());
        return alerte;
    }

    private static void poserOrdre(DialogPane panneau) {
        Platform.runLater(() -> {
            Node barre = panneau.lookup(".button-bar");
            if (barre instanceof ButtonBar bb) {
                bb.setButtonOrder(ORDRE_PRINCIPAL_A_DROITE);
            }
        });
    }

    private static Node chercherAnnulation(DialogPane panneau, ButtonType valider) {
        for (ButtonType type : panneau.getButtonTypes()) {
            if (type.equals(valider)) {
                continue;
            }
            ButtonBar.ButtonData donnee = type.getButtonData();
            if (donnee == null || donnee.isCancelButton()
                    || donnee == ButtonBar.ButtonData.NO
                    || donnee == ButtonBar.ButtonData.CANCEL_CLOSE) {
                return panneau.lookupButton(type);
            }
        }
        return null;
    }
}
