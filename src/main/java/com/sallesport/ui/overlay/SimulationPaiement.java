package com.sallesport.ui.overlay;

import org.kordamp.ikonli.javafx.FontIcon;

import com.sallesport.payment.OperateurPaiement;
import com.sallesport.ui.format.Formats;
import com.sallesport.ui.theme.ThemeManager;

import javafx.animation.FadeTransition;
import javafx.animation.ParallelTransition;
import javafx.animation.PauseTransition;
import javafx.animation.ScaleTransition;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.stage.Window;
import javafx.util.Duration;

public final class SimulationPaiement {

    private static final Duration OUVERTURE = Duration.millis(160);
    private static final Duration TRAITEMENT = Duration.millis(1200);

    private SimulationPaiement() {
    }

    public static boolean confirmer(Node source, OperateurPaiement operateur, long montant,
                                    String membre, String reference) {
        if (source == null || source.getScene() == null) {
            return false;
        }
        Window proprietaire = source.getScene().getWindow();
        Scene sceneProprietaire = source.getScene();
        boolean[] confirme = {false};

        Stage stage = new Stage(StageStyle.TRANSPARENT);

        VBox carte = new VBox();
        carte.getStyleClass().add("dialogue");
        carte.setMaxSize(480, VBox.USE_PREF_SIZE);
        carte.setPrefWidth(420);

        construireConfirmation(stage, carte, operateur, montant, membre, reference, confirme);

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
        return confirme[0];
    }

    private static void construireConfirmation(Stage stage, VBox carte, OperateurPaiement operateur,
                                               long montant, String membre, String reference,
                                               boolean[] confirme) {
        String libelle = operateur == null ? "Paiement en ligne" : operateur.libelle();

        FontIcon icone = new FontIcon("fa-mobile");
        icone.getStyleClass().add("dialogue__icone");
        StackPane pave = new StackPane(icone);
        pave.getStyleClass().add("dialogue__pave");
        Label titre = new Label(libelle);
        titre.getStyleClass().add("dialogue__titre");
        Label sousTitre = new Label("Confirmation du paiement — aucun débit réel");
        sousTitre.getStyleClass().add("t-petit");
        VBox textes = new VBox(2, titre, sousTitre);
        HBox entete = new HBox(12, pave, textes);
        entete.getStyleClass().add("dialogue__entete");

        Label montantLabel = new Label(Formats.montant(montant));
        montantLabel.setStyle("-fx-font-size: 26px; -fx-font-weight: bold;");

        VBox resume = new VBox(6, ligne("Adhérent", membre), ligne("Référence", reference));
        resume.getStyleClass().add("dialogue__resume");

        Label statut = new Label();
        statut.getStyleClass().add("dialogue__texte");
        statut.setWrapText(true);
        statut.setVisible(false);
        statut.setManaged(false);

        Label question = new Label("Le client a réglé sur son téléphone. "
                + "Confirmez-vous avoir reçu ce paiement ?");
        question.getStyleClass().add("dialogue__texte");
        question.setWrapText(true);

        Button annuler = new Button("Annuler");
        annuler.getStyleClass().addAll("btn", "btn--secondaire");
        annuler.setCancelButton(true);
        annuler.setOnAction(e -> stage.close());

        Button valider = new Button("Confirmer le paiement reçu");
        valider.getStyleClass().addAll("btn", "btn--primaire");
        valider.setDefaultButton(true);
        valider.setOnAction(e -> {
            valider.setDisable(true);
            annuler.setDisable(true);
            statut.setText("Vérification du paiement…");
            statut.setVisible(true);
            statut.setManaged(true);
            PauseTransition attente = new PauseTransition(TRAITEMENT);
            attente.setOnFinished(ev -> {
                confirme[0] = true;
                construireSucces(stage, carte, membre, montant);
            });
            attente.play();
        });

        HBox actions = new HBox(12, annuler, valider);
        actions.getStyleClass().add("dialogue__actions");

        VBox contenu = new VBox(entete, montantLabel, resume, question, statut, actions);
        contenu.getStyleClass().add("dialogue__contenu");
        carte.getChildren().setAll(contenu);
        valider.requestFocus();
    }

    private static void construireSucces(Stage stage, VBox carte, String membre, long montant) {
        FontIcon icone = new FontIcon("fa-check-circle");
        icone.getStyleClass().add("dialogue__icone");
        StackPane pave = new StackPane(icone);
        pave.getStyleClass().add("dialogue__pave");
        Label titre = new Label("Membre payé");
        titre.getStyleClass().add("dialogue__titre");
        HBox entete = new HBox(12, pave, titre);
        entete.getStyleClass().add("dialogue__entete");

        String qui = membre == null || membre.isBlank() ? "L'adhérent" : membre;
        Label texte = new Label(qui + " a réglé " + Formats.montant(montant)
                + ". Enregistrez le règlement, puis affichez la facture.");
        texte.getStyleClass().add("dialogue__texte");
        texte.setWrapText(true);

        Button terminer = new Button("Terminer");
        terminer.getStyleClass().addAll("btn", "btn--primaire");
        terminer.setDefaultButton(true);
        terminer.setOnAction(e -> stage.close());
        HBox actions = new HBox(terminer);
        actions.getStyleClass().add("dialogue__actions");

        VBox contenu = new VBox(entete, texte, actions);
        contenu.getStyleClass().add("dialogue__contenu");
        carte.getChildren().setAll(contenu);
        terminer.requestFocus();
    }

    private static HBox ligne(String cle, String valeur) {
        Label gauche = new Label(cle);
        gauche.getStyleClass().add("dialogue__resume-titre");
        Label droite = new Label(valeur == null || valeur.isBlank() ? Formats.VIDE : valeur);
        droite.getStyleClass().add("t-petit");
        droite.setWrapText(true);
        Region pousse = new Region();
        HBox.setHgrow(pousse, Priority.ALWAYS);
        HBox ligne = new HBox(8, gauche, pousse, droite);
        ligne.setAlignment(Pos.CENTER_LEFT);
        return ligne;
    }
}
