package com.sallesport.ui.overlay;

import com.sallesport.ui.theme.ThemeManager;

import javafx.animation.FadeTransition;
import javafx.animation.ParallelTransition;
import javafx.animation.TranslateTransition;
import javafx.geometry.Bounds;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.stage.Popup;
import javafx.stage.Screen;
import javafx.util.Duration;

public final class Flottant {

    public static final Duration OUVERTURE = Duration.millis(150);

    private static final double ECART = 6;

    public enum Alignement { GAUCHE, DROITE }

    private Flottant() {}

    public static Popup creer(Parent contenu) {
        Popup popup = new Popup();
        popup.setAutoHide(true);
        popup.setHideOnEscape(true);
        popup.setAutoFix(true);
        popup.getContent().add(contenu);
        ThemeManager.appliquer(popup.getScene());
        // La racine d'un popup recoit ".root" : sans cela elle peindrait le
        // fond de l'application derriere l'ombre du calque.
        popup.getScene().getRoot().setStyle("-fx-background-color: transparent;");
        return popup;
    }

    public static void afficherSous(Popup popup, Node ancre, Alignement alignement) {
        Bounds b = ancre.localToScreen(ancre.getBoundsInLocal());
        if (b == null) {
            return;
        }
        Parent contenu = (Parent) popup.getContent().get(0);
        contenu.applyCss();
        contenu.autosize();
        double largeur = contenu.prefWidth(-1);
        double hauteur = contenu.prefHeight(largeur);

        double x = alignement == Alignement.DROITE ? b.getMaxX() - largeur : b.getMinX();
        double y = b.getMaxY() + ECART;
        double sens = -4;

        Rectangle2D ecran = Screen.getScreensForRectangle(b.getMinX(), b.getMinY(), 1, 1)
                .stream().findFirst().orElse(Screen.getPrimary()).getVisualBounds();
        if (y + hauteur > ecran.getMaxY() && b.getMinY() - ECART - hauteur > ecran.getMinY()) {
            y = b.getMinY() - ECART - hauteur;
            sens = 4;
        }
        x = Math.max(ecran.getMinX() + 4, Math.min(x, ecran.getMaxX() - largeur - 4));

        popup.show(ancre, x, y);
        animerEntree(contenu, sens);
    }

    public static void animerEntree(Node contenu, double depuisY) {
        contenu.setOpacity(0);
        contenu.setTranslateY(depuisY);
        FadeTransition fondu = new FadeTransition(OUVERTURE, contenu);
        fondu.setToValue(1);
        TranslateTransition glisse = new TranslateTransition(OUVERTURE, contenu);
        glisse.setToY(0);
        new ParallelTransition(fondu, glisse).play();
    }
}
