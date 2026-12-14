package com.sallesport.ui.form;

import java.time.LocalDate;
import java.time.chrono.IsoChronology;
import java.time.format.DateTimeParseException;
import java.util.function.Function;

import com.sallesport.ui.format.Formats;

import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.ListCell;
import javafx.util.StringConverter;

public final class Selects {

    private Selects() {
    }

    public static <T> void configurer(ComboBox<T> liste, Function<T, String> libelle) {
        configurer(liste, libelle, null);
    }

    public static <T> void configurer(ComboBox<T> liste, Function<T, String> libelle,
                                      Function<T, String> description) {
        liste.setConverter(new StringConverter<>() {
            @Override
            public String toString(T objet) {
                return objet == null ? "" : libelle.apply(objet);
            }

            @Override
            public T fromString(String texte) {
                return liste.getItems().stream()
                        .filter(o -> libelle.apply(o).equalsIgnoreCase(texte == null ? "" : texte.trim()))
                        .findFirst().orElse(null);
            }
        });
        liste.setCellFactory(v -> new CelluleOption<>(libelle, description));
        liste.setButtonCell(new ListCell<>() {
            @Override
            protected void updateItem(T item, boolean vide) {
                super.updateItem(item, vide);
                boolean invite = vide || item == null;
                setText(invite ? liste.getPromptText() : libelle.apply(item));
                if (invite) {
                    if (!getStyleClass().contains("champ__invite")) {
                        getStyleClass().add("champ__invite");
                    }
                } else {
                    getStyleClass().remove("champ__invite");
                }
            }
        });
        // Plafond de hauteur : la liste se reduit d'elle-meme s'il y a moins d'options.
        liste.setVisibleRowCount(8);
    }

    public static void configurer(DatePicker calendrier) {
        calendrier.setChronology(IsoChronology.INSTANCE);
        calendrier.setConverter(new StringConverter<>() {
            @Override
            public String toString(LocalDate date) {
                return date == null ? "" : Formats.DATE_COURTE.format(date);
            }

            @Override
            public LocalDate fromString(String texte) {
                if (texte == null || texte.isBlank()) {
                    return null;
                }
                try {
                    return LocalDate.parse(texte.trim().replace('-', '/').replace('.', '/'), Formats.DATE_COURTE);
                } catch (DateTimeParseException e) {
                    // Saisie illisible : on garde la valeur precedente plutot que
                    // de lever une exception que l'utilisateur verrait en console.
                    return calendrier.getValue();
                }
            }
        });
        if (calendrier.getPromptText() == null || calendrier.getPromptText().isBlank()) {
            calendrier.setPromptText("jj/mm/aaaa");
        }
        calendrier.setShowWeekNumbers(false);
    }
}
