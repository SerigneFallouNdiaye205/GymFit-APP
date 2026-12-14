package com.sallesport.ui.data;

import java.io.InputStream;

import javafx.scene.effect.ColorAdjust;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Paint;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Rectangle;


public final class PhotoFond extends StackPane {

    public static final String RESSOURCE_SALLE = "/images/gymfit-background.jpg";

    private static Image cache;

    private static final ColorAdjust AJUSTEMENT = new ColorAdjust(0, 0, -0.06, -0.25);

    public record ZoneInteret(double x, double y, double largeur, double hauteur) {

        public static final ZoneInteret TOUTE = new ZoneInteret(0, 0, 1, 1);

        public static ZoneInteret de(double x, double y, double largeur, double hauteur) {
            return new ZoneInteret(x, y, largeur, hauteur);
        }
    }

    private final ImageView vue = new ImageView();
    private final Rectangle voile = new Rectangle();
    private final ZoneInteret zone;

    private PhotoFond(ZoneInteret zone) {
        this.zone = zone;
        // La couche est purement decorative : elle ne doit jamais capter un
        // clic destine a la carte qui la surmonte.
        setMouseTransparent(true);
        // L'image est posee a la main : elle ne doit pas etre redimensionnee
        // par le parent, qui l'ecraserait de toute facon.
        vue.setManaged(false);
        vue.setMouseTransparent(true);
        vue.setPreserveRatio(false);
        vue.setSmooth(true);
        vue.setEffect(AJUSTEMENT);

        voile.setManaged(false);
        voile.setMouseTransparent(true);
        voile.widthProperty().bind(widthProperty());
        voile.heightProperty().bind(heightProperty());

        getChildren().addAll(vue, voile);

        widthProperty().addListener((o, avant, apres) -> recadrer());
        heightProperty().addListener((o, avant, apres) -> recadrer());
        vue.imageProperty().addListener((o, avant, apres) -> recadrer());
    }

    public static PhotoFond creer(Image photo, Paint teinte, double rayon) {
        return creer(photo, teinte, rayon, ZoneInteret.TOUTE);
    }

    public static PhotoFond creer(Image photo, Paint teinte, double rayon, ZoneInteret zone) {
        PhotoFond fond = new PhotoFond(zone);
        fond.vue.setImage(photo);
        fond.voile.setFill(teinte);

        // Le masque suit la taille de la couche : sans lui, la photo deborderait
        // des coins arrondis de la carte.
        Rectangle masque = new Rectangle();
        masque.setArcWidth(rayon * 2);
        masque.setArcHeight(rayon * 2);
        masque.widthProperty().bind(fond.widthProperty());
        masque.heightProperty().bind(fond.heightProperty());
        fond.setClip(masque);

        fond.recadrer();
        return fond;
    }

    public static Paint voileUniform(double opacite) {
        return Color.web("#08090B", opacite);
    }

    public static Paint voileDegrade() {
        return new LinearGradient(
                0, 0, 1, 0,
                true, javafx.scene.paint.CycleMethod.NO_CYCLE,
                new Stop(0.00, Color.web("#08090B", 0.10)),
                new Stop(0.20, Color.web("#08090B", 0.55)),
                new Stop(0.38, Color.web("#08090B", 0.88)),
                new Stop(0.58, Color.web("#08090B", 0.97)),
                new Stop(1.00, Color.web("#08090B", 0.99)));
    }

    public static Image photoSalle() {
        if (cache == null) {
            try (InputStream flux = PhotoFond.class.getResourceAsStream(RESSOURCE_SALLE)) {
                if (flux != null) {
                    cache = new Image(flux);
                }
            } catch (Exception e) {
                // Une photo manquante ne doit jamais empecher l'ecran de
                // s'afficher : la couche reste simplement sans image.
                System.err.println("Photo de la salle introuvable ("
                        + RESSOURCE_SALLE + ") : " + e.getMessage());
            }
        }
        return cache;
    }

    private void recadrer() {
        Image image = vue.getImage();
        double largeur = getWidth();
        double hauteur = getHeight();
        if (image == null || largeur <= 0 || hauteur <= 0) {
            return;
        }
        double imageLargeur = image.getWidth();
        double imageHauteur = image.getHeight();

        // La zone d'interet, ramenee en pixels source.
        double zoneX = zone.x() * imageLargeur;
        double zoneY = zone.y() * imageHauteur;
        double zoneLargeur = Math.max(1, zone.largeur() * imageLargeur);
        double zoneHauteur = Math.max(1, zone.hauteur() * imageHauteur);

        // « cover » : la zone remplit la surface, le reste de l'image est coupe.
        double ratio = Math.max(largeur / zoneLargeur, hauteur / zoneHauteur);
        vue.setFitWidth(imageLargeur * ratio);
        vue.setFitHeight(imageHauteur * ratio);

        // Le centre de la zone tombe au centre de la surface.
        vue.setLayoutX(largeur / 2 - (zoneX + zoneLargeur / 2) * ratio);
        vue.setLayoutY(hauteur / 2 - (zoneY + zoneHauteur / 2) * ratio);
    }
}
