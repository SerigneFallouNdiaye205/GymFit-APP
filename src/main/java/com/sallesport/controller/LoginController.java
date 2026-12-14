
package com.sallesport.controller;

import java.io.IOException;
import java.net.URL;
import java.util.ResourceBundle;

import com.sallesport.database.DatabaseErrorMapper;
import com.sallesport.exception.AuthenticationException;
import com.sallesport.exception.DatabaseException;
import com.sallesport.security.AuthenticationService;
import com.sallesport.security.CurrentUser;
import com.sallesport.security.PasswordChangeService;
import com.sallesport.security.PasswordResetService;
import com.sallesport.security.SessionManager;
import com.sallesport.shell.AuditScene;
import com.sallesport.shell.ShellController;
import com.sallesport.ui.theme.ThemeManager;

import com.sallesport.ui.form.Champ;
import com.sallesport.ui.form.ChampMotDePasse;
import com.sallesport.ui.form.EtatBouton;
import com.sallesport.ui.form.Regles;
import com.sallesport.ui.overlay.BoutonsDialogue;
import com.sallesport.ui.overlay.Dialogue;
import com.sallesport.ui.overlay.Toast;

import de.jensd.fx.glyphs.fontawesome.FontAwesomeIconView;
import javafx.concurrent.Task;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.fxml.Initializable;

import javafx.geometry.Insets;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputControl;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;


public class LoginController implements Initializable {

    @FXML
    private TextField usernameField;
    @FXML
    private PasswordField passwordField;
    @FXML
    private TextField passwordVisibleField;
    @FXML
    private Button boutonVisibiliteMotDePasse;
    @FXML
    private FontAwesomeIconView iconeMasquerMotDePasse;
    @FXML
    private FontAwesomeIconView iconeAfficherMotDePasse;
    @FXML
    private Button loginButton;
    @FXML
    private Label errorLabel;

    private final AuthenticationService authenticationService =
            new AuthenticationService();

    private final PasswordResetService passwordResetService =
            new PasswordResetService();

    private final PasswordChangeService passwordChangeService =
            new PasswordChangeService();

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        passwordVisibleField.textProperty().bindBidirectional(passwordField.textProperty());

        // Le bouton de connexion devient le bouton par defaut.
        if (loginButton != null) {
            loginButton.setDefaultButton(true);
        }

        // Masquer le message d'erreur au demarrage.
        if (errorLabel != null) {
            errorLabel.setVisible(false);
            errorLabel.setManaged(false);
        }

        // Effacer les erreurs lorsque l'utilisateur modifie
        // son nom d'utilisateur.
        usernameField.textProperty().addListener(
                (observable, ancienneValeur, nouvelleValeur) ->
                        masquerErreur()
        );

        // Effacer les erreurs lorsque l'utilisateur modifie
        // son mot de passe.
        passwordField.textProperty().addListener(
                (observable, ancienneValeur, nouvelleValeur) ->
                        masquerErreur()
        );
    }

    @FXML
    private void onConnexion() {

        if (loginButton.isDisabled()) {
            return;
        }

        // Recuperation des informations.
        String username = usernameField.getText().trim();
        String password = passwordField.getText();

        // Verification du nom d'utilisateur.
        if (username.isBlank()) {

            afficherErreur(
                    "Nom d'utilisateur obligatoire",
                    "Veuillez saisir votre nom d'utilisateur."
            );

            usernameField.requestFocus();
            return;
        }

        // Verification du mot de passe.
        if (password.isBlank()) {

            afficherErreur(
                    "Mot de passe obligatoire",
                    "Veuillez saisir votre mot de passe."
            );

            saisieMotDePasse().requestFocus();
            return;
        }

        masquerErreur();

        // Desactivation temporaire du bouton.
        Runnable restaurer = EtatBouton.enCours(
                loginButton,
                "Connexion..."
        );

        // Authentification dans un thread secondaire.
        Task<CurrentUser> tache = new Task<>() {

            @Override
            protected CurrentUser call() {

                return authenticationService.authentifier(
                        username,
                        password
                );
            }
        };

        tache.setOnSucceeded(e -> {

            restaurer.run();

            CurrentUser utilisateur = tache.getValue();
            if (utilisateur.changementMotDePasseRequis()) {
                if (!demanderChangementMotDePasse(password)) {
                    SessionManager.fermerSession();
                    passwordField.clear();
                    return;
                }
                utilisateur = new CurrentUser(utilisateur.id(), utilisateur.username(), utilisateur.role(),
                        utilisateur.nomAffiche(), utilisateur.numeroMembre(), false);
                SessionManager.ouvrirSession(utilisateur);
            }

            // Effacer le mot de passe.
            passwordField.clear();

            // Ouvrir l'espace utilisateur.
            ouvrirCoquille(utilisateur);
        });

        tache.setOnFailed(e -> {

            restaurer.run();

            Throwable cause = tache.getException();

            if (cause instanceof AuthenticationException refus) {

                String msg = refus.getMessage();

                boolean estEchecConnexion =
                        msg != null &&
                                msg.toLowerCase().contains("incorrect");

                afficherErreur(
                        msg,
                        estEchecConnexion
                                ? "Verifiez votre nom d'utilisateur et votre mot de passe, puis reessayez."
                                : ""
                );

                passwordField.clear();
                saisieMotDePasse().requestFocus();

            } else if (cause instanceof DatabaseException) {

                DatabaseErrorMapper.Message message =
                        DatabaseErrorMapper.traduire(cause);

                afficherErreur(message.titre(), message.detail());

            } else {

                afficherErreur(
                        "Connexion impossible",
                        "Une erreur inattendue est survenue. Reessayez."
                );
            }
        });


        // Demarrage du thread.
        Thread fil = new Thread(
                tache,
                "gymfit-authentification"
        );

        fil.setDaemon(true);
        fil.start();
    }

    private boolean demanderChangementMotDePasse(String temporaire) {
        ChampMotDePasse nouveau = new ChampMotDePasse();
        nouveau.setPromptText("Au moins 8 caractères et un chiffre");
        ChampMotDePasse confirmation = new ChampMotDePasse();
        confirmation.setPromptText("Retapez le nouveau mot de passe");
        Champ champNouveau = new Champ("Nouveau mot de passe", nouveau);
        Champ champConfirmation = new Champ("Confirmation", confirmation);
        champNouveau.setRegle(() -> Regles.premiere(
                Regles.requis(nouveau.getTexte(), "Choisissez un nouveau mot de passe."),
                motDePasseValide(nouveau.getTexte())));
        champConfirmation.setRegle(() -> Regles.premiere(
                Regles.requis(confirmation.getTexte(), "Retapez le nouveau mot de passe."),
                nouveau.getTexte().equals(confirmation.getTexte())
                        ? null : "Les deux mots de passe ne sont pas identiques."));

        Label erreur = new Label();
        erreur.getStyleClass().addAll("t-petit", "t-erreur");
        erreur.setWrapText(true);
        VBox contenu = new VBox(12, champNouveau, champConfirmation, erreur);
        contenu.setPadding(new Insets(16));

        Dialog<Boolean> dialog = new Dialog<>();
        dialog.setTitle("Sécurisez votre compte");
        dialog.setHeaderText(null);
        dialog.initOwner(usernameField.getScene().getWindow());
        dialog.getDialogPane().getStylesheets().addAll(usernameField.getScene().getStylesheets());
        ButtonType valider = new ButtonType("Changer le mot de passe", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(valider, ButtonType.CANCEL);
        dialog.getDialogPane().setPrefWidth(480);
        dialog.getDialogPane().setContent(contenu);
        BoutonsDialogue.habiller(dialog.getDialogPane(), valider);
        dialog.setResultConverter(bouton -> bouton == valider ? true : null);

        Button boutonValider = (Button) dialog.getDialogPane().lookupButton(valider);
        boutonValider.addEventFilter(ActionEvent.ACTION, event -> {
            if (!(champNouveau.valider() & champConfirmation.valider())) {
                event.consume();
                return;
            }

            String motDePasse = nouveau.getTexte();
            String motDePasseConfirme = confirmation.getTexte();
            boutonValider.setDisable(true);
            Task<Void> changement = new Task<>() {
                @Override
                protected Void call() {
                    passwordChangeService.changer(temporaire, motDePasse, motDePasseConfirme);
                    return null;
                }
            };
            changement.setOnSucceeded(e -> {
                dialog.setResult(true);
                dialog.close();
            });
            changement.setOnFailed(e -> {
                boutonValider.setDisable(false);
                Throwable cause = changement.getException();
                erreur.setText(cause != null && cause.getMessage() != null
                        ? cause.getMessage() : "Le mot de passe n'a pas pu être changé. Réessayez.");
            });
            Thread fil = new Thread(changement, "gymfit-premiere-connexion");
            fil.setDaemon(true);
            fil.start();
            event.consume();
        });

        return dialog.showAndWait().orElse(false);
    }

    @FXML
    private void onMotDePasseOublie() {

        masquerErreur();

        TextField saisieEmail = new TextField();

        Champ champEmail = new Champ(
                "Adresse email",
                saisieEmail
        );

        champEmail.setRequis(true);

        champEmail.setRegle(() -> Regles.premiere(

                Regles.requis(
                        saisieEmail.getText(),
                        "Saisissez l'adresse email de votre compte."
                ),

                Regles.email(saisieEmail.getText())
        ));


        boolean suite = Dialogue.demander(
                usernameField,
                "Mot de passe oublie ?",
                "Saisissez l'email de votre compte. Apres verification, vous pourrez definir un nouveau mot de passe.",
                champEmail,
                () -> champEmail.valider() ? null : "",
                "Continuer"
        );

        if (!suite) {
            return;
        }


        String email = saisieEmail.getText().trim();


        // Verification de l'existence du compte.
        if (!passwordResetService.compteRattache(email)) {

            afficherErreur(
                    "Mot de passe oublie ?",
                    "Aucun compte ne correspond a cet email. Verifiez la saisie. Les comptes d'equipe sont reinitialises par l'administrateur."
            );

            return;
        }


        ChampMotDePasse saisieNouveau =
                new ChampMotDePasse();

        saisieNouveau.setPromptText(
                "Nouveau mot de passe"
        );

        Champ champNouveau = new Champ(
                "Nouveau mot de passe",
                saisieNouveau
        );


        ChampMotDePasse saisieConfirmation =
                new ChampMotDePasse();

        saisieConfirmation.setPromptText(
                "Retapez le mot de passe"
        );

        Champ champConfirmation = new Champ(
                "Confirmation",
                saisieConfirmation
        );


        champNouveau.setRegle(() -> Regles.premiere(

                Regles.requis(
                        saisieNouveau.getTexte(),
                        "Choisissez un mot de passe."
                ),

                motDePasseValide(
                        saisieNouveau.getTexte()
                )
        ));


        champConfirmation.setRegle(() -> Regles.premiere(

                Regles.requis(
                        saisieConfirmation.getTexte(),
                        "Retapez le mot de passe pour confirmer."
                ),

                saisieNouveau.getTexte().equals(
                        saisieConfirmation.getTexte()
                )
                        ? null
                        : "Les deux mots de passe ne sont pas identiques."
        ));


        VBox contenu = new VBox(
                10,
                champNouveau,
                champConfirmation
        );


        boolean enregistre = Dialogue.demander(
                usernameField,
                "Nouveau mot de passe",
                "Definissez le nouveau mot de passe de votre compte membre.",
                contenu,
                () -> champNouveau.valider()
                        & champConfirmation.valider() ? null : "",
                "Enregistrer"
        );


        if (!enregistre) {
            return;
        }


        String motDePasse = saisieNouveau.getTexte();

        saisieNouveau.effacer();
        saisieConfirmation.effacer();

        Task<Void> tache = new Task<>() {

            @Override
            protected Void call() {

                passwordResetService.reinitialiser(
                        email,
                        motDePasse
                );

                return null;
            }
        };


        tache.setOnSucceeded(e -> {

            Toast.succes(
                    usernameField.getScene().getRoot(),
                    "Mot de passe modifie. Connectez-vous avec votre nouveau mot de passe."
            );

            passwordField.clear();
            saisieMotDePasse().requestFocus();
        });


        tache.setOnFailed(e -> {

            Throwable cause = tache.getException();

            afficherErreur(
                    "Modification impossible",
                    cause instanceof DatabaseException
                            ? "La base de donnees est injoignable. Reessayez plus tard."
                            : "Le mot de passe n'a pas pu etre modifie. Reessayez."
            );
        });


        Thread fil = new Thread(
                tache,
                "gymfit-reinitialisation"
        );

        fil.setDaemon(true);
        fil.start();
    }


    private static String motDePasseValide(String valeur) {

        return valeur.length() >= 8 && valeur.chars().anyMatch(Character::isDigit)
                ? null
                : "Utilisez au moins 8 caractères et un chiffre.";
    }

    private void afficherErreur(String titre, String detail) {

        String message = (detail == null || detail.isBlank())
                ? titre
                : titre + "\n" + detail;

        errorLabel.setText(message);
        errorLabel.setVisible(true);
        errorLabel.setManaged(true);
    }

    private void masquerErreur() {

        errorLabel.setText("");
        errorLabel.setVisible(false);
        errorLabel.setManaged(false);
    }

    private void ouvrirCoquille(CurrentUser utilisateur) {

        // Audit de l'ecran de connexion.
        if (System.getenv("GYMFIT_AUDIT") != null) {

            Parent ecranConnexion =
                    (Parent) usernameField.getScene().getRoot();

            ecranConnexion.applyCss();
            ecranConnexion.layout();

            AuditScene.auditer(
                    ecranConnexion,
                    "00-ecran-connexion"
            );
        }


        try {

            // Chargement de la coquille principale.
            FXMLLoader loader = new FXMLLoader(
                    getClass().getResource("/fxml/shell.fxml")
            );

            Parent racine = loader.load();

            ShellController coquille =
                    (ShellController) loader.getController();


            Stage stage = (Stage) usernameField
                    .getScene()
                    .getWindow();


            // Configuration de la deconnexion.
            coquille.setActionDeconnexion(
                    () -> revenirConnexion(stage)
            );


            // Transmission des informations utilisateur.
            coquille.setContexte(
                    utilisateur.role().name(),
                    utilisateur.username(),
                    utilisateur.nomAffiche()
            );


            // -------------------------------------------------
            // DIMENSIONS DE LA FENETRE
            // -------------------------------------------------

            var ecran = javafx.stage.Screen
                    .getPrimary()
                    .getVisualBounds();

            double largeur = Math.min(
                    1280,
                    ecran.getWidth() - 24
            );

            double hauteur = Math.min(
                    800,
                    ecran.getHeight() - 24
            );


            Scene scene = new Scene(
                    racine,
                    largeur,
                    hauteur
            );


            // Application du theme.
            ThemeManager.appliquer(scene);

            stage.setScene(scene);

            stage.setTitle(
                    "GymFit - " + coquille.getEspace()
            );

            stage.setWidth(largeur);
            stage.setHeight(hauteur);

            stage.setMinWidth(
                    Math.min(1024, largeur)
            );

            stage.setMinHeight(
                    Math.min(680, hauteur)
            );

            stage.setResizable(true);


            // Centrage de la fenetre.
            stage.setX(
                    ecran.getMinX()
                            + (ecran.getWidth() - largeur) / 2
            );

            stage.setY(
                    ecran.getMinY()
                            + (ecran.getHeight() - hauteur) / 2
            );


            stage.show();

            coquille.focaliserContenu();


            // Audit de la coquille.
            if (System.getenv("GYMFIT_AUDIT") != null) {

                racine.applyCss();
                racine.layout();

                AuditScene.auditer(
                        racine,
                        "01-coquille"
                );
            }


            System.out.println(
                    "Connexion reussie : "
                            + utilisateur.username()
                            + " ("
                            + utilisateur.role()
                            + ")"
            );


        } catch (IOException e) {

            e.printStackTrace();

            Alert alert = new Alert(
                    Alert.AlertType.ERROR
            );

            alert.setTitle("Erreur");

            alert.setHeaderText(
                    "Impossible d'ouvrir l'application"
            );

            alert.setContentText(
                    "Erreur dans l'ecran de l'application :\n"
                            + e.getMessage()
            );

            alert.showAndWait();
        }
    }

    @FXML
    private void onQuitter() {
        Stage stage = (Stage) usernameField.getScene().getWindow();
        stage.close();
    }

    private void revenirConnexion(Stage stage) {

        EcransAccueil.afficherConnexion(stage);
    }

    @FXML
    private void onBasculerVisibiliteMotDePasse() {
        boolean afficher = !passwordVisibleField.isVisible();
        TextInputControl saisieActuelle = saisieMotDePasse();
        int positionCurseur = saisieActuelle.getCaretPosition();

        passwordVisibleField.setVisible(afficher);
        passwordVisibleField.setManaged(afficher);
        passwordField.setVisible(!afficher);
        passwordField.setManaged(!afficher);
        iconeMasquerMotDePasse.setVisible(!afficher);
        iconeMasquerMotDePasse.setManaged(!afficher);
        iconeAfficherMotDePasse.setVisible(afficher);
        iconeAfficherMotDePasse.setManaged(afficher);

        boutonVisibiliteMotDePasse.setAccessibleText(
                afficher ? "Masquer le mot de passe" : "Afficher le mot de passe");
        TextInputControl saisie = saisieMotDePasse();
        saisie.requestFocus();
        saisie.positionCaret(positionCurseur);
    }

    private TextInputControl saisieMotDePasse() {
        return passwordVisibleField.isVisible() ? passwordVisibleField : passwordField;
    }

    @FXML
    private void onInscrire() {

        Stage stage = (Stage) usernameField
                .getScene()
                .getWindow();

        EcransAccueil.afficherInscription(stage);
    }

    void placerIdentifiant(String username) {

        usernameField.setText(username);
    }

}
