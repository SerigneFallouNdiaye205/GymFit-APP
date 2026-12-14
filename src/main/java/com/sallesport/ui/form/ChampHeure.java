package com.sallesport.ui.form;

import java.time.LocalTime;

import com.sallesport.ui.format.Formats;

import javafx.scene.control.ComboBox;
import javafx.util.StringConverter;

public class ChampHeure extends ComboBox<LocalTime> {

    public ChampHeure() {
        this(LocalTime.of(6, 0), LocalTime.of(22, 0), 15);
    }

    public ChampHeure(LocalTime debut, LocalTime fin, int pasMinutes) {
        getItems().setAll(SaisieHeure.creneaux(debut, fin, pasMinutes));
        setEditable(true);
        setPromptText("hh:mm");
        Selects.configurer(this, Formats.HEURE::format);
        setConverter(new StringConverter<>() {
            @Override
            public String toString(LocalTime heure) {
                return heure == null ? "" : Formats.HEURE.format(heure);
            }

            @Override
            public LocalTime fromString(String texte) {
                LocalTime lue = SaisieHeure.lire(texte);
                return lue == null ? getValue() : lue;
            }
        });
    }

    public LocalTime lireValeurSaisie() {
        String texte = getEditor().getText();
        return texte == null || texte.isBlank() ? getValue() : SaisieHeure.lire(texte);
    }
}
