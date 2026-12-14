package com.sallesport.ui.data;

import org.kordamp.ikonli.javafx.FontIcon;

import com.sallesport.shell.ShellController;

import javafx.scene.control.Button;
import javafx.scene.control.Tooltip;

public final class BoutonRetour extends Button {

    public BoutonRetour() {
        getStyleClass().add("btn-retour");
        setGraphic(new FontIcon("fa-arrow-left"));
        setAccessibleText("Retour à l'écran précédent");
        setTooltip(new Tooltip("Retour"));
    }

    public void setShell(ShellController shell) {
        setOnAction(e -> {
            if (shell != null) {
                shell.retour();
            }
        });
    }
}
