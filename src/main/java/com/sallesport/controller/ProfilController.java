package com.sallesport.controller;

import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.util.ResourceBundle;

import com.sallesport.dao.CompteAgent;
import com.sallesport.dao.ProfilService;
import com.sallesport.model.ProfilMembre;
import com.sallesport.security.CurrentUser;
import com.sallesport.security.PasswordChangeService;
import com.sallesport.security.SessionManager;
import com.sallesport.shared.enums.Role;
import com.sallesport.shell.ShellController;
import com.sallesport.shell.VueAvecSaisie;
import com.sallesport.shell.VueGymFit;
import com.sallesport.ui.data.Avatar;
import com.sallesport.ui.data.BoutonRetour;
import com.sallesport.ui.form.ChampMotDePasse;
import com.sallesport.ui.overlay.Toast;
import com.sallesport.util.PhotoMembre;

import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.Cursor;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;
import javafx.stage.FileChooser;
import javafx.stage.Window;


public class ProfilController implements Initializable, VueGymFit, VueAvecSaisie {

    @FXML private BoutonRetour boutonRetour;
    @FXML private Button boutonEnregistrer;
    @FXML private Button boutonPhoto;
    @FXML private Button boutonSupprimerPhoto;
    @FXML private StackPane zoneAvatar;
    @FXML private FlowPane zoneAvatarsPreset;
    @FXML private Label nomComplet;
    @FXML private Label roleAffiche;
    @FXML private Label detailsCompte;
    @FXML private VBox carteCoordonnees;
    @FXML private TextField champTelephone;
    @FXML private TextField champEmail;
    @FXML private TextField champAdresse;
    @FXML private ChampMotDePasse champMotDePasseActuel;
    @FXML private ChampMotDePasse champNouveauMotDePasse;
    @FXML private ChampMotDePasse champConfirmationMotDePasse;
    @FXML private Button boutonChangerMotDePasse;

    private final ProfilService profilService = new ProfilService();
    private final PasswordChangeService passwordChangeService = new PasswordChangeService();

    private String nomAffiche = "";
    private String photoActuelle;
    private File photoChoisie;
    private String photoPreset;
    private boolean photoSupprimee;

    private String telephoneInitial = "";
    private String emailInitial = "";
    private String adresseInitial = "";
    private ShellController shell;

    private static final String[] AVATARS_PRESET = {
            "images/avatars/01_administrateur.png",
            "images/avatars/02_coach.png",
            "images/avatars/03_receptionniste.png",
            "images/avatars/04_adherent.png",
            "images/avatars/05_adherent_homme.png",
            "images/avatars/06_adherente.png",
            "images/avatars/07_adherent_sweat.png",
            "images/avatars/08_adherente_queue_cheval.png",
            "images/avatars/09_adherent_tshirt_noir.png",
            "images/avatars/10_adherente_bandeau.png"
    };

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        initialiserObservateurs();
        afficherAvatarsPreset();
        charger();
    }

    @Override
    public void setShell(ShellController shell) {
        this.shell = shell;
        if (boutonRetour != null) {
            boutonRetour.setShell(shell);
        }
    }

    @Override
    public void setNavigationKey(String cle) {}

    private void charger() {
        CurrentUser utilisateur = SessionManager.getUtilisateur();
        nomAffiche = utilisateur.nomAffiche();
        photoChoisie = null;
        photoPreset = null;
        photoSupprimee = false;

        try {
            if (profilService.estMembre()) {
                ProfilMembre profil = profilService.lireProfilMembre();
                nomAffiche = (profil.prenom() + " " + profil.nom()).trim();
                photoActuelle = profil.photo();

                telephoneInitial = nul(profil.telephone());
                emailInitial = nul(profil.email());
                adresseInitial = nul(profil.adresse());
                champTelephone.setText(telephoneInitial);
                champEmail.setText(emailInitial);
                champAdresse.setText(adresseInitial);

                nomComplet.setText(nomAffiche);
                roleAffiche.setText("Adhérent");
                detailsCompte.setText("N° " + profil.numeroMembre() + " · " + profil.statut());
                montrerCoordonnees(true);
            } else {
                CompteAgent agent = profilService.lireCompteAgent();
                photoActuelle = agent.photo();

                nomComplet.setText(agent.username());
                roleAffiche.setText(libelleRole(utilisateur.role()));
                detailsCompte.setText("Compte d'équipe · "
                        + (agent.estActif() ? "actif" : "inactif"));
                montrerCoordonnees(false);
            }
            photoPreset = estPreset(photoActuelle) ? photoActuelle : null;
            afficherAvatar(photoActuelle);
            mettreAJourSelectionPreset();
        } catch (RuntimeException e) {
            montrerCoordonnees(false);
            nomComplet.setText(nomAffiche);
            roleAffiche.setText(libelleRole(utilisateur.role()));
            detailsCompte.setText("Profil momentanément indisponible.");
            afficherAvatar(null);
            Toast.erreur(zoneAvatar, messageDe(e));
        }
        mettreAJourEtatEnregistrement();
    }

    private void montrerCoordonnees(boolean visible) {
        carteCoordonnees.setVisible(visible);
        carteCoordonnees.setManaged(visible);
    }

    private void afficherAvatarsPreset() {
        if (zoneAvatarsPreset == null) {
            return;
        }
        zoneAvatarsPreset.getChildren().clear();
        for (String chemin : AVATARS_PRESET) {
            StackPane vignette = creerVignettePreset(chemin);
            zoneAvatarsPreset.getChildren().add(vignette);
        }
        mettreAJourSelectionPreset();
    }

    private StackPane creerVignettePreset(String chemin) {
        double taille = 56;
        ImageView vue = new ImageView();
        var url = getClass().getResource("/" + chemin);
        if (url != null) {
            vue.setImage(new Image(url.toExternalForm(), taille * 2, taille * 2, true, true, true));
        }
        vue.setFitWidth(taille);
        vue.setFitHeight(taille);
        vue.setPreserveRatio(false);
        vue.setClip(new Circle(taille / 2, taille / 2, taille / 2));

        StackPane vignette = new StackPane(vue);
        vignette.setMinSize(taille + 8, taille + 8);
        vignette.setPrefSize(taille + 8, taille + 8);
        vignette.setMaxSize(taille + 8, taille + 8);
        vignette.setCursor(Cursor.HAND);
        vignette.setOnMouseClicked(e -> selectionnerAvatarPreset(chemin));
        vignette.getProperties().put("avatarPreset", chemin);
        return vignette;
    }

    private void selectionnerAvatarPreset(String chemin) {
        photoChoisie = null;
        photoSupprimee = false;
        photoPreset = chemin;
        afficherAvatar(chemin);
        mettreAJourSelectionPreset();
        mettreAJourEtatEnregistrement();
    }

    private void mettreAJourSelectionPreset() {
        if (zoneAvatarsPreset == null) {
            return;
        }
        for (var node : zoneAvatarsPreset.getChildren()) {
            Object valeur = node.getProperties().get("avatarPreset");
            boolean selectionne = valeur instanceof String s && s.equals(photoPreset);
            node.setStyle(selectionne
                    ? "-fx-border-color: -gy-primaire; -fx-border-width: 2; -fx-border-radius: 999; -fx-background-radius: 999; -fx-padding: 2;"
                    : "-fx-border-color: transparent; -fx-border-width: 2; -fx-border-radius: 999; -fx-background-radius: 999; -fx-padding: 2;");
        }
    }

    private static boolean estPreset(String photo) {
        if (photo == null) return false;
        for (String preset : AVATARS_PRESET) {
            if (preset.equals(photo)) return true;
        }
        return false;
    }

    private void afficherAvatar(String photo) {
        zoneAvatar.getChildren().setAll(new Avatar(nomAffiche, Avatar.Taille.TRES_GRAND, photo));
    }

    private void initialiserObservateurs() {
        if (champTelephone != null) {
            champTelephone.textProperty().addListener((obs, oldValue, newValue) -> mettreAJourEtatEnregistrement());
        }
        if (champEmail != null) {
            champEmail.textProperty().addListener((obs, oldValue, newValue) -> mettreAJourEtatEnregistrement());
        }
        if (champAdresse != null) {
            champAdresse.textProperty().addListener((obs, oldValue, newValue) -> mettreAJourEtatEnregistrement());
        }
    }

    private void mettreAJourEtatEnregistrement() {
        if (boutonEnregistrer == null) {
            return;
        }
        boolean aDesModifs = aDesModificationsNonEnregistrees();
        boutonEnregistrer.setDisable(!aDesModifs);
        if (boutonSupprimerPhoto != null) {
            boolean aUnePhoto = (photoActuelle != null && !photoActuelle.isBlank()) || photoPreset != null;
            boutonSupprimerPhoto.setDisable(photoSupprimee || (!aUnePhoto && photoChoisie == null));
        }
    }

    @FXML
    private void onChoisirPhoto() {
        FileChooser choix = new FileChooser();
        choix.setTitle("Choisir une photo de profil");
        choix.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("Images (JPG, PNG)", "*.jpg", "*.jpeg", "*.png"));
        Window fenetre = boutonPhoto.getScene() == null ? null : boutonPhoto.getScene().getWindow();
        File fichier = choix.showOpenDialog(fenetre);
        if (fichier == null) {
            return;
        }
        String refus = PhotoMembre.refus(fichier);
        if (refus != null) {
            Toast.erreur(boutonPhoto, refus);
            return;
        }
        photoChoisie = fichier;
        photoPreset = null;
        photoSupprimee = false;
        afficherAvatar(fichier.toURI().toString());
        mettreAJourSelectionPreset();
        mettreAJourEtatEnregistrement();
    }

    @FXML
    private void onSupprimerPhoto() {
        if (boutonSupprimerPhoto != null && boutonSupprimerPhoto.isDisabled()) {
            return;
        }
        photoChoisie = null;
        photoPreset = null;
        photoSupprimee = true;
        afficherAvatar(null);
        mettreAJourSelectionPreset();
        mettreAJourEtatEnregistrement();
        Toast.info(boutonSupprimerPhoto, "La photo a été supprimée. Enregistrez pour confirmer.");
    }


    @FXML
    private void onEnregistrer() {
        if (!valider()) {
            return;
        }
        boolean membre = profilService.estMembre();
        String telephone = texte(champTelephone);
        String email = texte(champEmail);
        String adresse = texte(champAdresse);
        File nouvellePhoto = photoChoisie;
        String presetChoisi = photoPreset;
        boolean supprimerPhoto = photoSupprimee && (photoActuelle != null && !photoActuelle.isBlank());
        String anciennePhoto = photoActuelle;

        boutonEnregistrer.setDisable(true);
        Task<String> tache = new Task<>() {
            @Override
            protected String call() throws IOException {
                String chemin = photoActuelle;
                String deposee = null;
                try {
                    if (nouvellePhoto != null) {
                        deposee = PhotoMembre.enregistrer(nouvellePhoto);
                        chemin = deposee;
                    } else if (presetChoisi != null && !presetChoisi.equals(anciennePhoto)) {
                        chemin = presetChoisi;
                    } else if (supprimerPhoto) {
                        chemin = null;
                    }
                    if (membre) {
                        profilService.enregistrerProfilMembre(telephone, email, adresse, chemin);
                    } else {
                        profilService.enregistrerPhotoAgent(chemin);
                    }
                    if (deposee != null || presetChoisi != null || supprimerPhoto) {
                        PhotoMembre.retirer(anciennePhoto);
                    }
                    return chemin;
                } catch (RuntimeException | IOException e) {
                    PhotoMembre.retirer(deposee);
                    throw e;
                }
            }
        };
        tache.setOnSucceeded(e -> {
            boutonEnregistrer.setDisable(false);
            photoActuelle = tache.getValue();
            photoChoisie = null;
            photoPreset = estPreset(photoActuelle) ? photoActuelle : null;
            photoSupprimee = false;
            telephoneInitial = telephone;
            emailInitial = email;
            adresseInitial = adresse;
            if (shell != null) {
                shell.actualiserPhotoProfil(photoActuelle);
            }
            afficherAvatar(photoActuelle);
            mettreAJourSelectionPreset();
            mettreAJourEtatEnregistrement();
            Toast.succes(boutonEnregistrer, "Profil enregistré.");
        });
        tache.setOnFailed(e -> {
            boutonEnregistrer.setDisable(false);
            mettreAJourEtatEnregistrement();
            Toast.erreur(boutonEnregistrer, messageDe(tache.getException()));
        });
        Thread fil = new Thread(tache, "profil-enregistrement");
        fil.setDaemon(true);
        fil.start();
    }

    @FXML
    private void onChangerMotDePasse() {
        String actuel = champMotDePasseActuel.getTexte();
        String nouveau = champNouveauMotDePasse.getTexte();
        String confirmation = champConfirmationMotDePasse.getTexte();
        if (actuel == null || actuel.isEmpty()
                || nouveau == null || nouveau.isEmpty()
                || confirmation == null || confirmation.isEmpty()) {
            Toast.erreur(boutonChangerMotDePasse, "Renseignez les trois champs du mot de passe.");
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
            effacerChampsMotDePasse();
            definirSaisieMotDePasseDesactivee(false);
            Toast.succes(boutonChangerMotDePasse, "Mot de passe modifié.");
        });
        tache.setOnFailed(e -> {
            effacerChampsMotDePasse();
            definirSaisieMotDePasseDesactivee(false);
            Toast.erreur(boutonChangerMotDePasse, messageDe(tache.getException()));
        });
        Thread fil = new Thread(tache, "profil-changement-mot-de-passe");
        fil.setDaemon(true);
        fil.start();
    }

    private void effacerChampsMotDePasse() {
        champMotDePasseActuel.effacer();
        champNouveauMotDePasse.effacer();
        champConfirmationMotDePasse.effacer();
    }

    private void definirSaisieMotDePasseDesactivee(boolean desactivee) {
        champMotDePasseActuel.setDisable(desactivee);
        champNouveauMotDePasse.setDisable(desactivee);
        champConfirmationMotDePasse.setDisable(desactivee);
        boutonChangerMotDePasse.setDisable(desactivee);
    }

    private boolean valider() {
        if (profilService.estMembre()) {
            String email = texte(champEmail);
            if (!email.isEmpty() && (!email.contains("@") || !email.contains("."))) {
                champEmail.requestFocus();
                Toast.erreur(champEmail, "L'adresse e-mail ne semble pas valide.");
                return false;
            }

            String telephone = texte(champTelephone);
            if (!telephone.isEmpty() && !telephone.matches("^(\\+?[0-9][0-9 .()-]{6,23})$")) {
                champTelephone.requestFocus();
                Toast.erreur(champTelephone, "Le numéro de téléphone n'est pas valide.");
                return false;
            }
        }
        return true;
    }

    @Override
    public boolean aDesModificationsNonEnregistrees() {
        boolean photoPresetChangee = photoPreset != null
                ? !photoPreset.equals(photoActuelle)
                : (photoActuelle != null && estPreset(photoActuelle) && !photoSupprimee);
        if (photoChoisie != null || photoSupprimee || photoPresetChangee
                || !champMotDePasseActuel.getTexte().isEmpty()
                || !champNouveauMotDePasse.getTexte().isEmpty()
                || !champConfirmationMotDePasse.getTexte().isEmpty()) {
            return true;
        }
        if (!profilService.estMembre()) {
            return false;
        }
        return !texte(champTelephone).equals(telephoneInitial)
                || !texte(champEmail).equals(emailInitial)
                || !texte(champAdresse).equals(adresseInitial);
    }

    private static String libelleRole(Role role) {
        return role == null ? "Utilisateur" : role.getLibelle();
    }

    private static String texte(TextField champ) {
        return champ.getText() == null ? "" : champ.getText().trim();
    }

    private static String nul(String valeur) {
        return valeur == null ? "" : valeur;
    }

    private static String messageDe(Throwable cause) {
        if (cause == null) {
            return "Le profil n'a pas pu être enregistré.";
        }
        return cause.getMessage() == null ? cause.getClass().getSimpleName() : cause.getMessage();
    }
}
