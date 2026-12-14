package com.sallesport.ui.form;

import java.util.List;
import java.util.function.Function;

import javafx.beans.Observable;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.RadioButton;
import javafx.scene.control.Toggle;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;

public class ChoixUnique<T> extends HBox implements ControleDeChamp {

    private final ToggleGroup groupe = new ToggleGroup();
    private final ObjectProperty<T> valeur = new SimpleObjectProperty<>(this, "valeur");
    private boolean synchro;

    public ChoixUnique() {
        getStyleClass().addAll("groupe-choix", "groupe-choix--ligne");
        setAlignment(Pos.CENTER_LEFT);
        // Meme hauteur qu'une boite de saisie : la ligne de formulaire reste alignee.
        setMinHeight(44);

        groupe.selectedToggleProperty().addListener((o, a, choisi) -> {
            if (synchro) {
                return;
            }
            synchro = true;
            @SuppressWarnings("unchecked")
            T v = choisi == null ? null : (T) choisi.getUserData();
            valeur.set(v);
            synchro = false;
        });
        valeur.addListener((o, a, v) -> {
            if (synchro) {
                return;
            }
            synchro = true;
            groupe.selectToggle(groupe.getToggles().stream()
                    .filter(t -> java.util.Objects.equals(t.getUserData(), v))
                    .findFirst().orElse(null));
            synchro = false;
        });
    }

    public void setOptions(List<T> options, Function<T, String> libelle) {
        getChildren().clear();
        groupe.getToggles().clear();
        for (T option : options) {
            RadioButton radio = new RadioButton(libelle.apply(option));
            radio.setUserData(option);
            radio.setToggleGroup(groupe);
            getChildren().add(radio);
        }
        T courant = valeur.get();
        valeur.set(null);
        valeur.set(courant);
    }

    public ObjectProperty<T> valeurProperty() { return valeur; }
    public T getValeur() { return valeur.get(); }
    public void setValeur(T v) { valeur.set(v); }

    @Override
    public Observable valeurObservable() {
        return valeur;
    }

    @Override
    public Node cibleFocus() {
        Toggle choisi = groupe.getSelectedToggle();
        if (choisi instanceof Node n) {
            return n;
        }
        return getChildren().isEmpty() ? this : getChildren().get(0);
    }
}
