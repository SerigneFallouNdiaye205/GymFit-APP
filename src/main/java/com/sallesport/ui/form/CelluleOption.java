package com.sallesport.ui.form;

import java.util.function.Function;
import java.util.function.Predicate;

import org.kordamp.ikonli.javafx.FontIcon;

import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

public class CelluleOption<T> extends ListCell<T> {

    private final Function<T, String> titre;
    private final Function<T, String> description;
    private final Predicate<T> estChoisi;
    private final Label labelTitre = new Label();
    private final Label labelDescription = new Label();
    private final FontIcon coche = new FontIcon("fa-check");
    private final HBox contenu;

    public CelluleOption(Function<T, String> titre, Function<T, String> description) {
        this(titre, description, null);
    }

    public CelluleOption(Function<T, String> titre, Function<T, String> description, Predicate<T> estChoisi) {
        this.titre = titre;
        this.description = description;
        this.estChoisi = estChoisi;
        labelTitre.getStyleClass().add("option__titre");
        labelDescription.getStyleClass().add("option__description");
        coche.getStyleClass().add("option__coche");
        VBox textes = new VBox(2, labelTitre, labelDescription);
        textes.setMinWidth(0);
        HBox.setHgrow(textes, Priority.ALWAYS);
        contenu = new HBox(12, textes, coche);
        contenu.setAlignment(Pos.CENTER_LEFT);
        setText(null);
    }

    @Override
    protected void updateItem(T item, boolean vide) {
        super.updateItem(item, vide);
        getStyleClass().remove("option--choisie");
        if (vide || item == null) {
            setGraphic(null);
            return;
        }
        if (estChoisi != null && estChoisi.test(item)) {
            getStyleClass().add("option--choisie");
        }
        labelTitre.setText(titre.apply(item));
        String d = description == null ? null : description.apply(item);
        labelDescription.setText(d);
        labelDescription.setVisible(d != null && !d.isBlank());
        labelDescription.setManaged(labelDescription.isVisible());
        coche.setVisible(estChoisi != null ? estChoisi.test(item) : isSelected());
        setGraphic(contenu);
    }

    @Override
    public void updateSelected(boolean choisi) {
        super.updateSelected(choisi);
        if (estChoisi == null) {
            coche.setVisible(choisi && !isEmpty());
        }
    }
}
