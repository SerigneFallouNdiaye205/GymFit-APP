package com.sallesport.ui.form;

import com.sallesport.ui.format.Formats;

import javafx.beans.Observable;
import javafx.beans.property.StringProperty;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;

public class ChampMontant extends HBox implements ControleDeChamp {

    private final TextField saisie = new TextField();
    private final Label devise = new Label(Formats.DEVISE);

    public ChampMontant() {
        getStyleClass().addAll("champ-boite", "champ-montant");
        setAlignment(Pos.CENTER_LEFT);

        saisie.getStyleClass().add("champ-saisie");
        saisie.setPromptText("0");
        HBox.setHgrow(saisie, Priority.ALWAYS);
        saisie.setTextFormatter(new TextFormatter<String>(change -> {
            if (!change.isContentChange()) {
                return change;
            }
            SaisieMontant.Resultat r = SaisieMontant.reformater(
                    change.getControlNewText(), change.getCaretPosition());
            if (r == null) {
                return null;
            }
            change.setRange(0, change.getControlText().length());
            change.setText(r.texte());
            change.setCaretPosition(r.curseur());
            change.setAnchor(r.curseur());
            return change;
        }));

        devise.getStyleClass().add("champ__suffixe");
        devise.setMinWidth(Label.USE_PREF_SIZE);

        getChildren().addAll(saisie, devise);
        setOnMouseClicked(e -> saisie.requestFocus());
    }


    public Long getMontant() {
        return SaisieMontant.valeur(saisie.getText());
    }

    public void setMontant(Long montant) {
        saisie.setText(montant == null ? "" : Long.toString(montant));
    }

    public String getDevise() {
        return devise.getText();
    }

    public void setDevise(String code) {
        devise.setText(code);
    }

    public StringProperty texteProperty() {
        return saisie.textProperty();
    }

    public TextField getSaisie() {
        return saisie;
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
