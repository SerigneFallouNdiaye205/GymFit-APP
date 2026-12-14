package com.sallesport.controller;

import com.sallesport.dao.PresencePhysiqueDAO;
import com.sallesport.dao.PresencePhysiqueDAO.PointageJour;
import com.sallesport.security.AuthorizationService;
import com.sallesport.security.SessionManager;
import com.sallesport.service.DepotPresence;
import com.sallesport.service.PresenceService;
import com.sallesport.service.ResultatScan;
import com.sallesport.shared.enums.Permission;
import com.sallesport.shared.enums.Role;
import com.sallesport.shell.ShellController;
import com.sallesport.shell.VueGymFit;
import com.sallesport.ui.data.Avatar;
import com.sallesport.ui.data.BoutonRetour;
import com.sallesport.ui.form.Interrupteur;
import com.sallesport.ui.overlay.Dialogue;
import com.sallesport.ui.overlay.Toast;
import com.sallesport.util.LecteurWebcam;
import com.sallesport.util.MatriculeUtil;
import com.sallesport.util.SonScan;

import javafx.animation.FadeTransition;
import javafx.animation.KeyFrame;
import javafx.animation.PauseTransition;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.embed.swing.SwingFXUtils;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.VPos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.MenuItem;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.image.ImageView;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.RowConstraints;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;
import org.kordamp.ikonli.javafx.FontIcon;

import java.awt.image.BufferedImage;
import java.net.URL;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.prefs.Preferences;

/**
 * Écran « Présences à la salle » : saisie manuelle ou scan QR par caméra,
 * résultat immédiat et dix derniers pointages du jour.
 *
 * <p>Aucune requête base ne touche le thread JavaFX : les lectures et les
 * pointages passent par des {@link Task} exécutées dans un thread daemon.</p>
 */
public class PresencesPhysiquesController implements Initializable, VueGymFit {

    private static final DateTimeFormatter HEURE = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter HEURE_COMPLETE = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final int LIMITE_POINTAGES = 10;
    private static final double LARGEUR_EMPILEMENT = 900;
    private static final double HAUTEUR_NOM_DEUX_LIGNES = 34;
    private static final Duration DUREE_RESULTAT = Duration.seconds(4);
    private static final List<String> CLASSES_PANNEAU = List.of(
            "panneau-neutre", "panneau-succes", "panneau-erreur", "panneau-alerte");
    private static final Preferences PREFERENCES =
            Preferences.userRoot().node("com/sallesport/presences");
    private static final String PREF_SON = "son_actif";

    private enum TonResultat {
        NEUTRE, SUCCES, AVERTISSEMENT, ERREUR
    }

    @FXML private StackPane racine;
    @FXML private BoutonRetour boutonRetour;
    @FXML private Interrupteur interrupteurSon;

    @FXML private GridPane grilleContenu;
    @FXML private VBox colonneGauche;
    @FXML private VBox colonneDroite;

    @FXML private Label compteurPresents;
    @FXML private Label compteurRefuses;
    @FXML private Label compteurAbonnements;
    @FXML private Label resumePointages;
    @FXML private Label miseAJourPresence;

    @FXML private VBox blocSaisieManuelle;
    @FXML private ToggleButton modeManuel;
    @FXML private ToggleButton modeScanner;
    @FXML private StackPane zoneScan;
    @FXML private VBox panneauScanner;
    @FXML private StackPane apercuCameraZone;

    @FXML private TextField matriculeManuel;
    @FXML private TextField rechercheAdherent;
    @FXML private VBox resultatsRecherche;
    @FXML private ListView<PresencePhysiqueDAO.Ligne> suggestionsAdherents;
    @FXML private Label rechercheSansResultat;
    @FXML private Button boutonPointerSelection;

    @FXML private VBox panneauResultat;
    @FXML private StackPane resultatPhoto;
    @FXML private FontIcon resultatPhotoIcone;
    @FXML private Label resultatEyebrow;
    @FXML private Label resultatNom;
    @FXML private Label resultatMeta;
    @FXML private Label resultatHeure;
    @FXML private Label resultatMotif;
    @FXML private FontIcon resultatIcone;

    @FXML private ImageView apercuWebcam;
    @FXML private Label apercuVide;
    @FXML private Region viseurCamera;
    @FXML private ComboBox<String> choixCamera;
    @FXML private Button boutonCamera;
    @FXML private Label etatCamera;

    @FXML private VBox listePointages;
    @FXML private ScrollPane defilementPointages;
    @FXML private GridPane entetePointages;
    @FXML private Label listeVide;

    private final PresencePhysiqueDAO presenceDAO = new PresencePhysiqueDAO();
    private final PresenceService presenceService = new PresenceService(presenceDAO);
    private final LecteurWebcam lecteur = new LecteurWebcam(
            this::surImageCamera, this::surLectureCamera, this::surEtatCamera);
    private final ToggleGroup groupeModes = new ToggleGroup();

    private ShellController shell;
    private PauseTransition minuteurResultat;
    private PauseTransition minuteurRechercheAdherents;
    private int generationRechercheAdherents;
    private Timeline rafraichissementFlux;
    private boolean pointageEnCours;
    private boolean chargementPointages;
    private boolean rechargementDemande;
    private boolean sonActif = true;
    private boolean modeScannerActif;
    private boolean demarrageCameraEnAttente;
    private Boolean dispositionEmpilee;

    @Override
    public void setShell(ShellController shell) {
        this.shell = shell;
        if (boutonRetour != null) {
            boutonRetour.setShell(shell);
        }
    }

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        configurerModes();
        configurerResultatNeutre();
        configurerSon();
        configurerRechercheAdherents();
        configurerRafraichissement();
        configurerResponsive();
        configurerAlignementEntete();

        apercuVide.visibleProperty().bind(apercuWebcam.imageProperty().isNull());
        viseurCamera.visibleProperty().bind(apercuWebcam.imageProperty().isNotNull());
        apercuWebcam.setFitWidth(520);
        apercuWebcam.setFitHeight(320);

        chargerPointages();
        afficherMode(false);
        Platform.runLater(() -> rechercheAdherent.requestFocus());
    }

    private void configurerRechercheAdherents() {
        suggestionsAdherents.setCellFactory(liste -> new ListCell<>() {
            @Override
            protected void updateItem(PresencePhysiqueDAO.Ligne ligne, boolean vide) {
                super.updateItem(ligne, vide);
                if (vide || ligne == null) {
                    setText(null);
                    setGraphic(null);
                    return;
                }
                Label nom = new Label(ligne.nomComplet());
                nom.getStyleClass().add("suggestion-adherent__nom");
                String statut = ligne.accesValide() ? "Accès valide" : "Accès à vérifier";
                if (ligne.estPresent()) {
                    statut += " · déjà pointé à " + ligne.arrivee().format(HEURE);
                } else if (ligne.telephone() != null && !ligne.telephone().isBlank()) {
                    statut += " · " + ligne.telephone();
                }
                Label detail = new Label(MatriculeUtil.versAffichage(ligne.numeroMembre())
                        + " · " + statut);
                detail.getStyleClass().add("suggestion-adherent__detail");
                VBox contenu = new VBox(2, nom, detail);
                setText(null);
                setGraphic(contenu);
            }
        });
        suggestionsAdherents.getSelectionModel().selectedItemProperty().addListener(
                (observable, ancien, nouveau) ->
                        boutonPointerSelection.setDisable(nouveau == null));
        suggestionsAdherents.setOnKeyPressed(e -> {
            if (e.getCode() == javafx.scene.input.KeyCode.ENTER) {
                onPointerAdherentSelectionne();
                e.consume();
            }
        });
        rechercheAdherent.setOnAction(e -> {
            if (!suggestionsAdherents.getItems().isEmpty()) {
                suggestionsAdherents.getSelectionModel().selectFirst();
                boutonPointerSelection.requestFocus();
            }
        });

        minuteurRechercheAdherents = new PauseTransition(Duration.millis(250));
        minuteurRechercheAdherents.setOnFinished(e -> lancerRechercheAdherents());
        rechercheAdherent.textProperty().addListener((observable, ancien, nouveau) -> {
            generationRechercheAdherents++;
            minuteurRechercheAdherents.stop();
            if (nouveau == null || nouveau.isBlank()) {
                masquerResultatsRecherche();
            } else {
                minuteurRechercheAdherents.playFromStart();
            }
        });
    }

    private void lancerRechercheAdherents() {
        String terme = rechercheAdherent.getText() == null
                ? "" : rechercheAdherent.getText().trim();
        if (terme.isEmpty()) {
            masquerResultatsRecherche();
            return;
        }
        int generation = generationRechercheAdherents;
        Task<List<PresencePhysiqueDAO.Ligne>> tache = new Task<>() {
            @Override
            protected List<PresencePhysiqueDAO.Ligne> call() {
                return presenceDAO.rechercher(terme);
            }
        };
        tache.setOnSucceeded(e -> {
            if (generation != generationRechercheAdherents) {
                return;
            }
            List<PresencePhysiqueDAO.Ligne> lignes = tache.getValue();
            suggestionsAdherents.getItems().setAll(lignes);
            suggestionsAdherents.getSelectionModel().clearSelection();
            boolean aucunResultat = lignes.isEmpty();
            suggestionsAdherents.setVisible(!aucunResultat);
            suggestionsAdherents.setManaged(!aucunResultat);
            rechercheSansResultat.setVisible(aucunResultat);
            rechercheSansResultat.setManaged(aucunResultat);
            resultatsRecherche.setVisible(true);
            resultatsRecherche.setManaged(true);
        });
        tache.setOnFailed(e -> {
            if (generation != generationRechercheAdherents) {
                return;
            }
            masquerResultatsRecherche();
            Toast.erreur(racine, messageErreur(tache.getException()));
        });
        demarrer(tache, "gymfit-recherche-adherents-pointage");
    }

    private void masquerResultatsRecherche() {
        resultatsRecherche.setVisible(false);
        resultatsRecherche.setManaged(false);
        suggestionsAdherents.getItems().clear();
        suggestionsAdherents.getSelectionModel().clearSelection();
    }

    // =========================================================
    // MODES DE POINTAGE
    // =========================================================

    private void configurerModes() {
        modeManuel.setToggleGroup(groupeModes);
        modeScanner.setToggleGroup(groupeModes);
        modeManuel.setSelected(true);
        modeScanner.setSelected(false);
        appliquerClassesMode(false);
    }

    @FXML
    private void onModeManuel() {
        afficherMode(false);
    }

    @FXML
    private void onModeScanner() {
        afficherMode(true);
    }

    private void afficherMode(boolean scanner) {
        modeScannerActif = scanner;
        modeManuel.setSelected(!scanner);
        modeScanner.setSelected(scanner);
        appliquerClassesMode(scanner);
        zoneScan.setVisible(scanner);
        zoneScan.setManaged(scanner);
        panneauScanner.setVisible(scanner);
        panneauScanner.setManaged(scanner);
        apercuCameraZone.setVisible(scanner);
        apercuCameraZone.setManaged(scanner);
        blocSaisieManuelle.setVisible(!scanner);
        blocSaisieManuelle.setManaged(!scanner);

        if (panneauResultat != null && colonneDroite != null && colonneGauche != null) {
            if (scanner && panneauResultat.getParent() != colonneDroite) {
                VBox.setVgrow(panneauResultat, Priority.NEVER);
                colonneDroite.getChildren().add(0, panneauResultat);
            } else if (!scanner && panneauResultat.getParent() != colonneGauche) {
                colonneGauche.getChildren().add(1, panneauResultat);
                VBox.setVgrow(panneauResultat, Priority.ALWAYS);
            }
        }

        if (scanner) {
            if (choixCamera.getItems().isEmpty()) {
                chargerCameras();
            }
            demarrerScanner();
        } else {
            demarrageCameraEnAttente = false;
            arreterCamera("Scanner QR arrêté.");
        }
    }

    private void appliquerClassesMode(boolean scanner) {
        modeManuel.getStyleClass().remove("bouton-mode-actif");
        modeScanner.getStyleClass().remove("bouton-mode-actif");
        (scanner ? modeScanner : modeManuel).getStyleClass().add("bouton-mode-actif");
    }

    private void chargerCameras() {
        Task<List<String>> tache = new Task<>() {
            @Override
            protected List<String> call() {
                return LecteurWebcam.listerCameras();
            }
        };
        tache.setOnSucceeded(e -> {
            List<String> cameras = tache.getValue();
            String courante = choixCamera.getValue();
            choixCamera.getItems().setAll(cameras);
            if (courante != null && cameras.contains(courante)) {
                choixCamera.setValue(courante);
            } else if (!cameras.isEmpty()) {
                choixCamera.setValue(cameras.get(0));
            }
            if (cameras.isEmpty()) {
                demarrageCameraEnAttente = false;
                etatCamera.setText("Aucune caméra disponible pour le scan QR. Branchez-en une puis actualisez.");
            } else if (demarrageCameraEnAttente && modeScannerActif && !lecteur.estActif()) {
                demarrageCameraEnAttente = false;
                demarrerScanner();
            } else if (etatCamera.getText() == null || etatCamera.getText().isBlank()) {
                etatCamera.setText(cameras.size() + " caméra(s) disponible(s) pour le scanner.");
            }
        });
        tache.setOnFailed(e -> etatCamera.setText("Impossible de détecter les caméras du scanner."));
        demarrer(tache, "gymfit-cameras");
    }

    @FXML
    private void onRafraichirScanner() {
        if (lecteur.estActif()) {
            arreterCamera("Scanner QR arrêté pour actualiser la liste.");
        }
        choixCamera.getItems().clear();
        chargerCameras();
    }

    @FXML
    private void onBasculerScanner() {
        if (lecteur.estActif()) {
            arreterCamera("Scanner QR arrêté.");
        } else {
            demarrerScanner();
        }
    }

    private void demarrerScanner() {
        String nom = choixCamera.getValue();
        if (nom == null && !choixCamera.getItems().isEmpty()) {
            nom = choixCamera.getItems().get(0);
            choixCamera.setValue(nom);
        }
        if (nom == null) {
            demarrageCameraEnAttente = true;
            etatCamera.setText("Recherche d'une caméra pour le scanner…");
            boutonCamera.setText("Démarrer le scanner");
            return;
        }
        demarrageCameraEnAttente = false;
        apercuWebcam.setImage(null);
        etatCamera.setText("Démarrage du scanner QR…");
        boutonCamera.setText("Arrêter le scanner");
        lecteur.demarrer(nom);
    }

    private void arreterCamera(String message) {
        demarrageCameraEnAttente = false;
        lecteur.arreter();
        apercuWebcam.setImage(null);
        if (boutonCamera != null) {
            boutonCamera.setText("Démarrer le scanner");
        }
        if (message != null && !message.isBlank() && etatCamera != null) {
            etatCamera.setText(message);
        }
    }

    private void surImageCamera(BufferedImage image) {
        if (image == null) {
            return;
        }
        Platform.runLater(() -> {
            if (modeScannerActif) {
                apercuWebcam.setImage(SwingFXUtils.toFXImage(image, null));
            }
        });
    }

    private void surLectureCamera(String contenu) {
        Platform.runLater(() -> {
            if (modeScannerActif && !pointageEnCours) {
                pointer(contenu, false, "CAMERA");
            }
        });
    }

    private void surEtatCamera(String message) {
        Platform.runLater(() -> {
            if (etatCamera == null) {
                return;
            }
            etatCamera.setText(message);
            if (boutonCamera != null) {
                boutonCamera.setText(lecteur.estActif()
                        ? "Arrêter le scanner" : "Démarrer le scanner");
            }
        });
    }

    // =========================================================
    // POINTAGE
    // =========================================================

    @FXML
    private void onPointerManuel() {
        if (!peutPointerManuel()) {
            Toast.erreur(racine, "La gestion des présences est réservée à la réception.");
            return;
        }
        String matricule = matriculeManuel.getText() == null
                ? "" : matriculeManuel.getText().trim();
        matriculeManuel.clear();
        if (matricule.isEmpty()) {
            return;
        }
        pointer(matricule, true, "MANUEL");
    }

    @FXML
    private void onPointerAdherentSelectionne() {
        if (!peutPointerManuel()) {
            Toast.erreur(racine, "La gestion des présences est réservée à la réception.");
            return;
        }
        PresencePhysiqueDAO.Ligne adherent = suggestionsAdherents.getSelectionModel().getSelectedItem();
        if (adherent == null) {
            return;
        }
        if (adherent.estPresent()) {
            Toast.info(racine, adherent.nomComplet() + " est déjà pointé aujourd'hui.");
            return;
        }
        minuteurRechercheAdherents.stop();
        generationRechercheAdherents++;
        rechercheAdherent.clear();
        masquerResultatsRecherche();
        pointer(adherent.numeroMembre(), true, "MANUEL");
    }

    private void pointer(String contenu, boolean manuel, String source) {
        if (pointageEnCours) {
            return;
        }
        pointageEnCours = true;

        Task<ResultatScan> tache = new Task<>() {
            @Override
            protected ResultatScan call() {
                return manuel
                        ? presenceService.pointerManuel(contenu)
                        : presenceService.pointerParQr(contenu, source);
            }
        };
        tache.setOnSucceeded(e -> {
            pointageEnCours = false;
            afficherResultat(tache.getValue());
            // Les compteurs et la liste bougent aussi sur un refus ou un doublon.
            chargerPointages();
        });
        tache.setOnFailed(e -> {
            pointageEnCours = false;
            String detail = messageErreur(tache.getException());
            afficherErreurTechnique(detail);
            jouerRefus();
        });
        demarrer(tache, "gymfit-pointage-qr");
    }

    private void afficherResultat(ResultatScan resultat) {
        if (resultat == null) {
            afficherErreurTechnique("Aucun résultat renvoyé par le service.");
            jouerRefus();
            return;
        }

        String nom = vide(resultat.nomComplet()) ? null : resultat.nomComplet().trim();
        String matricule = vide(resultat.numeroMembre())
                ? null : MatriculeUtil.versAffichage(resultat.numeroMembre());
        boolean identite = nom != null;
        String meta = composerMeta(matricule, resultat.formule(), resultat.joursRestants(),
                resultat.statut());

        TonResultat ton;
        String eyebrow;
        String titre;
        String motif;
        String icone;
        switch (resultat.statut()) {
            case ACCEPTE -> {
                boolean bientot = resultat.expireBientot();
                ton = bientot ? TonResultat.AVERTISSEMENT : TonResultat.SUCCES;
                eyebrow = bientot ? "Abonnement bientôt expiré" : "Accès autorisé";
                titre = identite ? nom : "Accès autorisé";
                motif = bientot
                        ? "Renouvelez l'abonnement avant l'échéance."
                        : "";
                icone = bientot ? "fa-exclamation-circle" : "fa-check-circle";
                jouerSucces();
            }
            case DEJA_POINTE -> {
                ton = TonResultat.AVERTISSEMENT;
                eyebrow = resultat.message();
                titre = identite ? nom : "Déjà pointé";
                motif = "Le pointage n'a pas été enregistré une seconde fois.";
                icone = "fa-clock-o";
                jouerDejaPointe();
            }
            case REFUSE -> {
                ton = TonResultat.ERREUR;
                eyebrow = "Accès refusé";
                titre = identite ? nom : "Pointage refusé";
                motif = resultat.message();
                icone = "fa-times-circle";
                jouerRefus();
            }
            default -> {
                ton = TonResultat.NEUTRE;
                eyebrow = "Résultat inconnu";
                titre = "En attente d'un pointage";
                motif = "";
                icone = "fa-question-circle";
            }
        }
        appliquerResultat(ton, eyebrow, titre, meta, motif, identite,
                resultat.photo(), icone);
    }

    private void afficherErreurTechnique(String detail) {
        appliquerResultat(TonResultat.ERREUR, "Pointage impossible", "Erreur",
                "", detail == null ? "Erreur inconnue." : detail,
                false, null, "fa-times-circle");
    }

    private void appliquerResultat(TonResultat ton, String eyebrow, String titre,
                                   String meta, String motif, boolean identite,
                                   String photo, String icone) {
        arreterMinuteurResultat();
        panneauResultat.setOpacity(1);
        panneauResultat.getStyleClass().removeAll(CLASSES_PANNEAU);
        panneauResultat.getStyleClass().add(switch (ton) {
            case NEUTRE -> "panneau-neutre";
            case SUCCES -> "panneau-succes";
            case AVERTISSEMENT -> "panneau-alerte";
            case ERREUR -> "panneau-erreur";
        });

        resultatEyebrow.setText(eyebrow == null ? "" : eyebrow);
        resultatNom.setText(titre == null ? "" : titre);
        resultatMeta.setText(meta == null ? "" : meta);
        resultatMotif.setText(motif == null ? "" : motif);
        resultatHeure.setText(ton == TonResultat.NEUTRE
                ? "" : LocalDateTime.now().format(HEURE));
        resultatIcone.setIconLiteral(icone);
        boolean afficherIcone = ton != TonResultat.NEUTRE;
        resultatIcone.setVisible(afficherIcone);
        resultatIcone.setManaged(afficherIcone);

        boolean afficherHeure = ton != TonResultat.NEUTRE;
        resultatHeure.setVisible(afficherHeure);
        resultatHeure.setManaged(afficherHeure);

        for (Label label : List.of(resultatEyebrow, resultatMeta, resultatMotif)) {
            boolean visible = label.getText() != null && !label.getText().isBlank();
            label.setVisible(visible);
            label.setManaged(visible);
        }

        resultatPhoto.getChildren().removeIf(Avatar.class::isInstance);
        resultatPhotoIcone.setVisible(!identite);
        resultatPhotoIcone.setManaged(!identite);
        if (!identite) {
            resultatPhotoIcone.setIconLiteral(icone);
        } else {
            resultatPhoto.getChildren().add(new Avatar(titre, Avatar.Taille.GRAND, photo));
        }
        panneauResultat.setAccessibleText(
                (titre == null ? "" : titre) + " — " + (motif == null ? "" : motif));

        FadeTransition entree = new FadeTransition(Duration.millis(180), panneauResultat);
        entree.setFromValue(0.55);
        entree.setToValue(1);
        entree.play();

        minuteurResultat = new PauseTransition(DUREE_RESULTAT);
        minuteurResultat.setOnFinished(e -> fonduVersNeutre());
        minuteurResultat.play();
    }

    private void fonduVersNeutre() {
        FadeTransition sortie = new FadeTransition(Duration.millis(160), panneauResultat);
        sortie.setToValue(0);
        sortie.setOnFinished(e -> {
            afficherNeutre();
            FadeTransition entree = new FadeTransition(Duration.millis(200), panneauResultat);
            entree.setToValue(1);
            entree.play();
        });
        sortie.play();
    }

    private void afficherNeutre() {
        arreterMinuteurResultat();
        panneauResultat.setOpacity(1);
        panneauResultat.getStyleClass().removeAll(CLASSES_PANNEAU);
        panneauResultat.getStyleClass().add("panneau-neutre");
        resultatEyebrow.setText("");
        resultatEyebrow.setVisible(false);
        resultatEyebrow.setManaged(false);
        resultatNom.setText("En attente d'un scan");
        resultatMeta.setText("");
        resultatMeta.setVisible(false);
        resultatMeta.setManaged(false);
        resultatMotif.setText("");
        resultatMotif.setVisible(false);
        resultatMotif.setManaged(false);
        resultatHeure.setText("");
        resultatHeure.setVisible(false);
        resultatHeure.setManaged(false);
        resultatIcone.setIconLiteral("fa-qrcode");
        // Pas de second QR en haut à droite : le rond de gauche suffit.
        resultatIcone.setVisible(false);
        resultatIcone.setManaged(false);
        resultatPhoto.getChildren().removeIf(Avatar.class::isInstance);
        resultatPhotoIcone.setVisible(true);
        resultatPhotoIcone.setManaged(true);
        resultatPhotoIcone.setIconLiteral("fa-qrcode");
        panneauResultat.setAccessibleText("En attente d'un scan");
    }

    private void arreterMinuteurResultat() {
        if (minuteurResultat != null) {
            minuteurResultat.stop();
            minuteurResultat = null;
        }
    }

    private void configurerResultatNeutre() {
        afficherNeutre();
    }

    // =========================================================
    // SON
    // =========================================================

    private void configurerSon() {
        sonActif = PREFERENCES.getBoolean(PREF_SON, true);
        interrupteurSon.setSelectedSansAnimation(sonActif);
        interrupteurSon.setText(sonActif ? "Son activé" : "Son coupé");
    }

    @FXML
    private void onBasculerSon() {
        sonActif = interrupteurSon.isSelected();
        interrupteurSon.setText(sonActif ? "Son activé" : "Son coupé");
        PREFERENCES.putBoolean(PREF_SON, sonActif);
    }

    private void jouerSucces() {
        if (sonActif) {
            SonScan.succes();
        }
    }

    private void jouerRefus() {
        if (sonActif) {
            SonScan.refus();
        }
    }

    private void jouerDejaPointe() {
        if (sonActif) {
            SonScan.dejaPointe();
        }
    }

    // =========================================================
    // RESPONSIVE : DEUX COLONNES SOUS 900 PX
    // =========================================================

    private void configurerResponsive() {
        grilleContenu.widthProperty().addListener((observable, ancienne, nouvelle)
                -> appliquerDisposition(nouvelle.doubleValue()));
        Platform.runLater(() -> appliquerDisposition(grilleContenu.getWidth()));
    }

    /**
     * L'en-tête du tableau est hors du ScrollPane : quand la barre de défilement
     * verticale apparaît, sa largeur doit être compensée pour que les colonnes
     * restent exactement au-dessus des badges de chaque ligne.
     */
    private void configurerAlignementEntete() {
        if (entetePointages == null || defilementPointages == null) {
            return;
        }
        defilementPointages.viewportBoundsProperty().addListener(
                (observable, ancien, nouveau) -> alignerEntetePointages());
        defilementPointages.widthProperty().addListener(
                (observable, ancien, nouveau) -> alignerEntetePointages());
        Platform.runLater(this::alignerEntetePointages);
    }

    private void alignerEntetePointages() {
        if (entetePointages == null || defilementPointages == null) {
            return;
        }
        double largeurBarre = defilementPointages.getWidth()
                - defilementPointages.getViewportBounds().getWidth();
        Insets marge = new Insets(0, Math.max(0, largeurBarre), 0, 0);
        if (!marge.equals(VBox.getMargin(entetePointages))) {
            VBox.setMargin(entetePointages, marge);
        }
    }

    private void appliquerDisposition(double largeur) {
        if (largeur <= 0) {
            return;
        }
        boolean empilee = largeur < LARGEUR_EMPILEMENT;
        if (dispositionEmpilee != null && dispositionEmpilee == empilee) {
            return;
        }
        dispositionEmpilee = empilee;
        configurerLignesGrille(empilee);

        if (empilee) {
            GridPane.setColumnIndex(colonneGauche, 0);
            GridPane.setRowIndex(colonneGauche, 0);
            GridPane.setColumnSpan(colonneGauche, 2);
            GridPane.setColumnIndex(colonneDroite, 0);
            GridPane.setRowIndex(colonneDroite, 1);
            GridPane.setColumnSpan(colonneDroite, 2);
            grilleContenu.getColumnConstraints().get(0).setPercentWidth(100);
            grilleContenu.getColumnConstraints().get(1).setPercentWidth(0);
            colonneDroite.setMinHeight(420);
        } else {
            GridPane.setColumnIndex(colonneGauche, 0);
            GridPane.setRowIndex(colonneGauche, 0);
            GridPane.setColumnSpan(colonneGauche, 1);
            GridPane.setColumnIndex(colonneDroite, 1);
            GridPane.setRowIndex(colonneDroite, 0);
            GridPane.setColumnSpan(colonneDroite, 1);
            grilleContenu.getColumnConstraints().get(0).setPercentWidth(50);
            grilleContenu.getColumnConstraints().get(1).setPercentWidth(50);
            colonneDroite.setMinHeight(0);
        }
    }

    /**
     * Les lignes de la grille doivent absorber la hauteur restante pour que
     * seule la liste des pointages défile. En disposition empilée, les deux
     * lignes se partagent cette hauteur.
     */
    private void configurerLignesGrille(boolean empilee) {
        grilleContenu.getRowConstraints().clear();
        RowConstraints principale = new RowConstraints();
        principale.setVgrow(Priority.ALWAYS);
        grilleContenu.getRowConstraints().add(principale);
        if (empilee) {
            RowConstraints seconde = new RowConstraints();
            seconde.setVgrow(Priority.ALWAYS);
            grilleContenu.getRowConstraints().add(seconde);
        }
    }

    // =========================================================
    // LISTE DES POINTAGES ET COMPTEURS
    // =========================================================

    private void configurerRafraichissement() {
        rafraichissementFlux = new Timeline(new KeyFrame(Duration.seconds(10), e -> {
            if (!pointageEnCours && racine.getScene() != null) {
                chargerPointages();
            }
        }));
        rafraichissementFlux.setCycleCount(Timeline.INDEFINITE);
        racine.sceneProperty().addListener((observable, ancienne, nouvelle) -> {
            if (nouvelle == null) {
                rafraichissementFlux.stop();
            } else {
                rafraichissementFlux.play();
            }
        });
    }

    private void chargerPointages() {
        if (chargementPointages) {
            rechargementDemande = true;
            return;
        }
        chargementPointages = true;
        Task<PresencePhysiqueDAO.ResumeJour> tache = new Task<>() {
            @Override
            protected PresencePhysiqueDAO.ResumeJour call() {
                // Une seule lecture du jour garantit que les compteurs et la
                // liste parlent exactement du même jeu de lignes.
                return presenceDAO.resumerJour(LIMITE_POINTAGES);
            }
        };
        tache.setOnSucceeded(e -> {
            chargementPointages = false;
            PresencePhysiqueDAO.ResumeJour flux = tache.getValue();
            List<PointageJour> lignes = flux.derniers();
            listePointages.getChildren().setAll(lignes.stream()
                    .map(this::lignePointage)
                    .toList());
            boolean vide = lignes.isEmpty();
            listeVide.setVisible(vide);
            listeVide.setManaged(vide);
            defilementPointages.setVisible(!vide);
            defilementPointages.setManaged(!vide);
            // Le pointage le plus récent doit être entièrement visible.
            defilementPointages.setVvalue(0);
            Platform.runLater(() -> {
                defilementPointages.setVvalue(0);
                alignerEntetePointages();
            });

            DepotPresence.CompteursPresence compteurs = flux.compteurs();
            compteurPresents.setText(String.valueOf(compteurs.presents()));
            compteurRefuses.setText(String.valueOf(compteurs.refuses()));
            compteurAbonnements.setText(String.valueOf(compteurs.abonnementsActifs()));
            resumePointages.setText(compteurs.passages() + " aujourd'hui");
            String horodatage = LocalDateTime.now().format(HEURE_COMPLETE);
            miseAJourPresence.setText("Mis à jour à " + horodatage);
            relancerSiDemande();
        });
        tache.setOnFailed(e -> {
            chargementPointages = false;
            resumePointages.setText("Pointages indisponibles");
            miseAJourPresence.setText("Mise à jour impossible");
            Throwable erreur = tache.getException();
            if (erreur != null && erreur.getMessage() != null) {
                Toast.erreur(racine, "Lecture des pointages impossible : " + erreur.getMessage());
            }
            relancerSiDemande();
        });
        demarrer(tache, "gymfit-derniers-pointages");
    }

    private Node lignePointage(PointageJour pointage) {
        GridPane ligne = new GridPane();
        ligne.getStyleClass().add("ligne-pointage");
        ligne.setHgap(8);
        ligne.setMaxWidth(Double.MAX_VALUE);
        // Mêmes contraintes que l'en-tête : 56 / min 150 extensible / 84 / 84.
        ligne.getColumnConstraints().addAll(
                colonneFixe(56), colonneSouple(150), colonneFixe(84), colonneFixe(84));

        Label heure = new Label(formaterHeure(pointage.presentLe()));
        heure.getStyleClass().add("ligne-pointage__heure");
        ligne.add(heure, 0, 0);

        String resultat = normaliser(pointage.resultat());
        VBox adherent = new VBox(1);
        adherent.getStyleClass().add("ligne-pointage__adherent");
        adherent.setMinWidth(0);

        Label nom = new Label(pointage.nomComplet());
        nom.getStyleClass().add("ligne-pointage__nom");
        nom.setWrapText(true);
        nom.setMinWidth(0);
        nom.setMaxWidth(Double.MAX_VALUE);
        // Deux lignes de nom au maximum, sans déborder sur la ligne suivante.
        nom.setMaxHeight(HAUTEUR_NOM_DEUX_LIGNES);
        Rectangle limiteNom = new Rectangle();
        limiteNom.widthProperty().bind(nom.widthProperty());
        limiteNom.heightProperty().bind(nom.heightProperty());
        nom.setClip(limiteNom);

        Label sousTitre = new Label();
        sousTitre.getStyleClass().add("ligne-pointage__sous-titre");
        // Le matricule reste sur une seule ligne, quelle que soit la largeur.
        sousTitre.setWrapText(false);
        sousTitre.setMinWidth(Region.USE_PREF_SIZE);
        if ("REFUSE".equals(resultat)) {
            sousTitre.setText(vide(pointage.motif())
                    ? "Pointage refusé" : pointage.motif());
            sousTitre.getStyleClass().add("ligne-pointage__sous-titre--erreur");
        } else if ("DOUBLON".equals(resultat) || "DEJA_POINTE".equals(resultat)) {
            sousTitre.setText(vide(pointage.motif())
                    ? "Déjà pointé" : pointage.motif());
            sousTitre.getStyleClass().add("ligne-pointage__sous-titre--alerte");
        } else {
            sousTitre.setText(MatriculeUtil.versAffichage(pointage.numeroMembre()));
        }
        adherent.getChildren().addAll(nom, sousTitre);
        ligne.add(adherent, 1, 0);

        ligne.add(celluleBadge(badgeSource(pointage.source())), 2, 0);
        ligne.add(celluleBadge(badgeStatut(resultat)), 3, 0);

        // L'annulation par la réception reste accessible sans ajouter une
        // cinquième colonne visible : clic droit sur la ligne.
        if (peutAnnulerPointage() && !"ANNULE".equals(resultat)) {
            ContextMenu menu = new ContextMenu();
            MenuItem annuler = new MenuItem("Annuler le pointage");
            annuler.setOnAction(e -> annulerPointage(pointage));
            menu.getItems().add(annuler);
            ligne.setOnContextMenuRequested(e -> {
                menu.show(ligne, e.getScreenX(), e.getScreenY());
                e.consume();
            });
        }

        for (Node enfant : ligne.getChildren()) {
            GridPane.setValignment(enfant, VPos.CENTER);
        }
        return ligne;
    }

    private static ColumnConstraints colonneFixe(double largeur) {
        ColumnConstraints contrainte = new ColumnConstraints(largeur);
        contrainte.setMinWidth(largeur);
        contrainte.setMaxWidth(largeur);
        return contrainte;
    }

    private static ColumnConstraints colonneSouple(double largeurMinimale) {
        ColumnConstraints contrainte = new ColumnConstraints();
        contrainte.setMinWidth(largeurMinimale);
        contrainte.setHgrow(Priority.ALWAYS);
        contrainte.setFillWidth(true);
        return contrainte;
    }

    private static StackPane celluleBadge(Label badge) {
        StackPane cellule = new StackPane(badge);
        cellule.getStyleClass().add("ligne-pointage__cellule");
        return cellule;
    }

    private static Label badgeSource(String source) {
        Label badge = new Label();
        String valeur = normaliser(source);
        badge.setText(libelleSource(source));
        badge.getStyleClass().add(switch (valeur) {
            case "QR_CODE", "USB", "CAMERA" -> "badge-info";
            case "MANUEL" -> "badge-neutre";
            default -> "badge-neutre";
        });
        return badge;
    }

    private static Label badgeStatut(String resultat) {
        Label badge = new Label();
        switch (normaliser(resultat)) {
            case "REFUSE" -> {
                badge.setText("Refusé");
                badge.getStyleClass().add("badge-erreur");
            }
            case "DOUBLON", "DEJA_POINTE" -> {
                badge.setText("Doublon");
                badge.getStyleClass().add("badge-alerte");
            }
            case "ANNULE" -> {
                badge.setText("Annulé");
                badge.getStyleClass().add("badge-neutre");
            }
            default -> {
                badge.setText("Présent");
                badge.getStyleClass().add("badge-succes");
            }
        }
        return badge;
    }

    private void annulerPointage(PointageJour pointage) {
        if (!peutAnnulerPointage()) {
            Toast.erreur(racine, "Seule la réception peut annuler un pointage.");
            return;
        }
        boolean confirme = Dialogue.confirmer(racine, Dialogue.Ton.DANGER,
                "Annuler ce pointage ?",
                pointage.nomComplet() + " à " + formaterHeure(pointage.presentLe())
                        + ". L'annulation reste tracée dans l'historique.",
                "Annuler le pointage", "Conserver");
        if (!confirme) {
            return;
        }
        Task<Boolean> tache = new Task<>() {
            @Override
            protected Boolean call() {
                return presenceDAO.annulerPointage(pointage.presenceId(),
                        "Annulation depuis l'écran Présences");
            }
        };
        tache.setOnSucceeded(e -> {
            Toast.succes(racine, "Pointage annulé.");
            chargerPointages();
        });
        tache.setOnFailed(e -> Toast.erreur(racine, messageErreur(tache.getException())));
        demarrer(tache, "gymfit-annulation-pointage");
    }

    private void relancerSiDemande() {
        if (rechargementDemande) {
            rechargementDemande = false;
            chargerPointages();
        }
    }

    @FXML
    private void onOuvrirHistorique() {
        if (shell == null) {
            Toast.erreur(racine, "Navigation indisponible : shell non initialisé.");
            return;
        }
        shell.ouvrirEcran("presences-historique", "Historique des présences");
    }

    // =========================================================
    // DROITS ET HELPERS
    // =========================================================

    private boolean peutPointerManuel() {
        if (!SessionManager.estConnecte()) {
            return false;
        }
        Role role = SessionManager.getRole();
        return role == Role.RECEPTIONNISTE
                && AuthorizationService.estAutorise(Permission.PRESENCE_CREATE);
    }

    private boolean peutAnnulerPointage() {
        return SessionManager.estConnecte()
                && AuthorizationService.estAutorise(Permission.PRESENCE_OVERRIDE);
    }

    static String libelleSource(String source) {
        return switch (normaliser(source)) {
            case "QR_CODE", "USB" -> "QR code";
            case "CAMERA" -> "Scanner QR";
            case "MANUEL" -> "Saisie manuelle";
            case "ACCUEIL" -> "Accueil";
            default -> vide(source) ? "—" : source;
        };
    }

    static String libelleStatut(String resultat) {
        return switch (normaliser(resultat)) {
            case "REFUSE" -> "Refusé";
            case "DOUBLON", "DEJA_POINTE" -> "Doublon";
            case "ANNULE" -> "Annulé";
            default -> "Présent";
        };
    }

    private static String composerMeta(String matricule, String formule,
                                       int joursRestants, ResultatScan.Statut statut) {
        if (matricule == null) {
            return "";
        }
        StringBuilder texte = new StringBuilder(matricule);
        String formuleLisible = formuleLisible(formule);
        if (!formuleLisible.isEmpty()) {
            texte.append(" · ").append(formuleLisible);
        }
        if (statut == ResultatScan.Statut.ACCEPTE) {
            texte.append(", ").append(joursRestantsLisible(joursRestants));
        }
        return texte.toString();
    }

    private static String formuleLisible(String formule) {
        if (formule == null || formule.isBlank()) {
            return "";
        }
        String[] mots = formule.trim().replace('_', ' ')
                .toLowerCase(Locale.ROOT).split("\\s+");
        StringBuilder texte = new StringBuilder();
        for (String mot : mots) {
            if (mot.isEmpty()) {
                continue;
            }
            if (!texte.isEmpty()) {
                texte.append(' ');
            }
            texte.append(Character.toUpperCase(mot.charAt(0)))
                    .append(mot.substring(1));
        }
        return texte.toString();
    }

    private static String joursRestantsLisible(int jours) {
        if (jours <= 0) {
            return "dernier jour";
        }
        return jours + (jours > 1 ? " jours restants" : " jour restant");
    }

    static String formaterHeure(LocalDateTime date) {
        return date == null ? "—" : date.format(HEURE);
    }

    private static boolean vide(String valeur) {
        return valeur == null || valeur.isBlank();
    }

    private static String normaliser(String valeur) {
        return valeur == null ? "" : valeur.trim().toUpperCase(Locale.ROOT);
    }

    private static String messageErreur(Throwable erreur) {
        if (erreur == null) {
            return "Erreur inconnue.";
        }
        String message = erreur.getMessage();
        if (message == null || message.isBlank()) {
            return erreur.getClass().getSimpleName();
        }
        return message;
    }

    private static void demarrer(Task<?> tache, String nom) {
        Thread fil = new Thread(tache, nom);
        fil.setDaemon(true);
        fil.start();
    }

    // =========================================================
    // FERMETURE DE L'ÉCRAN
    // =========================================================

    @Override
    public void fermer() {
        arreterMinuteurResultat();
        if (rafraichissementFlux != null) {
            rafraichissementFlux.stop();
        }
        lecteur.arreter();
        rechargementDemande = false;
        resultatPhoto.getChildren().removeIf(Avatar.class::isInstance);
    }
}
