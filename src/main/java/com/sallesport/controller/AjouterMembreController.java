package com.sallesport.controller;

import java.net.URL;
import java.time.LocalDate;
import java.util.List;
import java.util.ResourceBundle;

import com.sallesport.dao.MembreDAO;
import com.sallesport.dao.MembreCompteService;
import com.sallesport.model.Membre;
import com.sallesport.model.ObjectifAdherent;
import com.sallesport.shell.ShellController;
import com.sallesport.shell.VueAvecSaisie;
import com.sallesport.shell.VueGymFit;
import com.sallesport.shell.VueParametre;
import com.sallesport.ui.form.BarreActions;
import com.sallesport.ui.form.Champ;
import com.sallesport.ui.form.ChoixUnique;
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
import javafx.scene.control.DateCell;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;

public class AjouterMembreController implements Initializable, VueGymFit, VueParametre, VueAvecSaisie {

    @FXML private Label labelTitre;
    @FXML private Label labelDescription;
    @FXML private Formulaire formulaire;
    @FXML private BarreActions barreActions;
    @FXML private Button boutonEnregistrer;
    @FXML private Champ champNom;
    @FXML private Champ champPrenom;
    @FXML private Champ champSexe;
    @FXML private Champ champNaissance;
    @FXML private Champ champTelephone;
    @FXML private Champ champEmail;
    @FXML private Champ champObjectif;
    @FXML private Champ champPoids;
    @FXML private Champ champTaille;
    @FXML private TextField saisieNom;
    @FXML private TextField saisiePrenom;
    @FXML private ChoixUnique<String> choixSexe;
    @FXML private DatePicker saisieNaissance;
    @FXML private TextField saisieTelephone;
    @FXML private TextField saisieEmail;
    @FXML private TextField saisieAdresse;
    @FXML private ComboBox<String> comboObjectif;
    @FXML private TextField saisiePoids;
    @FXML private TextField saisieTaille;
    @FXML private TextField saisieNumero;

    private final MembreDAO membreDAO = new MembreDAO();
    private final MembreCompteService membreCompteService = new MembreCompteService();
    private String numeroGenere;

    private Membre membreEnCoursDeModification;

    private ShellController shell;

    @Override
    public void setShell(ShellController shell) {
        this.shell = shell;
    }

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        choixSexe.setOptions(List.of("M", "F"), code -> "M".equals(code) ? "Homme" : "Femme");
        comboObjectif.getItems().setAll(
                "", "PRISE_DE_MASSE", "PERTE_DE_POIDS", "REMISE_EN_FORME", "ENDURANCE", "TONIFICATION");
        Selects.configurer(comboObjectif, code -> {
            if (code == null || code.isBlank()) {
                return "— Aucun —";
            }
            ObjectifAdherent o = ObjectifAdherent.depuis(code);
            return o == null ? code : o.getLibelle();
        });
        comboObjectif.setValue("");

        Selects.configurer(saisieNaissance);
        saisieNaissance.setPromptText("jj/mm/aaaa");

        saisieNaissance.setDayCellFactory(v -> new DateCell() {
            @Override
            public void updateItem(LocalDate jour, boolean vide) {
                super.updateItem(jour, vide);
                setDisable(vide || jour == null || jour.isAfter(LocalDate.now()));
            }
        });

        champNom.setRegle(() -> Regles.premiere(
                Regles.requis(saisieNom.getText(), "Indiquez le nom de l'adhérent."),
                Regles.longueurMax(saisieNom.getText(), 60)));
        champPrenom.setRegle(() -> Regles.premiere(
                Regles.requis(saisiePrenom.getText(), "Indiquez le prénom de l'adhérent."),
                Regles.longueurMax(saisiePrenom.getText(), 60)));
        champSexe.setRegle(() -> Regles.requis(choixSexe.getValeur(), "Choisissez Homme ou Femme."));
        champNaissance.setRegle(() -> Regles.dateNaissance(saisieNaissance.getValue(), LocalDate.now()));
        champTelephone.setRegle(() -> Regles.premiere(
                Regles.requis(saisieTelephone.getText(), "Indiquez un numéro pour joindre l'adhérent."),
                Regles.telephone(saisieTelephone.getText())));
        champEmail.setRegle(() -> Regles.email(saisieEmail.getText()));
        champPoids.setRegle(() -> validerDecimal(saisiePoids.getText(), "poids", 20, 400));
        champTaille.setRegle(() -> validerDecimal(saisieTaille.getText(), "taille", 50, 280));

        numeroGenere = genererNumero();
        saisieNumero.setText(numeroGenere);

        barreActions.suivre(formulaire.modifieProperty());
        formulaire.marquerPropre();
    }

    private String genererNumero() {
        return membreDAO.prochainNumeroMembre();
    }

    @Override
    public void setDonnee(Object donnee) {
        if (donnee instanceof Membre membre) {
            preparerModification(membre);
        }
    }

    public void preparerModification(Membre membre) {
        this.membreEnCoursDeModification = membre;

        labelTitre.setText("Modifier l'adhérent");
        labelDescription.setText(Formats.nomComplet(membre.getPrenom(), membre.getNom())
                + " · " + membre.getNumeroMembre());
        boutonEnregistrer.setText("Enregistrer les modifications");

        saisieNumero.setText(membre.getNumeroMembre());
        saisieNom.setText(membre.getNom());
        saisiePrenom.setText(membre.getPrenom());
        choixSexe.setValeur(membre.getSexe());
        saisieNaissance.setValue(membre.getDateNaissance());
        saisieTelephone.setText(membre.getTelephone());
        saisieEmail.setText(membre.getEmail());
        saisieAdresse.setText(membre.getAdresse());
        comboObjectif.setValue(membre.getObjectif() == null || membre.getObjectif().isBlank() ? "" : membre.getObjectif());
        saisiePoids.setText(membre.getPoids() == null ? "" : formaterDecimal(membre.getPoids()));
        saisieTaille.setText(membre.getTaille() == null ? "" : formaterDecimal(membre.getTaille()));

        // Le pre-remplissage n'est pas une saisie : rien a valider, rien a perdre.
        formulaire.reinitialiserValidation();
        formulaire.marquerPropre();
    }

    @FXML
    private void onEnregistrer(ActionEvent event) {
        boolean ajout = membreEnCoursDeModification == null;
        Membre membre = lireFormulaire();

        formulaire.soumettre(boutonEnregistrer, "Enregistrement…",
                () -> membreCompteService.enregistrer(membre, ajout),
                identifiants -> {
                    formulaire.marquerPropre();
                    if (identifiants != null) {
                        afficherIdentifiants(identifiants);
                    } else {
                        Toast.succes(boutonEnregistrer, ajout
                                ? "Adhérent " + Formats.nomComplet(membre.getPrenom(), membre.getNom()) + " créé."
                                : "Modifications enregistrées.");
                    }
                    if (shell != null) {
                        shell.retour(membre.getNumeroMembre());
                    }
                },
                erreur -> formulaire.afficherErreur("Impossible d'enregistrer l'adhérent",
                        erreur.getMessage() == null || erreur.getMessage().isBlank()
                                ? "La fiche n'a pas été enregistrée. Vérifiez la base de données et réessayez."
                                : erreur.getMessage()));
    }

    private void afficherIdentifiants(MembreCompteService.IdentifiantsTemporaires identifiants) {
        TextField identifiant = new TextField(identifiants.identifiant());
        identifiant.setEditable(false);
        identifiant.getStyleClass().add("champ");
        TextField motDePasse = new TextField(identifiants.motDePasse());
        motDePasse.setEditable(false);
        motDePasse.getStyleClass().add("champ");
        VBox contenu = new VBox(8,
                new Label("Identifiant"),
                identifiant,
                new Label("Mot de passe temporaire"),
                motDePasse);
        Dialogue.demander(boutonEnregistrer, "Accès adhérent créé",
                "Communiquez ces identifiants à l'adhérent. Le mot de passe devra être changé dès sa première connexion.",
                contenu, () -> null, "Fermer");
    }

    private Membre lireFormulaire() {
        Membre m = membreEnCoursDeModification != null ? membreEnCoursDeModification : new Membre();
        if (membreEnCoursDeModification == null) {
            m.setNumeroMembre(numeroGenere);
            m.setStatut("ACTIF");
        }
        m.setNom(texte(saisieNom));
        m.setPrenom(texte(saisiePrenom));
        m.setSexe(choixSexe.getValeur());
        m.setDateNaissance(saisieNaissance.getValue());
        m.setTelephone(Regles.normaliserTelephone(texte(saisieTelephone)));
        m.setEmail(texte(saisieEmail));
        m.setAdresse(texte(saisieAdresse));
        String objectif = comboObjectif.getValue();
        m.setObjectif(objectif == null || objectif.isBlank() ? null : objectif);
        m.setPoids(lireDecimal(saisiePoids.getText()));
        m.setTaille(lireDecimal(saisieTaille.getText()));
        return m;
    }

    private static String texte(TextField champ) {
        return champ.getText() == null ? "" : champ.getText().trim();
    }

    private static String validerDecimal(String valeur, String libelle, double min, double max) {
        String v = valeur == null ? "" : valeur.trim().replace(',', '.');
        if (v.isEmpty()) {
            return null;
        }
        try {
            double n = Double.parseDouble(v);
            if (n < min || n > max) {
                return "La " + libelle + " doit être comprise entre " + min + " et " + max + ".";
            }
            return null;
        } catch (NumberFormatException e) {
            return "Saisissez une " + libelle + " valide (nombre).";
        }
    }

    private static Double lireDecimal(String valeur) {
        String v = valeur == null ? "" : valeur.trim().replace(',', '.');
        if (v.isEmpty()) {
            return null;
        }
        try {
            return Double.parseDouble(v);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String formaterDecimal(Double valeur) {
        if (valeur == null) {
            return "";
        }
        if (valeur == Math.rint(valeur)) {
            return String.valueOf(valeur.longValue());
        }
        return String.format(java.util.Locale.ROOT, "%.2f", valeur).replaceAll("0+$", "").replaceAll("\\.$", "");
    }

    @FXML
    private void onAnnuler(ActionEvent event) {
        if (aDesModificationsNonEnregistrees() && !Dialogue.confirmer(boutonEnregistrer, Dialogue.Ton.DANGER,
                "Quitter sans enregistrer ?",
                "Les informations saisies pour cet adhérent seront perdues.",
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
