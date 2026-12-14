package com.sallesport.ui.form;

import org.kordamp.ikonli.javafx.FontIcon;

import javafx.beans.Observable;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

public class ChampNombre extends HBox implements ControleDeChamp {

    private final TextField saisie = new TextField();
    private int min = 0;
    private int max = 999;
    private int pas = 1;

    public ChampNombre() {
        getStyleClass().addAll("champ-boite", "champ-nombre");

        saisie.getStyleClass().add("champ-saisie");
        HBox.setHgrow(saisie, Priority.ALWAYS);
        saisie.setTextFormatter(new TextFormatter<String>(change ->
                change.getControlNewText().matches("\\d{0,7}") ? change : null));
        saisie.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.UP) {
                incrementer(pas);
                e.consume();
            } else if (e.getCode() == KeyCode.DOWN) {
                incrementer(-pas);
                e.consume();
            }
        });

        Button plus = bouton("fa-chevron-up", "Augmenter", pas);
        Button moins = bouton("fa-chevron-down", "Diminuer", -pas);
        VBox pasBoutons = new VBox(plus, moins);
        pasBoutons.getStyleClass().add("champ__pas");

        getChildren().addAll(saisie, pasBoutons);
        setOnMouseClicked(e -> saisie.requestFocus());
    }

    private Button bouton(String icone, String libelle, int sens) {
        Button b = new Button();
        b.getStyleClass().setAll("champ__action");
        b.setGraphic(new FontIcon(icone));
        b.setAccessibleText(libelle);
        b.setFocusTraversable(false);
        b.setOnAction(e -> {
            incrementer(sens > 0 ? pas : -pas);
            saisie.requestFocus();
        });
        return b;
    }

    public void incrementer(int delta) {
        Integer v = getValeur();
        int base = v == null ? (delta > 0 ? min - delta : min) : v;
        setValeur(Math.max(min, Math.min(max, base + delta)));
        saisie.end();
    }

    public Integer getValeur() {
        String t = saisie.getText();
        return t == null || t.isEmpty() ? null : Integer.valueOf(t);
    }

    public void setValeur(Integer valeur) {
        saisie.setText(valeur == null ? "" : Integer.toString(valeur));
    }

    public int getMin() { return min; }
    public void setMin(int min) { this.min = min; }

    public int getMax() { return max; }
    public void setMax(int max) { this.max = max; }

    public int getPas() { return pas; }
    public void setPas(int pas) { this.pas = Math.max(1, pas); }

    public String getPromptText() { return saisie.getPromptText(); }
    public void setPromptText(String texte) { saisie.setPromptText(texte); }

    @Override
    public Observable valeurObservable() {
        return saisie.textProperty();
    }

    @Override
    public Node cibleFocus() {
        return saisie;
    }
}
