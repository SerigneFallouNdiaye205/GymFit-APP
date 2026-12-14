package com.sallesport.ui.overlay;

import java.util.ArrayList;
import java.util.List;

import org.kordamp.ikonli.javafx.FontIcon;

import javafx.animation.FadeTransition;
import javafx.animation.PauseTransition;
import javafx.animation.SequentialTransition;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Popup;
import javafx.stage.Window;
import javafx.util.Duration;

public final class Toast {

    public enum Ton { SUCCES, INFO, ERREUR }

    private static final Duration APPARITION = Duration.millis(180);
    private static final Duration LECTURE = Duration.millis(3200);
    private static final double MARGE_BAS = 64;
    private static final double ECART = 8;

    private static final List<Popup> ACTIFS = new ArrayList<>();

    private Toast() {
    }

    public static void succes(Node source, String texte) {
        afficher(source, Ton.SUCCES, texte);
    }

    public static void info(Node source, String texte) {
        afficher(source, Ton.INFO, texte);
    }

    public static void erreur(Node source, String texte) {
        afficher(source, Ton.ERREUR, texte);
    }

    public static void afficher(Node source, Ton ton, String texte) {
        if (source == null || source.getScene() == null || source.getScene().getWindow() == null) {
            return;
        }
        Window fenetre = source.getScene().getWindow();
        Scene scene = source.getScene();

        FontIcon icone = new FontIcon(switch (ton) {
            case SUCCES -> "fa-check-circle";
            case ERREUR -> "fa-exclamation-circle";
            case INFO -> "fa-info-circle";
        });
        icone.getStyleClass().addAll("toast__icone", "toast__icone--" + ton.name().toLowerCase());
        Label message = new Label(texte);
        message.getStyleClass().add("toast__texte");
        message.setWrapText(true);
        message.setMaxWidth(360);
        HBox contenu = new HBox(10, icone, message);
        contenu.getStyleClass().add("toast");
        contenu.setAlignment(Pos.CENTER_LEFT);
        VBox racine = new VBox(contenu);

        Popup popup = Flottant.creer(racine);
        popup.setAutoHide(false);
        popup.setHideOnEscape(false);
        popup.show(fenetre);

        racine.applyCss();
        racine.autosize();
        double largeur = racine.prefWidth(-1);
        double hauteur = racine.prefHeight(largeur);
        double empilement = 0;
        for (Popup autre : ACTIFS) {
            empilement += autre.getHeight() + ECART;
        }

        // Centre en bas : le coin inferieur droit est celui des actions
        // primaires (formulaire, panneau lateral), un toast ne les couvre pas.
        popup.setX(fenetre.getX() + scene.getX() + (scene.getWidth() - largeur) / 2);
        popup.setY(fenetre.getY() + scene.getY() + scene.getHeight() - hauteur - MARGE_BAS - empilement);
        ACTIFS.add(popup);

        Flottant.animerEntree(racine, 8);
        FadeTransition sortie = new FadeTransition(APPARITION, racine);
        sortie.setToValue(0);
        SequentialTransition vie = new SequentialTransition(new PauseTransition(LECTURE), sortie);
        vie.setOnFinished(e -> {
            popup.hide();
            ACTIFS.remove(popup);
        });

        // Cliquer le toast le ferme tout de suite.
        racine.setOnMouseClicked(e -> vie.jumpTo(LECTURE));
        vie.play();
    }
}
