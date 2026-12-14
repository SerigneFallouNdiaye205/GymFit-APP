package com.sallesport.ui.data;

import org.kordamp.ikonli.javafx.FontIcon;

import javafx.geometry.Side;
import javafx.scene.control.Button;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.Tooltip;

public final class ActionsLigne {

    private ActionsLigne() {
    }

    public static MenuItem element(String libelle, String icone, Runnable action) {
        MenuItem item = new MenuItem(libelle);
        FontIcon i = new FontIcon(icone);
        i.getStyleClass().add("menu-contexte__icone");
        item.setGraphic(i);
        item.setOnAction(e -> action.run());
        return item;
    }

    public static MenuItem danger(String libelle, String icone, Runnable action) {
        MenuItem item = element(libelle, icone, action);
        item.getStyleClass().add("menu-item--danger");
        return item;
    }

    public static SeparatorMenuItem separateur() {
        return new SeparatorMenuItem();
    }

    public static Button bouton(String libelleAccessible, MenuItem... elements) {
        Button bouton = new Button();
        bouton.getStyleClass().addAll("bouton-icone", "bouton-icone--ligne");
        FontIcon points = new FontIcon("fa-ellipsis-h");
        points.getStyleClass().add("bouton-icone__icone");
        bouton.setGraphic(points);
        bouton.setAccessibleText(libelleAccessible);
        bouton.setTooltip(new Tooltip("Actions"));

        ContextMenu menu = new ContextMenu(elements);
        menu.getStyleClass().add("menu-contexte");
        bouton.setOnAction(e -> {
            if (menu.isShowing()) {
                menu.hide();
            } else {
                menu.show(bouton, Side.BOTTOM, -120, 4);
            }
        });
        bouton.setOnMouseClicked(e -> e.consume());
        return bouton;
    }
}
