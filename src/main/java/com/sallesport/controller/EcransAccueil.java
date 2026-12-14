package com.sallesport.controller;

import java.io.IOException;

import com.sallesport.ui.theme.ThemeManager;

import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Screen;
import javafx.stage.Stage;

final class EcransAccueil {

    private EcransAccueil() {
    }

    static <T> T afficher(Stage stage, String fxml, String titre, Class<T> typeControleur) {
        try {
            FXMLLoader loader = new FXMLLoader(EcransAccueil.class.getResource(fxml));
            Parent racine = loader.load();

            var ecran = Screen.getPrimary().getVisualBounds();
            double largeur = Math.min(racine.prefWidth(-1), ecran.getWidth() - 24);
            double hauteur = Math.min(racine.prefHeight(-1), ecran.getHeight() - 24);

            Scene scene = new Scene(racine, largeur, hauteur);
            ThemeManager.appliquer(scene);
            stage.setScene(scene);
            stage.setTitle(titre);
            stage.setMinWidth(Math.min(820, largeur));
            stage.setMinHeight(Math.min(560, hauteur));
            stage.setWidth(largeur);
            stage.setHeight(hauteur);
            stage.setResizable(true);
            stage.centerOnScreen();

            return typeControleur.cast(loader.getController());

        } catch (IOException e) {
            throw new IllegalStateException("Ecran " + fxml + " indisponible.", e);
        }
    }

    static LoginController afficherConnexion(Stage stage) {
        return afficher(stage, "/fxml/login.fxml", "GymFit - Connexion", LoginController.class);
    }

    static LoginController afficherConnexion(Stage stage, String identifiant) {
        LoginController controleur = afficherConnexion(stage);
        if (identifiant != null && !identifiant.isBlank()) {
            controleur.placerIdentifiant(identifiant);
        }
        return controleur;
    }

    static InscriptionController afficherInscription(Stage stage) {
        return afficher(stage, "/fxml/inscription.fxml", "GymFit - Inscription", InscriptionController.class);
    }
}
