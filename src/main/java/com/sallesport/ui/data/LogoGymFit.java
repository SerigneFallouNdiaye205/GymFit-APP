package com.sallesport.ui.data;

import java.io.InputStream;

import javafx.scene.image.Image;
import javafx.scene.image.ImageView;

public final class LogoGymFit {

    private static final String RESSOURCE = "/images/logo-gymfit.png";

    private static Image cache;

    private LogoGymFit() {}

    public static Image image() {
        if (cache == null) {
            try (InputStream flux = LogoGymFit.class.getResourceAsStream(RESSOURCE)) {
                if (flux != null) {
                    cache = new Image(flux);
                }
            } catch (Exception e) {
                // Un logo manquant ne doit jamais empecher une page de s'afficher.
                System.err.println("Logo introuvable (" + RESSOURCE + ") : " + e.getMessage());
            }
        }
        return cache;
    }

    public static ImageView vue(double hauteur) {
        ImageView vue = new ImageView();
        Image logo = image();
        if (logo != null) {
            vue.setImage(logo);
        }
        vue.setPreserveRatio(true);
        vue.setSmooth(true);
        vue.setFitHeight(hauteur);
        return vue;
    }
}
