
package com.sallesport.app;

import java.net.URL;

import com.sallesport.payment.PaiementDemoServeur;
import com.sallesport.payment.paydunya.PayDunyaReconciliationService;
import com.sallesport.ui.theme.ThemeManager;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.text.Font;
import javafx.stage.Stage;

public class MainApp extends Application {

    @Override
    public void start(Stage primaryStage) throws Exception {

        try {
            chargerPolices();

            URL fxmlUrl = getClass().getResource("/fxml/login.fxml");

            if (fxmlUrl == null) {
                throw new IllegalStateException(
                    "Le fichier /fxml/login.fxml est introuvable."
                );
            }

            FXMLLoader loader = new FXMLLoader(fxmlUrl);
            Parent root = loader.load();

            Scene scene = new Scene(root);

            ThemeManager.appliquer(scene);

            primaryStage.setTitle("GymFit - Connexion");
            primaryStage.setScene(scene);

            primaryStage.setResizable(true);
            primaryStage.centerOnScreen();
            primaryStage.show();

            PayDunyaReconciliationService.lancerAuDemarrage();

} catch (Exception e) {
    e.printStackTrace();

    Alert alert = new Alert(Alert.AlertType.ERROR);
    alert.setTitle("Erreur de démarrage");
    alert.setHeaderText("Impossible de charger GymFit");

    String message = e.getMessage();

    if (message == null || message.isBlank()) {
        message = e.getClass().getSimpleName();
    }

    alert.setContentText(
        message + "\n\nConsulte la console pour plus de détails."
    );

    alert.showAndWait();
    }
    }

    private static void chargerPolices() {
        String[] polices = {
            "Montserrat-VariableFont_wght.ttf",
            "Montserrat-Italic-VariableFont_wght.ttf"
        };

        for (String nom : polices) {
            URL ressource = MainApp.class.getResource("/font/Montserrat/" + nom);
            if (ressource == null) {
                throw new IllegalStateException("Police introuvable : " + nom);
            }

            if (Font.loadFont(ressource.toExternalForm(), 12) == null) {
                throw new IllegalStateException("Police Montserrat invalide : " + nom);
            }
        }
    }

    @Override
    public void stop() {
        PaiementDemoServeur.arreter();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
