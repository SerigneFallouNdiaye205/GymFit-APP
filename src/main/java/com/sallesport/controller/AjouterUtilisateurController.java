package com.sallesport.controller;

import java.net.URL;
import java.util.ResourceBundle;
import java.util.regex.Pattern;

import com.sallesport.dao.UtilisateurDAO;
import com.sallesport.security.PasswordService;
import com.sallesport.shell.ShellController;
import com.sallesport.shell.VueAvecSaisie;
import com.sallesport.shell.VueGymFit;
import com.sallesport.ui.form.BarreActions;
import com.sallesport.ui.form.Champ;
import com.sallesport.ui.form.ChampMotDePasse;
import com.sallesport.ui.form.Formulaire;
import com.sallesport.ui.form.Regles;
import com.sallesport.ui.form.Selects;
import com.sallesport.ui.overlay.Dialogue;
import com.sallesport.ui.overlay.Toast;

import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TextField;

public class AjouterUtilisateurController implements Initializable, VueGymFit, VueAvecSaisie {

    private static final Pattern IDENTIFIANT = Pattern.compile("^[A-Za-z0-9._-]{3,50}$");

    private static final String RECEPTIONNISTE = "RECEPTIONNISTE";

    @FXML private Formulaire formulaire;
    @FXML private BarreActions barreActions;
    @FXML private Button boutonEnregistrer;
    @FXML private Champ champIdentifiant;
    @FXML private Champ champRole;
    @FXML private Champ champMotDePasse;
    @FXML private Champ champConfirmation;
    @FXML private TextField saisieIdentifiant;
    @FXML private ComboBox<String> comboRole;
    @FXML private ChampMotDePasse saisieMotDePasse;
    @FXML private ChampMotDePasse saisieConfirmation;

    private final UtilisateurDAO utilisateurDAO = new UtilisateurDAO();

    private ShellController shell;

    @Override
    public void setShell(ShellController shell) {
        this.shell = shell;
    }

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        comboRole.getItems().setAll("RECEPTIONNISTE", "COACH", "ADMINISTRATEUR");
        Selects.configurer(comboRole, AjouterUtilisateurController::libelle);
        // Le cas frequent d'abord : la majorite des comptes crees par
        // l'administrateur sont des comptes d'accueil.
        comboRole.setValue(RECEPTIONNISTE);

        champIdentifiant.setRegle(() -> Regles.premiere(
                Regles.requis(saisieIdentifiant.getText(),
                        "Choisissez l'identifiant de connexion."),
                identifiantValide(saisieIdentifiant.getText())));
        champRole.setRegle(() -> Regles.requis(comboRole.getValue(),
                "Choisissez le rôle du compte."));
        champMotDePasse.setRegle(() -> Regles.premiere(
                Regles.requis(saisieMotDePasse.getTexte(),
                        "Choisissez un mot de passe."),
                motDePasseValide(saisieMotDePasse.getTexte())));
        champConfirmation.setRegle(() -> Regles.premiere(
                Regles.requis(saisieConfirmation.getTexte(),
                        "Retapez le mot de passe pour confirmer."),
                confirmationValidee()));

        barreActions.suivre(formulaire.modifieProperty());
        formulaire.marquerPropre();
    }

    private static String identifiantValide(String valeur) {
        return IDENTIFIANT.matcher(valeur.trim()).matches()
                ? null
                : "3 à 50 caractères : lettres, chiffres, point, tiret ou souligné.";
    }

    private static String motDePasseValide(String valeur) {
        return valeur.length() >= 6
                ? null
                : "Au moins 6 caractères pour un mot de passe sûr.";
    }

    private String confirmationValidee() {
        return saisieMotDePasse.getTexte().equals(saisieConfirmation.getTexte())
                ? null
                : "Les deux mots de passe ne sont pas identiques.";
    }

    private enum Refus {
        AUCUN, IDENTIFIANT_PRIS
    }

    @FXML
    private void onEnregistrer(ActionEvent event) {
        boolean valide = champIdentifiant.valider()
                && champRole.valider()
                && champMotDePasse.valider()
                && champConfirmation.valider();
        if (!valide) {
            for (Champ champ : new Champ[] {
                    champIdentifiant, champRole, champMotDePasse, champConfirmation }) {
                if (champ.estEnErreur()) {
                    champ.focaliser();
                    break;
                }
            }
            return;
        }

        String identifiant = saisieIdentifiant.getText().trim();
        String role = comboRole.getValue();
        String motDePasse = saisieMotDePasse.getTexte();
        // Le hachage part de cette couche : ni la tache, ni le DAO ne voient
        // le mot de passe en clair.
        String condensat = PasswordService.hacher(motDePasse);

        formulaire.soumettre(boutonEnregistrer, "Création du compte…",
                () -> {
                    if (utilisateurDAO.usernameExiste(identifiant)) {
                        return Refus.IDENTIFIANT_PRIS;
                    }
                    utilisateurDAO.creer(identifiant, condensat, role, "ACTIF");
                    return Refus.AUCUN;
                },
                refus -> {
                    if (refus == Refus.IDENTIFIANT_PRIS) {
                        champIdentifiant.afficherErreur("Cet identifiant est déjà utilisé.");
                        champIdentifiant.focaliser();
                        return;
                    }
                    formulaire.marquerPropre();
                    Toast.succes(boutonEnregistrer,
                            "Compte " + identifiant + " créé (" + libelle(role) + ").");
                    if (shell != null) {
                        shell.retour();
                    }
                },
                erreur -> formulaire.afficherErreur("Impossible de créer le compte",
                        "La base de données ne répond pas. Vos informations sont conservées : "
                                + "réessayez dans un instant."));
    }

    @FXML
    private void onAnnuler(ActionEvent event) {
        if (aDesModificationsNonEnregistrees() && !Dialogue.confirmer(boutonEnregistrer, Dialogue.Ton.DANGER,
                "Quitter sans enregistrer ?",
                "Le compte en cours de saisie ne sera pas créé.",
                "Quitter sans enregistrer", "Continuer la saisie")) {
            return;
        }
        formulaire.marquerPropre();
        if (shell != null) {
            shell.retour();
        }
    }

    @Override
    public boolean aDesModificationsNonEnregistrees() {
        return formulaire.isModifie() && !formulaire.isEnCours();
    }

    /** "RECEPTIONNISTE" -> "Réceptionniste". */
    private static String libelle(String code) {
        return switch (code == null ? "" : code) {
            case "RECEPTIONNISTE" -> "Réceptionniste";
            case "COACH" -> "Coach";
            case "ADMINISTRATEUR" -> "Administrateur";
            default -> code;
        };
    }
}
