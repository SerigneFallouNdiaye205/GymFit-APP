package com.sallesport.controller;

import java.io.File;
import java.io.IOException;
import java.time.LocalDate;

import com.sallesport.dao.MembreDAO;
import com.sallesport.dao.MembreCompteService;
import com.sallesport.exception.DatabaseException;
import com.sallesport.model.Membre;
import com.sallesport.model.ObjectifAdherent;
import com.sallesport.ui.data.Avatar;
import com.sallesport.ui.form.Champ;
import com.sallesport.ui.form.ChampMotDePasse;
import com.sallesport.ui.form.ChoixUnique;
import com.sallesport.ui.form.EtatBouton;
import com.sallesport.ui.form.Regles;
import com.sallesport.ui.form.Selects;
import com.sallesport.ui.format.Formats;
import com.sallesport.ui.overlay.Toast;
import com.sallesport.util.PhotoMembre;

import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DateCell;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

public class InscriptionController {

    private final MembreDAO membreDAO = new MembreDAO();
    private final MembreCompteService membreCompteService = new MembreCompteService();

    private File photoChoisie;

    @FXML private Champ champNom;
    @FXML private Champ champPrenom;
    @FXML private Champ champEmail;
    @FXML private Champ champTelephone;
    @FXML private Champ champSexe;
    @FXML private Champ champNaissance;
    @FXML private Champ champAdresse;
    @FXML private Champ champPoids;
    @FXML private Champ champTaille;
    @FXML private Champ champMotDePasse;
    @FXML private Champ champConfirmation;
    @FXML private Champ champPhoto;
    @FXML private StackPane apercuPhoto;
    @FXML private Button boutonChoisirPhoto;
    @FXML private Button boutonRetirerPhoto;
    @FXML private TextField saisieNom;
    @FXML private TextField saisiePrenom;
    @FXML private TextField saisieEmail;
    @FXML private TextField saisieTelephone;
    @FXML private TextField saisieIdentifiant;
    @FXML private ChoixUnique<String> choixSexe;
    @FXML private DatePicker saisieNaissance;
    @FXML private TextField saisieAdresse;
    @FXML private ComboBox<String> comboObjectif;
    @FXML private TextField saisiePoids;
    @FXML private TextField saisieTaille;
    @FXML private ChampMotDePasse saisieMotDePasse;
    @FXML private ChampMotDePasse saisieConfirmation;
    @FXML private HBox blocErreur;
    @FXML private Label labelErreur;
    @FXML private Label labelErreurDetail;
    @FXML private Button boutonInscription;

    @FXML
    private void initialize() {
        choixSexe.setOptions(java.util.List.of("M", "F"),
                code -> "M".equals(code) ? "Homme" : "Femme");
        comboObjectif.getItems().setAll(
                "", "PRISE_DE_MASSE", "PERTE_DE_POIDS", "REMISE_EN_FORME",
                "ENDURANCE", "TONIFICATION");
        Selects.configurer(comboObjectif, code -> {
            if (code == null || code.isBlank()) return "— Aucun —";
            ObjectifAdherent objectif = ObjectifAdherent.depuis(code);
            return objectif == null ? code : objectif.getLibelle();
        });
        comboObjectif.setValue("");
        Selects.configurer(saisieNaissance);
        saisieNaissance.setDayCellFactory(v -> new DateCell() {
            @Override
            public void updateItem(LocalDate jour, boolean vide) {
                super.updateItem(jour, vide);
                setDisable(vide || jour == null || jour.isAfter(LocalDate.now()));
            }
        });

        champNom.setRegle(() -> Regles.requis(saisieNom.getText(),
                "Indiquez votre nom."));
        champPrenom.setRegle(() -> Regles.requis(saisiePrenom.getText(),
                "Indiquez votre prénom."));
        champEmail.setRegle(() -> Regles.premiere(
                Regles.requis(saisieEmail.getText(),
                        "Indiquez votre e-mail : c'est lui qui reçoit vos informations."),
                Regles.email(saisieEmail.getText())));
        champTelephone.setRegle(() -> Regles.premiere(
                Regles.requis(saisieTelephone.getText(),
                        "Indiquez un numéro pour vous joindre."),
                Regles.telephone(saisieTelephone.getText())));
        champSexe.setRegle(() -> Regles.requis(choixSexe.getValeur(),
                "Choisissez Homme ou Femme."));
        champNaissance.setRegle(() -> Regles.premiere(
                Regles.requis(saisieNaissance.getValue(), "Indiquez votre date de naissance."),
                Regles.dateNaissance(saisieNaissance.getValue(), LocalDate.now())));
        champAdresse.setRegle(() -> Regles.premiere(
                Regles.requis(saisieAdresse.getText(), "Indiquez votre adresse."),
                Regles.longueurMax(saisieAdresse.getText(), 120)));
        champPoids.setRegle(() -> validerDecimal(saisiePoids.getText(), "poids", 20, 400));
        champTaille.setRegle(() -> validerDecimal(saisieTaille.getText(), "taille", 50, 280));
        champMotDePasse.setRegle(() -> Regles.premiere(
                Regles.requis(saisieMotDePasse.getTexte(),
                        "Choisissez un mot de passe."),
                motDePasseValide(saisieMotDePasse.getTexte())));
        champConfirmation.setRegle(() -> Regles.premiere(
                Regles.requis(saisieConfirmation.getTexte(),
                        "Retapez le mot de passe pour confirmer."),
                confirmationValidee()));

        // Photo facultative : la regle ne juge que ce qui a ete effectivement
        // choisi. Sans photo, le champ est valide - l'initiale assure l'avatar.
        champPhoto.setRegle(() -> photoChoisie == null ? null : PhotoMembre.refus(photoChoisie));

        majApercu();
        // Les initiales de l'apercu suivent le nom saisi, comme partout ailleurs.
        saisieNom.textProperty().addListener((obs, ancien, texte) -> majApercu());
        saisiePrenom.textProperty().addListener((obs, ancien, texte) -> majApercu());
    }

    private void majApercu() {
        String nom = Formats.nomComplet(saisiePrenom.getText(), saisieNom.getText());
        String source = photoChoisie == null ? null : photoChoisie.toURI().toString();
        apercuPhoto.getChildren().setAll(new Avatar(nom, Avatar.Taille.TRES_GRAND, source));
        boutonRetirerPhoto.setVisible(photoChoisie != null);
        boutonRetirerPhoto.setManaged(photoChoisie != null);
    }

    @FXML
    private void onChoisirPhoto() {
        Stage stage = (Stage) saisieNom.getScene().getWindow();
        FileChooser choix = new FileChooser();
        choix.setTitle("Choisir une photo de profil");
        choix.getExtensionFilters().setAll(
                new FileChooser.ExtensionFilter("Images (JPG, PNG)", "*.jpg", "*.jpeg", "*.png"),
                new FileChooser.ExtensionFilter("Tous les fichiers", "*.*"));
        choix.setInitialDirectory(repertoirePhotos());
        File fichier = choix.showOpenDialog(stage);
        if (fichier == null) {
            return;
        }
        String refus = PhotoMembre.refus(fichier);
        if (refus != null) {
            champPhoto.afficherErreur(refus);
            champPhoto.focaliser();
            return;
        }
        photoChoisie = fichier;
        champPhoto.effacerErreur();
        champPhoto.valider();
        majApercu();
    }

    @FXML
    private void onRetirerPhoto() {
        photoChoisie = null;
        champPhoto.effacerErreur();
        majApercu();
        boutonChoisirPhoto.requestFocus();
    }

    private static File repertoirePhotos() {
        File dossier = new File("photos");
        return dossier.isDirectory() ? dossier : null;
    }

    private static String motDePasseValide(String valeur) {
        return valeur.length() >= 8 && valeur.chars().anyMatch(Character::isDigit)
                ? null
                : "Utilisez au moins 8 caractères et un chiffre.";
    }

    private static String validerDecimal(String valeur, String champ, int minimum, int maximum) {
        if (valeur == null || valeur.isBlank()) return null;
        try {
            double nombre = Double.parseDouble(valeur.trim().replace(',', '.'));
            if (nombre < minimum || nombre > maximum) {
                return "La " + champ + " doit être comprise entre " + minimum + " et " + maximum + ".";
            }
            return null;
        } catch (NumberFormatException e) {
            return "Indiquez une " + champ + " numérique valide.";
        }
    }

    private static Double lireDecimal(String valeur) {
        if (valeur == null || valeur.isBlank()) return null;
        try {
            return Double.parseDouble(valeur.trim().replace(',', '.'));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private String confirmationValidee() {
        return saisieMotDePasse.getTexte().equals(saisieConfirmation.getTexte())
                ? null
                : "Les deux mots de passe ne sont pas identiques.";
    }

    @FXML
    private void onRetour() {
        Stage stage = (Stage) saisieNom.getScene().getWindow();
        EcransAccueil.afficherConnexion(stage);
    }

    @FXML
    private void onInscription() {
        boolean valide = champNom.valider()
                && champPrenom.valider()
                && champEmail.valider()
                && champTelephone.valider()
                && champSexe.valider()
                && champNaissance.valider()
                && champAdresse.valider()
                && champPoids.valider()
                && champTaille.valider()
                && champMotDePasse.valider()
                && champConfirmation.valider()
                && champPhoto.valider();
        if (!valide) {
            for (Champ champ : new Champ[] {
                    champNom, champPrenom, champEmail, champTelephone,
                    champSexe, champNaissance, champAdresse, champPoids,
                    champTaille, champMotDePasse, champConfirmation, champPhoto }) {
                if (champ.estEnErreur()) {
                    champ.focaliser();
                    break;
                }
            }
            return;
        }
        masquerErreur();

        String nom = saisieNom.getText().trim();
        String prenom = saisiePrenom.getText().trim();
        String email = saisieEmail.getText().trim();
        String telephone = Regles.normaliserTelephone(saisieTelephone.getText());
        String motDePasse = saisieMotDePasse.getTexte();

        // BCrypt coute ~250 ms : hors du thread d'affichage.
        Runnable restaurer = EtatBouton.enCours(boutonInscription, "Création…");
        Task<String> tache = new Task<>() {
            @Override
            protected String call() {
                String cheminPhoto = null;
                try {
                    if (membreDAO.emailExiste(email)) {
                        throw new Refus("Cette adresse e-mail est déjà utilisée par une autre fiche.");
                    }
                    if (membreDAO.telephoneExiste(telephone)) {
                        throw new Refus("Ce numéro de téléphone est déjà utilisé par une autre fiche.");
                    }
                    // La photo est recopiee ici, hors du thread d'affichage.
                    // Le fichier d'origine n'est ni deplace ni modifie.
                    if (photoChoisie != null) {
                        String refus = PhotoMembre.refus(photoChoisie);
                        if (refus != null) {
                            throw new PhotoRefus(refus);
                        }
                        try {
                            cheminPhoto = PhotoMembre.enregistrer(photoChoisie);
                        } catch (IOException e) {
                            throw new PhotoRefus("La photo n'a pas pu être enregistrée : "
                                    + (e.getMessage() == null ? "dossier « photos » inaccessible." : e.getMessage()));
                        }
                    }
                    String numero = membreDAO.prochainNumeroMembre();
                    Membre membre = new Membre();
                    membre.setNumeroMembre(numero);
                    membre.setNom(nom);
                    membre.setPrenom(prenom);
                    membre.setSexe(choixSexe.getValeur());
                    membre.setDateNaissance(saisieNaissance.getValue());
                    membre.setTelephone(telephone);
                    membre.setEmail(email);
                    membre.setAdresse(saisieAdresse.getText().trim());
                    String objectif = comboObjectif.getValue();
                    membre.setObjectif(objectif == null || objectif.isBlank() ? null : objectif);
                    membre.setPoids(lireDecimal(saisiePoids.getText()));
                    membre.setTaille(lireDecimal(saisieTaille.getText()));
                    membre.setPhoto(cheminPhoto);
                    membre.setDateInscription(LocalDate.now());
                    membre.setStatut("ACTIF");
                    return membreCompteService.inscrirePubliquement(membre, motDePasse);
                } catch (RuntimeException e) {
                    // L'inscription a echoue APRES la copie : on rend la photo,
                    // pour ne pas laisser un fichier orphelin dans le dossier.
                    PhotoMembre.retirer(cheminPhoto);
                    throw e;
                }
            }
        };
        tache.setOnSucceeded(e -> {
            restaurer.run();
            Stage stage = (Stage) saisieNom.getScene().getWindow();
            String identifiantGenere = tache.getValue();
            saisieIdentifiant.setText(identifiantGenere);
            EcransAccueil.afficherConnexion(stage, identifiantGenere);
            Toast.succes(stage.getScene().getRoot(),
                    "Compte créé ! Votre identifiant est " + identifiantGenere + ".");
        });
        tache.setOnFailed(e -> {
            restaurer.run();
            Throwable cause = tache.getException();
            if (cause instanceof PhotoRefus refus) {
                // La faute porte sur la photo : on l'ecrit sur la photo, pas sur
                // l'identifiant, sinon l'utilisateur croit que son nom est refusé.
                champPhoto.afficherErreur(refus.getMessage());
                champPhoto.focaliser();
            } else if (cause instanceof Refus refus) {
                afficherErreur("Inscription impossible", refus.getMessage());
            } else if (cause instanceof DatabaseException) {
                afficherErreur("Inscription impossible",
                        "La base de données est injoignable. Réessayez dans un instant.");
            } else {
                afficherErreur("Inscription impossible",
                        "Une erreur est survenue. Réessayez, ou adressez-vous à l'accueil.");
            }
        });
        Thread fil = new Thread(tache, "gymfit-inscription");
        fil.setDaemon(true);
        fil.start();
    }

    private static class Refus extends RuntimeException {
        Refus(String message) {
            super(message);
        }
    }


    private static final class PhotoRefus extends Refus {
        PhotoRefus(String message) {
            super(message);
        }
    }

    private void afficherErreur(String titre, String detail) {
        labelErreur.setText(titre);
        labelErreurDetail.setText(detail);
        labelErreurDetail.setVisible(true);
        labelErreurDetail.setManaged(true);
        blocErreur.setVisible(true);
        blocErreur.setManaged(true);
    }

    private void masquerErreur() {
        blocErreur.setVisible(false);
        blocErreur.setManaged(false);
    }
}
