package com.sallesport.ui.theme;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import javafx.scene.Scene;

public final class ThemeManager {

    private static final List<String> COUCHES = List.of(
            "/css/tokens.css",
            "/css/base.css",
            "/css/espacements.css",
            "/css/layout.css",
            "/css/components.css",
            "/css/forms.css",
            "/css/data.css",
            "/css/states.css",
            "/css/feedback.css",
            "/css/pages.css",
            "/css/bridge.css",
            "/css/presences.css",
            "/css/boutons.css",
            "/css/tableau-de-bord.css"
    );

    private static final Map<ThemeMode, String> JETONS = Map.of(
            ThemeMode.CLAIR, "/css/tokens.css",
            ThemeMode.SOMBRE, "/css/tokens-sombre.css");

    private static ThemeMode modeActif = ThemeMode.CLAIR;

    private ThemeManager() {}

    public static void appliquer(Scene scene) {
        appliquer(scene, modeActif);
    }

    public static void appliquer(Scene scene, ThemeMode mode) {
        if (scene == null) {
            throw new IllegalArgumentException("La scene ne peut pas etre nulle.");
        }
        modeActif = mode;
        scene.getStylesheets().setAll(feuilles());
        if (scene.getRoot() != null) {
            scene.getRoot().getStyleClass().remove("theme-sombre");
            if (mode == ThemeMode.SOMBRE) {
                scene.getRoot().getStyleClass().add("theme-sombre");
            }
        }
    }

    public static ThemeMode getModeActif() {
        return modeActif;
    }

    private static String feuilleDe(String chemin) {
        var ressource = ThemeManager.class.getResource(chemin);
        if (ressource == null) {
            throw new IllegalStateException(
                    "Feuille de style introuvable : " + chemin
                    + ". Verifiez qu'elle est bien dans src/main/resources.");
        }
        return ressource.toExternalForm();
    }

    public static String getCheminJetons() {
        return JETONS.get(modeActif);
    }


    public static List<String> feuilles() {
        List<String> feuilles = new ArrayList<>();
        feuilles.add(feuilleDe(JETONS.get(modeActif)));
        for (int i = 1; i < COUCHES.size(); i++) {
            feuilles.add(feuilleDe(COUCHES.get(i)));
        }
        return feuilles;
    }
}
