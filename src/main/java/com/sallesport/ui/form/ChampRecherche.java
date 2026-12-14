package com.sallesport.ui.form;

import java.util.Objects;
import java.util.function.Consumer;

import org.kordamp.ikonli.javafx.FontIcon;

import javafx.animation.PauseTransition;
import javafx.beans.Observable;
import javafx.beans.property.StringProperty;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.util.Duration;

public class ChampRecherche extends HBox implements ControleDeChamp {

    private final TextField saisie = new TextField();
    private final Button effacer = new Button();
    private final PauseTransition pause = new PauseTransition(Duration.millis(250));

    private Consumer<String> onRecherche = t -> { };
    private int longueurMin = 2;
    private String dernierEnvoi = "";

    public ChampRecherche() {
        getStyleClass().addAll("champ-boite", "champ-recherche");

        FontIcon loupe = new FontIcon("fa-search");
        loupe.getStyleClass().add("champ__icone");
        loupe.setMouseTransparent(true);

        saisie.getStyleClass().add("champ-saisie");
        saisie.setPromptText("Rechercher…");
        saisie.setAccessibleText("Rechercher");
        HBox.setHgrow(saisie, Priority.ALWAYS);

        FontIcon croix = new FontIcon("fa-times");
        effacer.setGraphic(croix);
        effacer.getStyleClass().setAll("champ__action");
        effacer.setAccessibleText("Effacer la recherche");
        effacer.setTooltip(new Tooltip("Effacer la recherche (Échap)"));
        effacer.visibleProperty().bind(saisie.textProperty().isNotEmpty());
        effacer.managedProperty().bind(effacer.visibleProperty());
        effacer.setOnAction(e -> {
            saisie.clear();
            saisie.requestFocus();
        });

        getChildren().addAll(loupe, saisie, effacer);

        saisie.textProperty().addListener((o, a, n) -> pause.playFromStart());
        pause.setOnFinished(e -> declencher(false));
        saisie.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ESCAPE && !saisie.getText().isEmpty()) {
                saisie.clear();
                e.consume();
            } else if (e.getCode() == KeyCode.ENTER) {
                pause.stop();
                declencher(true);
                e.consume();
            }
        });
        // Un clic dans la boite (hors bouton) place le curseur dans la saisie.
        setOnMouseClicked(e -> saisie.requestFocus());
    }

    private void declencher(boolean force) {
        String terme = saisie.getText() == null ? "" : saisie.getText().trim();
        boolean assezLong = terme.isEmpty() || terme.length() >= longueurMin;
        if (!assezLong || (!force && Objects.equals(terme, dernierEnvoi))) {
            return;
        }
        dernierEnvoi = terme;
        onRecherche.accept(terme);
    }

    public void setOnRecherche(Consumer<String> action) {
        this.onRecherche = action == null ? t -> { } : action;
    }

    public void setLongueurMin(int longueurMin) {
        this.longueurMin = Math.max(0, longueurMin);
    }

    public void setDelai(Duration delai) {
        pause.setDuration(delai);
    }

    public TextField getSaisie() {
        return saisie;
    }

    public StringProperty texteProperty() {
        return saisie.textProperty();
    }

    public String getTexte() {
        return saisie.getText();
    }

    public void setTexte(String texte) {
        saisie.setText(texte);
    }

    public StringProperty promptTextProperty() {
        return saisie.promptTextProperty();
    }

    public String getPromptText() {
        return saisie.getPromptText();
    }

    public void setPromptText(String texte) {
        saisie.setPromptText(texte);
        saisie.setAccessibleText(texte);
    }

    public void effacer() {
        pause.stop();
        saisie.clear();
        dernierEnvoi = "";
    }

    @Override
    public Observable valeurObservable() {
        return saisie.textProperty();
    }

    @Override
    public Node cibleFocus() {
        return saisie;
    }
}
