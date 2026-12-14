package com.sallesport.controller;

import java.net.URL;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.ResourceBundle;
import java.util.function.Function;
import com.sallesport.dao.CoachDAO;
import com.sallesport.dao.CoachCompteService;
import com.sallesport.model.Coach;
import com.sallesport.model.SpecialiteCoach;
import com.sallesport.security.AuthorizationService;
import com.sallesport.shell.ShellController;
import com.sallesport.shell.VueAvecSaisie;
import com.sallesport.shell.VueGymFit;
import com.sallesport.shell.VueParametre;
import com.sallesport.shared.enums.Permission;
import com.sallesport.ui.data.Statuts;
import com.sallesport.ui.form.BarreActions;
import com.sallesport.ui.form.Champ;
import com.sallesport.ui.form.ChampMontant;
import com.sallesport.ui.form.Formulaire;
import com.sallesport.ui.form.Regles;
import com.sallesport.ui.form.Selects;
import com.sallesport.ui.format.Formats;
import com.sallesport.ui.overlay.Dialogue;
import com.sallesport.ui.overlay.Toast;

import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;

public class AjouterCoachController implements Initializable, VueGymFit, VueAvecSaisie, VueParametre {

    private static final long SALAIRE_MAX = 10_000_000;

    private static final String DISPONIBLE = "DISPONIBLE";

    private static final List<String> SPECIALITES_DEPART = Arrays.stream(SpecialiteCoach.values())
            .map(SpecialiteCoach::libelle)
            .toList();

    /** Deux modes d'ouverture : nouvelle fiche, ou correction d'un coach existant. */
    public enum Mode {
        NOUVEAU, MODIFIER
    }

    /** Charge utile de l'ecran quand il est ouvert pour un coach precis. */
    public record Donnee(Mode mode, Coach coach) {
    }

    private record ResultatEnregistrement(
            boolean succes,
            CoachCompteService.IdentifiantsTemporaires identifiants
    ) {
    }

    @FXML private Formulaire formulaire;
    @FXML private BarreActions barreActions;
    @FXML private Button boutonEnregistrer;
    @FXML private Label labelTitre;
    @FXML private Label labelDescription;

    @FXML private Champ champNom;
    @FXML private Champ champPrenom;
    @FXML private Champ champTelephone;
    @FXML private Champ champEmail;
    @FXML private Champ champSpecialite;
    @FXML private Champ champDisponibilite;
    @FXML private Champ champSalaire;

    @FXML private TextField saisieNom;
    @FXML private TextField saisiePrenom;
    @FXML private TextField saisieTelephone;
    @FXML private TextField saisieEmail;
    @FXML private ComboBox<String> comboSpecialite;
    @FXML private ComboBox<String> comboDisponibilite;
    @FXML private ChampMontant saisieSalaire;

    private final CoachDAO coachDAO = new CoachDAO();
    private final CoachCompteService coachCompteService = new CoachCompteService();

    private ShellController shell;
    private Mode mode = Mode.NOUVEAU;
    private Coach existant;

    @Override
    public void setShell(ShellController shell) {
        this.shell = shell;
    }

    /** Pre-remplissage en mode modification : la fiche rechargee garde son identifiant. */
    @Override
    public void setDonnee(Object donnee) {
        if (donnee instanceof Donnee demande && demande.coach() != null) {
            mode = Mode.MODIFIER;
            existant = demande.coach();
            prefiller(existant);
        }
    }

    private void prefiller(Coach coach) {
        labelTitre.setText("Modifier le coach");
        labelDescription.setText("Corrigez la fiche du coach : identité, contact, spécialité, disponibilité "
                + "et rémunération.");
        boutonEnregistrer.setText("Enregistrer les modifications");

        saisieNom.setText(nvl(coach.getNom()));
        saisiePrenom.setText(nvl(coach.getPrenom()));
        saisieTelephone.setText(nvl(coach.getTelephone()));
        saisieEmail.setText(nvl(coach.getEmail()));

        String specialite = coach.getSpecialite();
        if (specialite != null && !specialite.isBlank()
                && comboSpecialite.getItems().stream().noneMatch(s -> s.equalsIgnoreCase(specialite))) {
            comboSpecialite.getItems().add(specialite);
        }
        comboSpecialite.setValue(specialite);

        comboDisponibilite.setValue(coach.getDisponibilite() == null
                || coach.getDisponibilite().isBlank() ? DISPONIBLE : coach.getDisponibilite());
        saisieSalaire.setMontant(Math.round(coach.getSalaire()));

        formulaire.reinitialiserValidation();
        formulaire.marquerPropre();
    }

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        labelDescription.setText(AuthorizationService.estAutorise(Permission.COACH_ACCOUNT_LINK)
                ? "La fiche et l'accès de connexion du coach seront créés ensemble."
                : "La création du compte de connexion associé est réservée à un administrateur.");

        // Specialites de depart enrichies de celles deja utilisees en base :
        // suggestion, pas liste fermee.
        comboSpecialite.setEditable(true);
        Selects.configurer(comboSpecialite, Function.identity());
        List<String> specialites = new ArrayList<>(SPECIALITES_DEPART);
        for (String specialite : coachDAO.listerSpecialites()) {
            if (specialites.stream().noneMatch(s -> s.equalsIgnoreCase(specialite))) {
                specialites.add(specialite);
            }
        }
        comboSpecialite.getItems().setAll(specialites);

        comboDisponibilite.getItems().setAll(DISPONIBLE, "INDISPONIBLE");
        Selects.configurer(comboDisponibilite, code -> Statuts.rendu(code).libelle());
        comboDisponibilite.setValue(DISPONIBLE);

        champNom.setRegle(() -> Regles.requis(saisieNom.getText(), "Indiquez le nom du coach."));
        champPrenom.setRegle(() -> Regles.requis(saisiePrenom.getText(), "Indiquez le prénom du coach."));
        champTelephone.setRegle(() -> Regles.premiere(
                Regles.requis(saisieTelephone.getText(), "Indiquez un numéro pour joindre le coach."),
                Regles.telephone(saisieTelephone.getText())));
        champEmail.setRegle(() -> Regles.email(saisieEmail.getText()));
        champSpecialite.setRegle(() -> Regles.requis(specialiteChoisie(),
                "Indiquez la spécialité encadrée."));
        champDisponibilite.setRegle(() -> Regles.requis(comboDisponibilite.getValue(),
                "Indiquez la disponibilité du coach."));
        champSalaire.setRegle(() -> Regles.montant(saisieSalaire.getMontant(), 0, SALAIRE_MAX));

        barreActions.suivre(formulaire.modifieProperty());
        formulaire.marquerPropre();
    }

    /**
     * La specialite retenue : le texte saisi dans l'editeur (nouvelle
     * specialite), ou l'option choisie dans la liste (specialite connue).
     *
     * <p>On lit l'editeur en premier : un ComboBox modifiable accepte une
     * saisie libre dont la valeur reste {@code null}, et perdre ce que
     * l'utilisateur vient de taper serait la pire des surprises.
     */
    private String specialiteChoisie() {
        TextField editeur = comboSpecialite.getEditor();
        String tape = editeur == null ? null : editeur.getText();
        if (tape != null && !tape.isBlank()) {
            return tape.trim();
        }
        String choisie = comboSpecialite.getValue();
        return choisie == null || choisie.isBlank() ? null : choisie.trim();
    }

    private static String nvl(String valeur) {
        return valeur == null ? "" : valeur;
    }

    @FXML
    private void onEnregistrer(ActionEvent event) {
        boolean valide = champNom.valider()
                && champPrenom.valider()
                && champTelephone.valider()
                && champEmail.valider()
                && champSpecialite.valider()
                && champDisponibilite.valider()
                && champSalaire.valider();
        if (!valide) {
            for (Champ champ : new Champ[] {
                    champNom, champPrenom, champTelephone, champEmail,
                    champSpecialite, champDisponibilite, champSalaire }) {
                if (champ.estEnErreur()) {
                    champ.focaliser();
                    break;
                }
            }
            return;
        }

        Coach coach = mode == Mode.MODIFIER && existant != null ? existant : new Coach();
        coach.setNom(saisieNom.getText().trim());
        coach.setPrenom(saisiePrenom.getText().trim());
        coach.setTelephone(Regles.normaliserTelephone(saisieTelephone.getText()));
        String email = saisieEmail.getText() == null ? "" : saisieEmail.getText().trim();
        coach.setEmail(email.isBlank() ? null : email);
        coach.setSpecialite(specialiteChoisie());
        coach.setDisponibilite(comboDisponibilite.getValue() == null ? DISPONIBLE : comboDisponibilite.getValue());
        Long salaire = saisieSalaire.getMontant();
        coach.setSalaire(salaire == null ? 0 : salaire);

        boolean modification = mode == Mode.MODIFIER;
        boolean creationAvecCompte = !modification
                && AuthorizationService.estAutorise(Permission.COACH_ACCOUNT_LINK);
        formulaire.soumettre(boutonEnregistrer, "Enregistrement…",
                () -> {
                    if (modification) {
                        return new ResultatEnregistrement(coachDAO.modifier(coach), null);
                    }
                    if (creationAvecCompte) {
                        return new ResultatEnregistrement(true, coachCompteService.enregistrer(coach));
                    }
                    return new ResultatEnregistrement(coachDAO.ajouter(coach), null);
                },
                resultat -> {
                    if (!resultat.succes()) {
                        formulaire.afficherErreur("Impossible d'enregistrer le coach",
                                "La base de données a refusé l'opération. "
                                        + "Vérifiez la spécialité et le téléphone, puis réessayez.");
                        return;
                    }
                    formulaire.marquerPropre();
                    if (resultat.identifiants() != null) {
                        afficherIdentifiants(resultat.identifiants());
                    } else {
                        Toast.succes(boutonEnregistrer, modification
                                ? "Fiche de " + Formats.nomComplet(coach.getPrenom(), coach.getNom())
                                        + " mise à jour."
                                : Formats.nomComplet(coach.getPrenom(), coach.getNom())
                                        + " a été ajouté. Un administrateur devra créer son compte de connexion.");
                    }
                    if (shell != null) {
                        shell.retour();
                    }
                },
                erreur -> formulaire.afficherErreur("Impossible d'enregistrer le coach",
                        "La base de données ne répond pas. Vos informations sont conservées : "
                                + "réessayez dans un instant."));
    }

    private void afficherIdentifiants(CoachCompteService.IdentifiantsTemporaires identifiants) {
        TextField identifiant = new TextField(identifiants.identifiant());
        identifiant.setEditable(false);
        identifiant.getStyleClass().add("champ");
        TextField motDePasse = new TextField(identifiants.motDePasse());
        motDePasse.setEditable(false);
        motDePasse.getStyleClass().add("champ");
        VBox contenu = new VBox(8,
                new Label("Identifiant de connexion"),
                identifiant,
                new Label("Mot de passe temporaire"),
                motDePasse);
        Dialogue.demander(boutonEnregistrer, "Accès coach créé",
                "Communiquez ces identifiants au coach. Il devra changer son mot de passe à sa première connexion.",
                contenu, () -> null, "Fermer");
    }

    @FXML
    private void onAnnuler(ActionEvent event) {
        if (aDesModificationsNonEnregistrees() && !Dialogue.confirmer(boutonEnregistrer, Dialogue.Ton.DANGER,
                "Quitter sans enregistrer ?",
                "La fiche du coach en cours de saisie ne sera pas enregistrée.",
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
}
