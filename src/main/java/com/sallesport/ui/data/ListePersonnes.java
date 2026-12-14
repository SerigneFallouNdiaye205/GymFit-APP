package com.sallesport.ui.data;

import java.util.List;
import java.util.function.Consumer;

import org.kordamp.ikonli.javafx.FontIcon;

import com.sallesport.ui.form.ChampRecherche;
import com.sallesport.ui.format.Formats;
import com.sallesport.ui.overlay.PanneauLateral;

import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

public class ListePersonnes extends VBox {

    private final ChampRecherche recherche = new ChampRecherche();
    private final VBox lignes = new VBox(2);
    private final Label vide = new Label();
    private List<Personne> personnes = List.of();
    private Consumer<Personne> onPersonne;

    public ListePersonnes() {
        getStyleClass().add("liste-personnes");
        setSpacing(12);
        recherche.setPromptText("Rechercher une personne");
        recherche.setDelai(Duration.ZERO);
        recherche.setLongueurMin(0);
        recherche.texteProperty().addListener((o, a, t) -> afficher(t));
        vide.getStyleClass().add("panneau-flottant__vide");
        vide.setWrapText(true);
        getChildren().addAll(recherche, lignes);
    }

    public void setPersonnes(List<Personne> personnes) {
        this.personnes = personnes == null ? List.of() : List.copyOf(personnes);
        recherche.setVisible(this.personnes.size() > 6);
        recherche.setManaged(recherche.isVisible());
        afficher(recherche.getTexte());
    }

    public void setOnPersonne(Consumer<Personne> action) {
        this.onPersonne = action;
        afficher(recherche.getTexte());
    }

    private void afficher(String terme) {
        lignes.getChildren().clear();
        for (Personne p : personnes) {
            if (Formats.correspond(p.nom() + " " + p.legende(), terme)) {
                lignes.getChildren().add(ligne(p));
            }
        }
        if (lignes.getChildren().isEmpty()) {
            vide.setText(personnes.isEmpty() ? "Personne pour le moment."
                    : "Aucune personne ne correspond à « " + terme.trim() + " ».");
            lignes.getChildren().add(vide);
        }
    }

    private HBox ligne(Personne p) {
        Label nom = new Label(p.nom());
        nom.getStyleClass().add("ligne-personne__nom");
        Label legende = new Label(p.legende());
        legende.getStyleClass().add("ligne-personne__role");
        VBox textes = new VBox(2, nom, legende);
        HBox.setHgrow(textes, Priority.ALWAYS);

        HBox ligne = new HBox(Avatar.de(p, Avatar.Taille.NORMAL), textes);
        ligne.getStyleClass().add("ligne-personne");
        ligne.setAlignment(Pos.CENTER_LEFT);
        ligne.setAccessibleText(p.nom() + ", " + p.legende());
        if (onPersonne != null) {
            FontIcon chevron = new FontIcon("fa-angle-right");
            chevron.getStyleClass().add("ligne-personne__chevron");
            Region pousse = new Region();
            ligne.getChildren().addAll(pousse, chevron);
            ligne.setFocusTraversable(true);
            ligne.setOnMouseClicked(e -> onPersonne.accept(p));
            ligne.setOnKeyPressed(e -> {
                if (e.getCode() == KeyCode.ENTER || e.getCode() == KeyCode.SPACE) {
                    onPersonne.accept(p);
                    e.consume();
                }
            });
        } else {
            ligne.getStyleClass().add("ligne-personne--statique");
        }
        return ligne;
    }

    public static PanneauLateral dansPanneau(Pane hote, String categorie, String titre,
                                             List<Personne> personnes, Consumer<Personne> onPersonne) {
        ListePersonnes liste = new ListePersonnes();
        liste.setPersonnes(personnes);
        liste.setOnPersonne(onPersonne);
        Label labelTitre = new Label(titre + " · " + personnes.size());
        labelTitre.getStyleClass().add("panneau-lateral__titre");
        PanneauLateral panneau = new PanneauLateral(categorie);
        panneau.setEntete(labelTitre);
        panneau.setCorps(liste);
        panneau.ouvrir(hote);
        return panneau;
    }
}
