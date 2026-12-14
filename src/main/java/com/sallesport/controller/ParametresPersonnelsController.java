package com.sallesport.controller;

import java.net.URL;
import java.util.ResourceBundle;

import com.sallesport.security.PasswordChangeService;
import com.sallesport.shell.ShellController;
import com.sallesport.shell.VueGymFit;
import com.sallesport.ui.data.BoutonRetour;
import com.sallesport.ui.overlay.Toast;
import com.sallesport.ui.theme.ThemeManager;
import com.sallesport.ui.theme.ThemeMode;

import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.util.StringConverter;

public class ParametresPersonnelsController implements Initializable, VueGymFit {

    @FXML private BoutonRetour boutonRetour;
    @FXML private PasswordField champActuel;
    @FXML private PasswordField champNouveau;
    @FXML private PasswordField champConfirmation;
    @FXML private Button boutonChanger;
    @FXML private ComboBox<ThemeMode> choixTheme;
    @FXML private Label noteTheme;

    private final PasswordChangeService passwordChangeService = new PasswordChangeService();

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        choixTheme.getItems().setAll(ThemeMode.values());
        choixTheme.setConverter(new StringConverter<>() {
            @Override
            public String toString(ThemeMode mode) {
                if (mode == null) {
                    return "";
                }
                return mode == ThemeMode.SOMBRE ? "Sombre" : "Clair";
            }

            @Override
            public ThemeMode fromString(String texte) {
                return ThemeMode.depuisCle(texte);
            }
        });
        choixTheme.setValue(ThemeManager.getModeActif());
        noteTheme.setText("Le thème s'applique immédiatement à cette session. "
                + "Il n'est pas encore conservé après la déconnexion.");
    }

    @Override
    public void setShell(ShellController shell) {
        if (boutonRetour != null) {
            boutonRetour.setShell(shell);
        }
    }

    @Override
    public void setNavigationKey(String cle) {}

    @FXML
    private void onChangerMotDePasse() {
        String actuel = valeur(champActuel);
        String nouveau = valeur(champNouveau);
        String confirmation = valeur(champConfirmation);

        if (actuel.isEmpty() || nouveau.isEmpty() || confirmation.isEmpty()) {
            Toast.erreur(boutonChanger, "Renseignez les trois champs du mot de passe.");
            return;
        }

        definirSaisieMotDePasseDesactivee(true);
        Task<Void> tache = new Task<>() {
            @Override
            protected Void call() {
                passwordChangeService.changer(actuel, nouveau, confirmation);
                return null;
            }
        };
        tache.setOnSucceeded(e -> {
            champActuel.clear();
            champNouveau.clear();
            champConfirmation.clear();
            definirSaisieMotDePasseDesactivee(false);
            Toast.succes(boutonChanger, "Mot de passe modifié.");
        });
        tache.setOnFailed(e -> {
            definirSaisieMotDePasseDesactivee(false);
            Toast.erreur(boutonChanger, messageDe(tache.getException()));
        });
        Thread fil = new Thread(tache, "changement-mot-de-passe");
        fil.setDaemon(true);
        fil.start();
    }

    private void definirSaisieMotDePasseDesactivee(boolean desactivee) {
        champActuel.setDisable(desactivee);
        champNouveau.setDisable(desactivee);
        champConfirmation.setDisable(desactivee);
        boutonChanger.setDisable(desactivee);
    }

    @FXML
    private void onChangerTheme() {
        ThemeMode mode = choixTheme.getValue();
        if (mode == null || choixTheme.getScene() == null) {
            return;
        }
        ThemeManager.appliquer(choixTheme.getScene(), mode);
        Toast.info(choixTheme, "Thème « " + (mode == ThemeMode.SOMBRE ? "Sombre" : "Clair")
                + " » appliqué à cette session.");
    }

    private static String valeur(PasswordField champ) {
        return champ.getText() == null ? "" : champ.getText();
    }

    private static String messageDe(Throwable cause) {
        if (cause == null) {
            return "Le mot de passe n'a pas pu être modifié.";
        }
        return cause.getMessage() == null ? cause.getClass().getSimpleName() : cause.getMessage();
    }
}
