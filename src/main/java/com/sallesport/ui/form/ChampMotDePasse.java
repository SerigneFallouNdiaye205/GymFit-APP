package com.sallesport.ui.form;

import org.kordamp.ikonli.javafx.FontIcon;

import javafx.beans.Observable;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputControl;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;

public class ChampMotDePasse extends HBox implements ControleDeChamp {

    private final PasswordField masque = new PasswordField();
    private final TextField clair = new TextField();
    private final Button oeil = new Button();
    private final FontIcon iconeOeil = new FontIcon("fa-eye");
    private final FontIcon iconeGauche = new FontIcon();
    private final Tooltip infobulle = new Tooltip();
    private final BooleanProperty revele = new SimpleBooleanProperty(this, "revele", false);
    private final StringProperty icone = new SimpleStringProperty(this, "icone", "");

    public ChampMotDePasse() {
        getStyleClass().addAll("champ-boite", "champ-mot-de-passe");

        for (TextInputControl saisie : new TextInputControl[] {masque, clair}) {
            saisie.getStyleClass().add("champ-saisie");
            HBox.setHgrow(saisie, Priority.ALWAYS);
        }
        clair.textProperty().bindBidirectional(masque.textProperty());
        clair.promptTextProperty().bind(masque.promptTextProperty());
        clair.setVisible(false);
        clair.setManaged(false);

        oeil.getStyleClass().setAll("champ__action");
        oeil.setGraphic(iconeOeil);
        oeil.setTooltip(infobulle);
        oeil.setOnAction(e -> setRevele(!isRevele()));

        revele.addListener((o, a, visible) -> basculer(visible));
        majLibelles();

        getChildren().addAll(masque, clair, oeil);
        setOnMouseClicked(e -> saisieVisible().requestFocus());
    }

    public void setIcone(String literal) {
        icone.set(literal);
        if (literal == null || literal.isBlank()) {
            getChildren().remove(iconeGauche);
            return;
        }
        iconeGauche.setIconLiteral(literal);
        iconeGauche.getStyleClass().setAll("champ__icone");
        iconeGauche.setMouseTransparent(true);
        if (!getChildren().contains(iconeGauche)) {
            getChildren().add(0, iconeGauche);
        }
    }

    public StringProperty iconeProperty() { return icone; }
    public String getIcone() { return icone.get(); }

    private void basculer(boolean visible) {
        TextInputControl depuis = visible ? masque : clair;
        TextInputControl vers = visible ? clair : masque;
        boolean avaitFocus = depuis.isFocused() || oeil.isFocused();
        int curseur = depuis.getCaretPosition();

        vers.setVisible(true);
        vers.setManaged(true);
        depuis.setVisible(false);
        depuis.setManaged(false);
        if (avaitFocus && !oeil.isFocused()) {
            vers.requestFocus();
            vers.positionCaret(curseur);
        }
        majLibelles();
    }

    private void majLibelles() {
        boolean visible = isRevele();
        iconeOeil.setIconLiteral(visible ? "fa-eye-slash" : "fa-eye");
        String libelle = visible ? "Masquer le mot de passe" : "Afficher le mot de passe";
        oeil.setAccessibleText(libelle);
        infobulle.setText(libelle);
    }

    private TextInputControl saisieVisible() {
        return isRevele() ? clair : masque;
    }

    public String getTexte() {
        return masque.getText();
    }

    public void setTexte(String texte) {
        masque.setText(texte);
    }

    public void effacer() {
        masque.clear();
        setRevele(false);
    }

    public StringProperty texteProperty() {
        return masque.textProperty();
    }

    public StringProperty promptTextProperty() {
        return masque.promptTextProperty();
    }

    public String getPromptText() {
        return masque.getPromptText();
    }

    public void setPromptText(String texte) {
        masque.setPromptText(texte);
    }

    public BooleanProperty reveleProperty() {
        return revele;
    }

    public boolean isRevele() {
        return revele.get();
    }

    public void setRevele(boolean valeur) {
        revele.set(valeur);
    }

    @Override
    public Observable valeurObservable() {
        return masque.textProperty();
    }

    @Override
    public Node cibleFocus() {
        return saisieVisible();
    }
}
