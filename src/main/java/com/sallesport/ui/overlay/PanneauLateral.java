package com.sallesport.ui.overlay;

import org.kordamp.ikonli.javafx.FontIcon;

import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.ParallelTransition;
import javafx.animation.TranslateTransition;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;


public class PanneauLateral extends StackPane {

    private static final Duration GLISSEMENT = Duration.millis(200);
    private static final double LARGEUR = 440;

    private final VBox panneau = new VBox();
    private final Region voile = new Region();
    private final VBox entete = new VBox(2);
    private final HBox pied = new HBox(12);
    private final ScrollPane defilement = new ScrollPane();
    private final Label categorie = new Label();

    private Node focusAvant;
    private Runnable onFerme = () -> { };
    private boolean fermeture;

    public PanneauLateral(String libelleCategorie) {
        getStyleClass().add("panneau-lateral-hote");

        voile.getStyleClass().add("panneau-lateral-voile");
        voile.setOnMouseClicked(e -> fermer());

        categorie.getStyleClass().add("panneau-lateral__categorie");
        categorie.setText(libelleCategorie == null ? "" : libelleCategorie.toUpperCase());

        Button fermer = new Button();
        fermer.getStyleClass().add("bouton-icone");
        FontIcon croix = new FontIcon("fa-times");
        croix.getStyleClass().add("bouton-icone__icone");
        fermer.setGraphic(croix);
        fermer.setAccessibleText("Fermer le panneau");
        fermer.setTooltip(new Tooltip("Fermer (Échap)"));
        fermer.setOnAction(e -> fermer());

        Region pousse = new Region();
        HBox.setHgrow(pousse, Priority.ALWAYS);
        HBox barreHaute = new HBox(categorie, pousse, fermer);
        barreHaute.setAlignment(Pos.CENTER_LEFT);

        VBox tete = new VBox(4, barreHaute, entete);
        tete.getStyleClass().add("panneau-lateral__entete");

        defilement.setFitToWidth(true);
        defilement.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        defilement.getStyleClass().add("defilement-transparent");
        VBox.setVgrow(defilement, Priority.ALWAYS);

        pied.getStyleClass().add("panneau-lateral__pied");
        pied.setVisible(false);
        pied.setManaged(false);

        // Quand la hauteur manque, seul le corps defile : l'en-tete et les
        // actions ne sont jamais ecrases.
        tete.setMinHeight(Region.USE_PREF_SIZE);
        pied.setMinHeight(Region.USE_PREF_SIZE);
        panneau.getStyleClass().add("panneau-lateral");
        panneau.getChildren().addAll(tete, defilement, pied);
        panneau.setPrefWidth(LARGEUR);
        panneau.setMaxWidth(LARGEUR);
        StackPane.setAlignment(panneau, Pos.CENTER_RIGHT);

        getChildren().addAll(voile, panneau);
        addEventHandler(javafx.scene.input.KeyEvent.KEY_PRESSED, e -> {
            if (e.getCode() == KeyCode.ESCAPE) {
                fermer();
                e.consume();
            }
        });
    }

    /** Contenu de l'en-tete, sous la categorie : identite de l'objet. */
    public void setEntete(Node... noeuds) {
        entete.getChildren().setAll(noeuds);
    }

    /** Corps defilant du panneau. */
    public void setCorps(Node corps) {
        VBox enveloppe = new VBox(corps);
        enveloppe.getStyleClass().add("panneau-lateral__corps");
        defilement.setContent(enveloppe);
    }

    public void setPied(Node... noeuds) {
        pied.getChildren().setAll(noeuds);
        pied.setVisible(noeuds.length > 0);
        pied.setManaged(noeuds.length > 0);
    }

    public void setOnFerme(Runnable action) {
        this.onFerme = action == null ? () -> { } : action;
    }

    public void ouvrir(Pane hote) {
        focusAvant = hote.getScene() == null ? null : hote.getScene().getFocusOwner();
        hote.getChildren().removeIf(n -> n instanceof PanneauLateral);
        hote.getChildren().add(this);

        panneau.setTranslateX(LARGEUR);
        voile.setOpacity(0);
        TranslateTransition entree = new TranslateTransition(GLISSEMENT, panneau);
        entree.setToX(0);
        entree.setInterpolator(Interpolator.EASE_OUT);
        FadeTransition fondu = new FadeTransition(GLISSEMENT, voile);
        fondu.setToValue(1);
        new ParallelTransition(entree, fondu).play();
        panneau.requestFocus();
    }

    public void fermer() {
        if (fermeture || getParent() == null) {
            return;
        }
        fermeture = true;
        TranslateTransition sortie = new TranslateTransition(GLISSEMENT, panneau);
        sortie.setToX(LARGEUR);
        sortie.setInterpolator(Interpolator.EASE_IN);
        FadeTransition fondu = new FadeTransition(GLISSEMENT, voile);
        fondu.setToValue(0);
        ParallelTransition t = new ParallelTransition(sortie, fondu);
        t.setOnFinished(e -> {
            if (getParent() instanceof Pane parent) {
                parent.getChildren().remove(this);
            }
            fermeture = false;
            if (focusAvant != null && focusAvant.getScene() != null) {
                focusAvant.requestFocus();
            }
            onFerme.run();
        });
        t.play();
    }

    public boolean estOuvert() {
        return getParent() != null && !fermeture;
    }
}
