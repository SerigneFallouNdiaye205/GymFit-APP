package com.sallesport.controller;

import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

import com.sallesport.model.LigneSeance;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

public final class PlanningSemaine extends ScrollPane {

    private final GridPane grille = new GridPane();
    private final Consumer<LigneSeance> surClic;

    public PlanningSemaine(Consumer<LigneSeance> surClic) {
        this.surClic = surClic;
        grille.setHgap(10);
        grille.setVgap(8);
        grille.setPadding(new Insets(4));
        for (int i = 0; i < 7; i++) {
            ColumnConstraints c = new ColumnConstraints();
            c.setPercentWidth(100.0 / 7);
            c.setHgrow(Priority.ALWAYS);
            grille.getColumnConstraints().add(c);
        }
        setContent(grille);
        setFitToWidth(true);
        setHbarPolicy(ScrollBarPolicy.NEVER);
        getStyleClass().add("defilement-transparent");
    }

    public void afficher(LocalDate lundi, List<LigneSeance> seances) {
        grille.getChildren().clear();
        LocalDate aujourdhui = LocalDate.now();
        for (int i = 0; i < 7; i++) {
            LocalDate jour = lundi.plusDays(i);
            String nomJour = jour.getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.FRENCH).replace(".", "");
            Label entete = new Label(nomJour.substring(0, 1).toUpperCase(Locale.FRENCH) + nomJour.substring(1)
                    + " " + jour.getDayOfMonth());
            entete.setMaxWidth(Double.MAX_VALUE);
            entete.setAlignment(Pos.CENTER);
            entete.getStyleClass().addAll("t-label", "surface", "bordure", "r-8", "pad-2");
            if (jour.equals(aujourdhui)) {
                entete.setStyle("-fx-border-color: -gy-primaire; -fx-border-width: 1.5;");
            }

            VBox colonne = new VBox(8);
            List<LigneSeance> duJour = seances.stream()
                    .filter(l -> l.getDateSeance().equals(jour))
                    .sorted(Comparator.comparing(LigneSeance::getHeureDebut))
                    .toList();
            for (LigneSeance l : duJour) {
                colonne.getChildren().add(carte(l));
            }
            if (duJour.isEmpty()) {
                Label vide = new Label("Aucune séance");
                vide.getStyleClass().addAll("t-petit", "t-discret");
                vide.setMaxWidth(Double.MAX_VALUE);
                vide.setAlignment(Pos.CENTER);
                vide.setPadding(new Insets(12, 0, 0, 0));
                colonne.getChildren().add(vide);
            }
            grille.add(entete, i, 0);
            grille.add(colonne, i, 1);
        }
    }

    private VBox carte(LigneSeance l) {
        Label heure = new Label(l.getHoraire());
        heure.getStyleClass().add("t-petit");
        Label nom = new Label(l.getNom());
        nom.getStyleClass().add("t-label");
        nom.setWrapText(true);
        Label detail = new Label(l.getNomCoach() + " · " + l.getSalle());
        detail.getStyleClass().add("t-petit");
        detail.setWrapText(true);

        String places = l.getPlaces() + (l.getEnAttente() > 0 ? " (+" + l.getEnAttente() + ")" : "");
        Label lPlaces = new Label(places);
        lPlaces.getStyleClass().add("t-petit");
        Label statut = new Label(l.getStatut());
        statut.setStyle("-fx-font-size: 11px; -fx-font-weight: bold; -fx-text-fill: "
                + StylesSeance.couleurStatut(l.getStatut()) + ";");
        Region espace = new Region();
        HBox.setHgrow(espace, Priority.ALWAYS);
        HBox pied = new HBox(lPlaces, espace, statut);

        VBox carte = new VBox(2, heure, nom, detail, pied);
        carte.getStyleClass().addAll("surface-2", "r-8");
        carte.setPadding(new Insets(8, 10, 8, 10));
        carte.setStyle("-fx-border-color: transparent transparent transparent "
                + StylesSeance.couleurType(l.getType()) + "; -fx-border-width: 0 0 0 4; -fx-border-radius: 8;");
        if (l.isAnnulee()) {
            carte.setOpacity(0.55);
        }
        carte.setCursor(Cursor.HAND);
        carte.setOnMouseClicked(e -> surClic.accept(l));
        return carte;
    }
}

