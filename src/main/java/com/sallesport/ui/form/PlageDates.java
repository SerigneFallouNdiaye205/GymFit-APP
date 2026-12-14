package com.sallesport.ui.form;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.function.Supplier;

import org.kordamp.ikonli.javafx.FontIcon;

import com.sallesport.ui.format.Formats;
import com.sallesport.ui.overlay.Flottant;

import javafx.beans.Observable;
import javafx.beans.binding.Bindings;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.DateCell;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.skin.DatePickerSkin;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Popup;

public class PlageDates extends HBox implements ControleDeChamp {

    private final ObjectProperty<LocalDate> debut = new SimpleObjectProperty<>(this, "debut");
    private final ObjectProperty<LocalDate> fin = new SimpleObjectProperty<>(this, "fin");
    private final Label affichage = new Label();
    private final ObjectProperty<String> signature = new SimpleObjectProperty<>(this, "signature");

    private Popup popup;
    private DatePicker calendrierDebut;
    private DatePicker calendrierFin;
    private Label resume;
    private Supplier<LocalDate> aujourdHui = LocalDate::now;

    public PlageDates() {
        getStyleClass().addAll("champ-boite", "champ-select", "champ-plage");
        setAlignment(Pos.CENTER_LEFT);
        setFocusTraversable(true);

        affichage.getStyleClass().add("champ-select__valeur");
        affichage.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(affichage, Priority.ALWAYS);
        FontIcon calendrier = new FontIcon("fa-calendar");
        calendrier.getStyleClass().add("champ-select__chevron");
        getChildren().addAll(affichage, calendrier);

        debut.addListener(o -> majAffichage());
        fin.addListener(o -> majAffichage());
        majAffichage();

        setOnMouseClicked(e -> {
            if (e.getButton() == MouseButton.PRIMARY && !isDisabled()) {
                requestFocus();
                ouvrir();
            }
        });
        setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ENTER || e.getCode() == KeyCode.SPACE
                    || (e.getCode() == KeyCode.DOWN && e.isAltDown())) {
                ouvrir();
                e.consume();
            }
        });
    }

    private void majAffichage() {
        signature.set(debut.get() + "/" + fin.get());
        boolean vide = debut.get() == null || fin.get() == null;
        affichage.setText(vide ? "Choisir une période"
                : Formats.dateCourte(debut.get()) + "  —  " + Formats.dateCourte(fin.get()));
        affichage.getStyleClass().remove("champ-select__valeur--invite");
        if (vide) {
            affichage.getStyleClass().add("champ-select__valeur--invite");
        }
        setAccessibleText(vide ? "Période non choisie"
                : "Du " + Formats.date(debut.get()) + " au " + Formats.date(fin.get()));
    }

    private void ouvrir() {
        if (popup == null) {
            construirePopup();
        }
        calendrierDebut.setValue(debut.get());
        calendrierFin.setValue(fin.get());
        Flottant.afficherSous(popup, this, Flottant.Alignement.GAUCHE);
    }

    private void construirePopup() {
        calendrierDebut = new DatePicker();
        calendrierFin = new DatePicker();
        Selects.configurer(calendrierDebut);
        Selects.configurer(calendrierFin);
        calendrierDebut.setDayCellFactory(v -> celluleDePlage(false));
        calendrierFin.setDayCellFactory(v -> celluleDePlage(true));
        // Changer une borne redessine les deux calendriers (plage surlignee).
        calendrierDebut.valueProperty().addListener((o, a, d) -> {
            if (d != null && calendrierFin.getValue() != null && calendrierFin.getValue().isBefore(d)) {
                calendrierFin.setValue(d);
            }
            rafraichir();
        });
        calendrierFin.valueProperty().addListener(o -> rafraichir());

        Node grilleDebut = new DatePickerSkin(calendrierDebut).getPopupContent();
        Node grilleFin = new DatePickerSkin(calendrierFin).getPopupContent();
        grilleDebut.getStyleClass().add("date-picker-popup");
        grilleFin.getStyleClass().add("date-picker-popup");
        grilleDebut.setStyle("-fx-effect: null; -fx-border-width: 0;");
        grilleFin.setStyle("-fx-effect: null; -fx-border-width: 0;");

        Label titreDebut = new Label("DU");
        titreDebut.getStyleClass().add("plage__titre-calendrier");
        Label titreFin = new Label("AU");
        titreFin.getStyleClass().add("plage__titre-calendrier");
        Region separateur = new Region();
        separateur.getStyleClass().add("plage__separateur");
        HBox calendriers = new HBox(new VBox(4, titreDebut, grilleDebut), separateur,
                new VBox(4, titreFin, grilleFin));
        calendriers.getStyleClass().add("plage__calendriers");

        VBox presets = new VBox(
                preset("Aujourd'hui", 0, 0),
                preset("7 derniers jours", -6, 0),
                preset("30 derniers jours", -29, 0),
                presetMois("Ce mois-ci", 0),
                presetMois("Mois dernier", -1));
        presets.getStyleClass().add("plage__presets");

        resume = new Label();
        resume.getStyleClass().add("plage__resume");
        Region pousse = new Region();
        HBox.setHgrow(pousse, Priority.ALWAYS);
        Button effacer = new Button("Effacer");
        effacer.getStyleClass().addAll("btn", "btn--fantome", "btn--sm");
        effacer.setOnAction(e -> {
            calendrierDebut.setValue(null);
            calendrierFin.setValue(null);
        });
        Button appliquer = new Button("Appliquer");
        appliquer.getStyleClass().addAll("btn", "btn--primaire", "btn--sm");
        appliquer.disableProperty().bind(Bindings.createBooleanBinding(
                () -> (calendrierDebut.getValue() == null) != (calendrierFin.getValue() == null),
                calendrierDebut.valueProperty(), calendrierFin.valueProperty()));
        appliquer.setDefaultButton(true);
        appliquer.setOnAction(e -> {
            debut.set(calendrierDebut.getValue());
            fin.set(calendrierFin.getValue());
            popup.hide();
            requestFocus();
        });
        HBox pied = new HBox(resume, pousse, effacer, appliquer);
        pied.getStyleClass().add("panneau-flottant__pied");
        pied.setAlignment(Pos.CENTER_LEFT);

        HBox corps = new HBox(presets, calendriers);
        VBox panneau = new VBox(corps, pied);
        panneau.getStyleClass().add("panneau-flottant");
        popup = Flottant.creer(panneau);
        rafraichir();
    }

    private Button preset(String libelle, int decalageDebut, int decalageFin) {
        Button b = new Button(libelle);
        b.getStyleClass().add("plage__preset");
        b.setMaxWidth(Double.MAX_VALUE);
        b.setOnAction(e -> {
            LocalDate jour = aujourdHui.get();
            calendrierDebut.setValue(jour.plusDays(decalageDebut));
            calendrierFin.setValue(jour.plusDays(decalageFin));
        });
        return b;
    }

    private Button presetMois(String libelle, int decalageMois) {
        Button b = new Button(libelle);
        b.getStyleClass().add("plage__preset");
        b.setMaxWidth(Double.MAX_VALUE);
        b.setOnAction(e -> {
            LocalDate premier = aujourdHui.get().plusMonths(decalageMois).withDayOfMonth(1);
            LocalDate dernier = decalageMois == 0 ? aujourdHui.get() : premier.plusMonths(1).minusDays(1);
            calendrierDebut.setValue(premier);
            calendrierFin.setValue(dernier);
        });
        return b;
    }

    private DateCell celluleDePlage(boolean pourFin) {
        return new DateCell() {
            @Override
            public void updateItem(LocalDate jour, boolean vide) {
                super.updateItem(jour, vide);
                getStyleClass().remove("dans-plage");
                if (vide || jour == null) {
                    return;
                }
                LocalDate d = calendrierDebut.getValue();
                LocalDate f = calendrierFin.getValue();
                if (pourFin && d != null && jour.isBefore(d)) {
                    setDisable(true);
                }
                if (d != null && f != null && jour.isAfter(d) && jour.isBefore(f)) {
                    getStyleClass().add("dans-plage");
                }
            }
        };
    }

    private void rafraichir() {
        LocalDate d = calendrierDebut.getValue();
        LocalDate f = calendrierFin.getValue();
        // Reinstaller la fabrique force le calendrier a redessiner ses jours.
        calendrierDebut.setDayCellFactory(v -> celluleDePlage(false));
        calendrierFin.setDayCellFactory(v -> celluleDePlage(true));
        if (resume != null) {
            if (d == null || f == null) {
                resume.setText("Aucune période");
            } else {
                long jours = ChronoUnit.DAYS.between(d, f) + 1;
                resume.setText(jours + (jours > 1 ? " jours" : " jour"));
            }
        }
    }

    public void setAujourdHui(Supplier<LocalDate> source) {
        this.aujourdHui = source == null ? LocalDate::now : source;
    }

    public ObjectProperty<LocalDate> debutProperty() { return debut; }
    public LocalDate getDebut() { return debut.get(); }
    public void setDebut(LocalDate d) { debut.set(d); }

    public ObjectProperty<LocalDate> finProperty() { return fin; }
    public LocalDate getFin() { return fin.get(); }
    public void setFin(LocalDate f) { fin.set(f); }

    @Override
    public Observable valeurObservable() {
        return signature;
    }
}
