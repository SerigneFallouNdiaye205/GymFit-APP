package com.sallesport.ui.overlay;

import java.util.function.Supplier;

import org.kordamp.ikonli.javafx.FontIcon;

import com.sallesport.ui.theme.ThemeManager;

import javafx.animation.FadeTransition;
import javafx.animation.ParallelTransition;
import javafx.animation.ScaleTransition;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextInputControl;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.stage.Window;
import javafx.util.Duration;

public final class Dialogue {

    public enum Ton { NEUTRE, DANGER }

    private static final Duration OUVERTURE = Duration.millis(160);

    private Dialogue() {
    }

    public static boolean confirmer(Node source, Ton ton, String titre, String texte,
                                    String libelleConfirmer, String libelleAnnuler) {
        if (source == null || source.getScene() == null) {
            return false;
        }
        Window proprietaire = source.getScene().getWindow();
        Scene sceneProprietaire = source.getScene();
        boolean[] resultat = {false};

        FontIcon icone = new FontIcon(ton == Ton.DANGER ? "fa-exclamation-triangle" : "fa-question-circle");
        icone.getStyleClass().add("dialogue__icone");
        StackPane pave = new StackPane(icone);
        pave.getStyleClass().add("dialogue__pave");
        if (ton == Ton.DANGER) {
            pave.getStyleClass().add("dialogue__pave--danger");
        }
        Label labelTitre = new Label(titre);
        labelTitre.getStyleClass().add("dialogue__titre");
        labelTitre.setWrapText(true);
        HBox entete = new HBox(12, pave, labelTitre);
        entete.getStyleClass().add("dialogue__entete");

        Label labelTexte = new Label(texte);
        labelTexte.getStyleClass().add("dialogue__texte");
        labelTexte.setWrapText(true);

        Stage stage = new Stage(StageStyle.TRANSPARENT);
        Button annuler = new Button(libelleAnnuler);
        annuler.getStyleClass().addAll("btn", "btn--secondaire");
        annuler.setCancelButton(true);
        annuler.setOnAction(e -> stage.close());
        Button confirmer = new Button(libelleConfirmer);
        confirmer.getStyleClass().addAll("btn", ton == Ton.DANGER ? "btn--danger" : "btn--primaire");
        confirmer.setOnAction(e -> {
            resultat[0] = true;
            stage.close();
        });
        if (ton == Ton.DANGER) {
            annuler.setDefaultButton(true);
        } else {
            confirmer.setDefaultButton(true);
        }
        HBox actions = new HBox(12, annuler, confirmer);
        actions.getStyleClass().add("dialogue__actions");

        VBox contenu = new VBox(entete, labelTexte, actions);
        contenu.getStyleClass().add("dialogue__contenu");
        VBox carte = new VBox(contenu);
        carte.getStyleClass().add("dialogue");
        carte.setMaxSize(480, VBox.USE_PREF_SIZE);
        carte.setPrefWidth(440);

        StackPane voile = new StackPane(carte);
        voile.getStyleClass().add("dialogue-voile");
        voile.setAlignment(Pos.CENTER);
        voile.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ESCAPE) {
                stage.close();
            }
        });

        Scene scene = new Scene(voile, sceneProprietaire.getWidth(), sceneProprietaire.getHeight());
        scene.setFill(Color.TRANSPARENT);
        ThemeManager.appliquer(scene);
        stage.setScene(scene);
        stage.initOwner(proprietaire);
        stage.initModality(Modality.WINDOW_MODAL);
        stage.setX(proprietaire.getX() + sceneProprietaire.getX());
        stage.setY(proprietaire.getY() + sceneProprietaire.getY());
        stage.setOnShown(e -> {
            (ton == Ton.DANGER ? annuler : confirmer).requestFocus();
            carte.setScaleX(0.97);
            carte.setScaleY(0.97);
            voile.setOpacity(0);
            FadeTransition fondu = new FadeTransition(OUVERTURE, voile);
            fondu.setToValue(1);
            ScaleTransition echelle = new ScaleTransition(OUVERTURE, carte);
            echelle.setToX(1);
            echelle.setToY(1);
            new ParallelTransition(fondu, echelle).play();
        });
        stage.showAndWait();
        return resultat[0];
    }

    public static boolean demander(Node source, String titre, String texte, Node contenu,
                                   Supplier<String> validation, String libelleValider) {
        if (source == null || source.getScene() == null) {
            return false;
        }
        Window proprietaire = source.getScene().getWindow();
        Scene sceneProprietaire = source.getScene();
        boolean[] resultat = {false};

        FontIcon icone = new FontIcon("fa-key");
        icone.getStyleClass().add("dialogue__icone");
        StackPane pave = new StackPane(icone);
        pave.getStyleClass().add("dialogue__pave");
        Label labelTitre = new Label(titre);
        labelTitre.getStyleClass().add("dialogue__titre");
        labelTitre.setWrapText(true);
        HBox entete = new HBox(12, pave, labelTitre);
        entete.getStyleClass().add("dialogue__entete");

        Label labelTexte = new Label(texte);
        labelTexte.getStyleClass().add("dialogue__texte");
        labelTexte.setWrapText(true);

        Label texteErreur = new Label();
        texteErreur.getStyleClass().add("dialogue__erreur");
        texteErreur.setWrapText(true);
        texteErreur.setVisible(false);
        texteErreur.setManaged(false);

        Stage stage = new Stage(StageStyle.TRANSPARENT);
        Button annuler = new Button("Annuler");
        annuler.getStyleClass().addAll("btn", "btn--secondaire");
        annuler.setCancelButton(true);
        annuler.setOnAction(e -> stage.close());
        Button valider = new Button(libelleValider);
        valider.getStyleClass().addAll("btn", "btn--primaire");
        valider.setDefaultButton(true);
        valider.setOnAction(e -> {
            String erreur = validation == null ? null : validation.get();
            if (erreur == null) {
                resultat[0] = true;
                stage.close();
            } else if (!erreur.isBlank()) {
                texteErreur.setText(erreur);
                texteErreur.setVisible(true);
                texteErreur.setManaged(true);
            }
        });
        HBox actions = new HBox(12, annuler, valider);
        actions.getStyleClass().add("dialogue__actions");

        VBox saisies = new VBox(contenu, texteErreur);
        saisies.getStyleClass().add("dialogue__saisie");
        VBox boite = new VBox(entete, labelTexte, saisies, actions);
        boite.getStyleClass().add("dialogue__contenu");
        VBox carte = new VBox(boite);
        carte.getStyleClass().add("dialogue");
        carte.setMaxSize(480, VBox.USE_PREF_SIZE);
        carte.setPrefWidth(440);

        StackPane voile = new StackPane(carte);
        voile.getStyleClass().add("dialogue-voile");
        voile.setAlignment(Pos.CENTER);
        voile.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ESCAPE) {
                stage.close();
            }
        });

        Scene scene = new Scene(voile, sceneProprietaire.getWidth(), sceneProprietaire.getHeight());
        scene.setFill(Color.TRANSPARENT);
        ThemeManager.appliquer(scene);
        stage.setScene(scene);
        stage.initOwner(proprietaire);
        stage.initModality(Modality.WINDOW_MODAL);
        stage.setX(proprietaire.getX() + sceneProprietaire.getX());
        stage.setY(proprietaire.getY() + sceneProprietaire.getY());
        stage.setOnShown(e -> {
            TextInputControl premiere = premierSaisissable(contenu);
            (premiere == null ? valider : premiere).requestFocus();
            carte.setScaleX(0.97);
            carte.setScaleY(0.97);
            voile.setOpacity(0);
            FadeTransition fondu = new FadeTransition(OUVERTURE, voile);
            fondu.setToValue(1);
            ScaleTransition echelle = new ScaleTransition(OUVERTURE, carte);
            echelle.setToX(1);
            echelle.setToY(1);
            new ParallelTransition(fondu, echelle).play();
        });
        stage.showAndWait();
        return resultat[0];
    }

    private static TextInputControl premierSaisissable(Node noeud) {
        if (noeud instanceof TextInputControl saisie) {
            return saisie;
        }
        if (noeud instanceof Parent parent) {
            for (Node enfant : parent.getChildrenUnmodifiable()) {
                TextInputControl trouve = premierSaisissable(enfant);
                if (trouve != null) {
                    return trouve;
                }
            }
        }
        return null;
    }
}
