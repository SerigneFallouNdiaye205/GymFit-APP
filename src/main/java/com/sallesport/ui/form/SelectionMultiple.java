package com.sallesport.ui.form;

import java.util.function.Function;

import org.kordamp.ikonli.javafx.FontIcon;

import com.sallesport.ui.format.Formats;
import com.sallesport.ui.overlay.Flottant;

import javafx.beans.Observable;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Popup;
import javafx.util.Duration;

public class SelectionMultiple<T> extends HBox implements ControleDeChamp {

    private static final int PUCES_VISIBLES = 2;
    private static final double HAUTEUR_LIGNE = 40;

    private final ObservableList<T> elements = FXCollections.observableArrayList();
    private final ObservableList<T> selection = FXCollections.observableArrayList();
    private final FilteredList<T> filtres = new FilteredList<>(elements, t -> true);
    private final StringProperty promptText = new SimpleStringProperty(this, "promptText", "Sélectionner…");

    private final HBox puces = new HBox(6);
    private final Label invite = new Label();
    private Function<T, String> libelle = String::valueOf;
    private Popup popup;
    private ListView<T> liste;

    public SelectionMultiple() {
        getStyleClass().addAll("champ-boite", "champ-select", "champ-multiple");
        setAlignment(Pos.CENTER_LEFT);
        setFocusTraversable(true);

        puces.setAlignment(Pos.CENTER_LEFT);
        puces.setMinWidth(0);
        invite.getStyleClass().addAll("champ-select__valeur", "champ-select__valeur--invite");
        invite.textProperty().bind(promptText);
        Region pousse = new Region();
        HBox.setHgrow(pousse, Priority.ALWAYS);
        FontIcon chevron = new FontIcon("fa-chevron-down");
        chevron.getStyleClass().add("champ-select__chevron");
        getChildren().addAll(invite, puces, pousse, chevron);

        selection.addListener((ListChangeListener<T>) c -> majPuces());
        majPuces();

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
            } else if (e.getCode() == KeyCode.BACK_SPACE && !selection.isEmpty()) {
                selection.remove(selection.size() - 1);
                e.consume();
            }
        });
    }

    private void majPuces() {
        puces.getChildren().clear();
        boolean vide = selection.isEmpty();
        invite.setVisible(vide);
        invite.setManaged(vide);
        for (int i = 0; i < Math.min(PUCES_VISIBLES, selection.size()); i++) {
            puces.getChildren().add(puce(selection.get(i)));
        }
        int reste = selection.size() - PUCES_VISIBLES;
        if (reste > 0) {
            Label plus = new Label("+" + reste);
            plus.getStyleClass().addAll("puce", "puce--plus", "puce__texte");
            puces.getChildren().add(plus);
        }
        setAccessibleText(vide ? promptText.get()
                : selection.size() + " sélectionné" + (selection.size() > 1 ? "s" : ""));
        if (liste != null) {
            liste.refresh();
        }
    }

    private HBox puce(T t) {
        Label texte = new Label(libelle.apply(t));
        texte.getStyleClass().add("puce__texte");
        Button retirer = new Button();
        retirer.getStyleClass().setAll("puce__retirer");
        retirer.setGraphic(new FontIcon("fa-times"));
        retirer.setFocusTraversable(false);
        retirer.setAccessibleText("Retirer " + libelle.apply(t));
        retirer.setOnAction(e -> selection.remove(t));
        // Retirer une puce ne doit pas ouvrir la liste.
        retirer.setOnMouseClicked(e -> e.consume());
        HBox puce = new HBox(texte, retirer);
        puce.getStyleClass().add("puce");
        return puce;
    }

    private void ouvrir() {
        if (popup == null) {
            construirePopup();
        }
        filtres.setPredicate(t -> true);
        ajusterHauteur();
        liste.refresh();
        Flottant.afficherSous(popup, this, Flottant.Alignement.GAUCHE);
    }

    private void construirePopup() {
        ChampRecherche recherche = new ChampRecherche();
        recherche.getStyleClass().add("champ--compact");
        recherche.setDelai(Duration.ZERO);
        recherche.setLongueurMin(0);
        recherche.texteProperty().addListener((o, a, terme) -> {
            filtres.setPredicate(t -> Formats.correspond(libelle.apply(t), terme));
            ajusterHauteur();
        });

        liste = new ListView<>(filtres);
        liste.getStyleClass().add("liste-flottante");
        liste.setFixedCellSize(HAUTEUR_LIGNE);
        liste.setCellFactory(v -> new ListCell<>() {
            private final CheckBox caseOption = new CheckBox();

            {
                caseOption.setMouseTransparent(true);
                caseOption.setFocusTraversable(false);
                setOnMouseClicked(e -> {
                    if (!isEmpty()) {
                        basculer(getItem());
                    }
                });
            }

            @Override
            protected void updateItem(T item, boolean vide) {
                super.updateItem(item, vide);
                if (vide || item == null) {
                    setGraphic(null);
                    return;
                }
                caseOption.setText(libelle.apply(item));
                caseOption.setSelected(selection.contains(item));
                setGraphic(caseOption);
            }
        });
        liste.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.SPACE || e.getCode() == KeyCode.ENTER) {
                T t = liste.getSelectionModel().getSelectedItem();
                if (t != null) {
                    basculer(t);
                }
                e.consume();
            }
        });
        Label vide = new Label("Aucun résultat.");
        vide.getStyleClass().add("panneau-flottant__vide");
        liste.setPlaceholder(vide);

        Button toutEffacer = new Button("Tout effacer");
        toutEffacer.getStyleClass().addAll("btn", "btn--fantome", "btn--sm");
        toutEffacer.setOnAction(e -> selection.clear());
        Button terminer = new Button("Terminé");
        terminer.getStyleClass().addAll("btn", "btn--secondaire", "btn--sm");
        terminer.setOnAction(e -> popup.hide());
        HBox pied = new HBox(toutEffacer, terminer);
        pied.getStyleClass().add("panneau-flottant__pied");

        VBox panneau = new VBox(recherche, liste, pied);
        panneau.getStyleClass().add("panneau-flottant");
        panneau.setPrefWidth(Math.max(getWidth(), 280));
        popup = Flottant.creer(panneau);
    }

    private void basculer(T t) {
        if (selection.contains(t)) {
            selection.remove(t);
        } else {
            selection.add(t);
        }
    }

    private void ajusterHauteur() {
        int lignes = Math.max(1, Math.min(6, filtres.size()));
        liste.setPrefHeight(filtres.isEmpty() ? 56 : lignes * HAUTEUR_LIGNE + 2);
    }

    public ObservableList<T> getElements() { return elements; }
    public ObservableList<T> getSelection() { return selection; }

    public void setLibelle(Function<T, String> libelle) {
        this.libelle = libelle == null ? String::valueOf : libelle;
        majPuces();
    }

    public StringProperty promptTextProperty() { return promptText; }
    public String getPromptText() { return promptText.get(); }
    public void setPromptText(String texte) { promptText.set(texte); }

    @Override
    public Observable valeurObservable() {
        return selection;
    }
}
