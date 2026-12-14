package com.sallesport.ui.data;

import java.io.File;
import java.util.Locale;

import com.sallesport.ui.format.Formats;

import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.Circle;
import javafx.util.Duration;

public class Avatar extends StackPane {

    /** Nombre de teintes de repli definies dans components.css. */
    private static final int NOMBRE_TEINTES = 6;

    public enum Taille {
        PETIT(26, "avatar--sm"), NORMAL(34, null), MOYEN(40, "avatar--md"),
        SCAN(52, "avatar--scan"), GRAND(56, "avatar--lg"), TRES_GRAND(72, "avatar--xl");

        final double diametre;
        final String classe;

        Taille(double diametre, String classe) {
            this.diametre = diametre;
            this.classe = classe;
        }
    }

    public Avatar(String nom, Taille taille) {
        this(nom, taille, null);
    }

    public Avatar(String nom, Taille taille, String photo) {
        getStyleClass().add("avatar");
        if (taille.classe != null) {
            getStyleClass().add(taille.classe);
        }
        // Teinte stable derivee du nom : deux personnes sans photo restent
        // distinctes a l'oeil, sans couleur aleatoire d'un affichage a l'autre.
        getStyleClass().add("avatar--teinte-" + teinte(nom));
        Label initiales = new Label(Formats.initiales(nom));
        initiales.getStyleClass().add("avatar__initiales");
        getChildren().add(initiales);
        setAccessibleText(nom);

        Image image = charger(photo, taille.diametre);
        if (image != null) {
            ImageView vue = new ImageView(image);
            vue.setFitWidth(taille.diametre);
            vue.setFitHeight(taille.diametre);
            vue.setPreserveRatio(false);
            vue.setClip(new Circle(taille.diametre / 2, taille.diametre / 2, taille.diametre / 2));
            // Les initiales restent dessous tant que l'image charge ou si elle echoue.
            vue.visibleProperty().bind(image.progressProperty().isEqualTo(1).and(image.errorProperty().not()));
            getChildren().add(vue);
        }
    }

    /**
     * Variante pour les listes : la teinte suit l'identifiant stable de la
     * personne, pas son seul nom. Deux homonymes ne partagent donc pas la
     * meme couleur.
     */
    public Avatar(String nom, Taille taille, String photo, int identifiant) {
        this(nom, taille, photo);
        getStyleClass().removeIf(classe -> classe.startsWith("avatar--teinte-"));
        getStyleClass().add("avatar--teinte-" + Math.floorMod(identifiant, NOMBRE_TEINTES));
    }

    public static Avatar de(Personne p, Taille taille) {
        return new Avatar(p.nom(), taille, p.photo(), p.id());
    }

    public Avatar avecInfobulle(String texte) {
        Tooltip t = new Tooltip(texte);
        t.setShowDelay(Duration.millis(250));
        Tooltip.install(this, t);
        return this;
    }

    /** Vrai si aucune photo personnelle n'est renseignee. */
    public static boolean estPhotoAbsente(String photo) {
        return photo == null || photo.isBlank();
    }

    /** Indice de palette stable pour les avatars sans photo. */
    private static int teinte(String nom) {
        String cle = nom == null ? "" : nom.trim().toLowerCase(Locale.ROOT);
        return Math.floorMod(cle.hashCode(), NOMBRE_TEINTES);
    }

    private static Image charger(String photo, double taille) {
        // Sans photo, on garde les initiales, toujours propres a la personne.
        if (estPhotoAbsente(photo)) {
            return null;
        }
        String url;
        if (photo.startsWith("http://") || photo.startsWith("https://") || photo.startsWith("file:")) {
            url = photo;
        } else {
            File fichier = new File(photo);
            if (!fichier.isFile()) {
                // Repli sur la ressource embarquee : le chemin de la base est
                // relatif au repertoire de travail, absent si l'application
                // n'est pas lancee depuis la racine du projet.
                url = ressourceEmbarquee(photo);
                if (url == null) {
                    return null;
                }
            } else {
                url = fichier.toURI().toString();
            }
        }
        // Chargement en arriere-plan : une photo lente ne gele pas la liste.
        return new Image(url, taille * 2, taille * 2, true, true, true);
    }

    private static String ressourceEmbarquee(String photo) {
        java.net.URL url = Avatar.class.getResource("/" + photo.replace(File.separatorChar, '/'));
        return url == null ? null : url.toExternalForm();
    }
}
