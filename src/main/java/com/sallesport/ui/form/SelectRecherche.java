package com.sallesport.ui.form;

import java.util.function.Function;

import org.kordamp.ikonli.javafx.FontIcon;

import com.sallesport.ui.format.Formats;
import com.sallesport.ui.overlay.Flottant;

import javafx.beans.Observable;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.css.PseudoClass;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Popup;
import javafx.util.Duration;

public class SelectRecherche<T> extends HBox implements ControleDeChamp {

    private static final PseudoClass OUVERT = PseudoClass.getPseudoClass("showing");
    private static final double HAUTEUR_LIGNE = 40;
    private static final double HAUTEUR_LIGNE_DOUBLE = 54;
    private static final int LIGNES_VISIBLES = 6;

    private final ObjectProperty<T> valeur = new SimpleObjectProperty<>(this, "valeur");
    private final ObservableList<T> elements = FXCollections.observableArrayList();
    private final FilteredList<T> filtres = new FilteredList<>(elements, t -> true);
    private final StringProperty promptText = new SimpleStringProperty(this, "promptText", "Sélectionner…");

    private final Label affichage = new Label();
    private final FontIcon chevron = new FontIcon("fa-chevron-down");

    private Function<T, String> libelle = String::valueOf;
    private Function<T, String> description;
    private Popup popup;
    private ChampRecherche recherche;
    private ListView<T> liste;
    private Label vide;
    private boolean rendreFocus;

    public SelectRecherche() {
        getStyleClass().addAll("champ-boite", "champ-select");
        setAlignment(Pos.CENTER_LEFT);
        setFocusTraversable(true);

        affichage.getStyleClass().add("champ-select__valeur");
        affichage.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(affichage, Priority.ALWAYS);
        chevron.getStyleClass().add("champ-select__chevron");
        getChildren().addAll(affichage, chevron);

        valeur.addListener(o -> majAffichage());
        promptText.addListener(o -> majAffichage());
        majAffichage();

        setOnMouseClicked(e -> {
            if (e.getButton() == MouseButton.PRIMARY && !isDisabled()) {
                requestFocus();
                basculer();
            }
        });
        setOnKeyPressed(e -> {
            boolean ouvrir = e.getCode() == KeyCode.ENTER || e.getCode() == KeyCode.SPACE
                    || (e.getCode() == KeyCode.DOWN && e.isAltDown()) || e.getCode() == KeyCode.F4;
            if (ouvrir) {
                ouvrir();
                e.consume();
            }
        });
    }

    private void majAffichage() {
        T v = valeur.get();
        boolean invite = v == null;
        affichage.setText(invite ? promptText.get() : libelle.apply(v));
        affichage.getStyleClass().remove("champ-select__valeur--invite");
        if (invite) {
            affichage.getStyleClass().add("champ-select__valeur--invite");
        }
        setAccessibleText(invite ? promptText.get() : libelle.apply(v));
    }

    private void basculer() {
        if (popup != null && popup.isShowing()) {
            popup.hide();
        } else {
            ouvrir();
        }
    }

    public void ouvrir() {
        if (isDisabled()) {
            return;
        }
        if (popup == null) {
            construirePopup();
        }
        recherche.effacer();
        filtres.setPredicate(t -> true);
        ajusterHauteur();
        liste.getSelectionModel().clearSelection();
        if (valeur.get() != null) {
            liste.getSelectionModel().select(valeur.get());
            liste.scrollTo(Math.max(0, liste.getSelectionModel().getSelectedIndex() - 2));
        }
        recherche.setPrefWidth(Math.max(getWidth(), 300));
        pseudoClassStateChanged(OUVERT, true);
        chevron.setRotate(180);
        Flottant.afficherSous(popup, this, Flottant.Alignement.GAUCHE);
        recherche.getSaisie().requestFocus();
    }

    public void fermer() {
        rendreFocus = true;
        if (popup != null) {
            popup.hide();
        }
    }

    private void construirePopup() {
        recherche = new ChampRecherche();
        recherche.getStyleClass().add("champ--compact");
        recherche.setPromptText("Rechercher…");
        recherche.setDelai(Duration.ZERO);
        recherche.setLongueurMin(0);
        recherche.texteProperty().addListener((o, a, terme) -> {
            filtres.setPredicate(t -> Formats.correspond(texteRecherche(t), terme));
            vide.setText("Aucun résultat pour « " + terme.trim() + " ».");
            ajusterHauteur();
            if (!filtres.isEmpty()) {
                liste.getSelectionModel().select(0);
                liste.scrollTo(0);
            }
        });

        liste = new ListView<>(filtres);
        liste.getStyleClass().add("liste-flottante");
        liste.setFixedCellSize(description == null ? HAUTEUR_LIGNE : HAUTEUR_LIGNE_DOUBLE);
        liste.setCellFactory(v -> {
            CelluleOption<T> cellule = new CelluleOption<>(libelle, description,
                    t -> java.util.Objects.equals(t, valeur.get()));
            cellule.setOnMouseClicked(e -> {
                if (!cellule.isEmpty()) {
                    choisir(cellule.getItem());
                }
            });
            return cellule;
        });
        vide = new Label("Aucun résultat.");
        vide.getStyleClass().add("panneau-flottant__vide");
        liste.setPlaceholder(vide);

        recherche.getSaisie().setOnKeyPressed(e -> {
            switch (e.getCode()) {
                case DOWN -> {
                    liste.requestFocus();
                    if (liste.getSelectionModel().isEmpty() && !filtres.isEmpty()) {
                        liste.getSelectionModel().select(0);
                    }
                    e.consume();
                }
                case ENTER -> {
                    T choisi = liste.getSelectionModel().getSelectedItem();
                    if (choisi == null && filtres.size() == 1) {
                        choisi = filtres.get(0);
                    }
                    if (choisi != null) {
                        choisir(choisi);
                    }
                    e.consume();
                }
                case ESCAPE -> {
                    fermer();
                    e.consume();
                }
                default -> { }
            }
        });
        liste.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ENTER && liste.getSelectionModel().getSelectedItem() != null) {
                choisir(liste.getSelectionModel().getSelectedItem());
                e.consume();
            } else if (e.getCode() == KeyCode.UP && liste.getSelectionModel().getSelectedIndex() <= 0) {
                recherche.getSaisie().requestFocus();
                e.consume();
            }
        });

        VBox panneau = new VBox(recherche, liste);
        panneau.getStyleClass().add("panneau-flottant");
        popup = Flottant.creer(panneau);
        popup.setOnHidden(e -> {
            pseudoClassStateChanged(OUVERT, false);
            chevron.setRotate(0);
            if (rendreFocus) {
                requestFocus();
            }
            rendreFocus = false;
        });
    }

    private void ajusterHauteur() {
        int lignes = Math.max(1, Math.min(LIGNES_VISIBLES, filtres.size()));
        liste.setPrefHeight(filtres.isEmpty() ? 56 : lignes * liste.getFixedCellSize() + 2);
    }

    private String texteRecherche(T t) {
        String d = description == null ? "" : description.apply(t);
        return libelle.apply(t) + " " + (d == null ? "" : d);
    }

    private void choisir(T t) {
        valeur.set(t);
        fermer();
    }

    // ------------------------------------------------------------ proprietes

    public ObservableList<T> getElements() {
        return elements;
    }

    public void setElements(java.util.Collection<T> nouveaux) {
        elements.setAll(nouveaux);
    }

    public void setLibelle(Function<T, String> libelle) {
        this.libelle = libelle == null ? String::valueOf : libelle;
        majAffichage();
    }

    public void setDescription(Function<T, String> description) {
        this.description = description;
    }

    public ObjectProperty<T> valeurProperty() { return valeur; }
    public T getValeur() { return valeur.get(); }
    public void setValeur(T v) { valeur.set(v); }

    public StringProperty promptTextProperty() { return promptText; }
    public String getPromptText() { return promptText.get(); }
    public void setPromptText(String texte) { promptText.set(texte); }

    @Override
    public Observable valeurObservable() {
        return valeur;
    }
}
