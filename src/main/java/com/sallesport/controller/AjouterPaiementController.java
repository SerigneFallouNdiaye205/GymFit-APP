package com.sallesport.controller;

import java.awt.Desktop;
import java.io.IOException;
import java.net.URI;
import java.net.URL;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;

import com.sallesport.dao.AbonnementDAO;
import com.sallesport.dao.MembreDAO;
import com.sallesport.dao.PaiementDAO;
import com.sallesport.model.Abonnement;
import com.sallesport.model.FactureDetail;
import com.sallesport.model.LigneFacture;
import com.sallesport.model.Membre;
import com.sallesport.model.Paiement;
import com.sallesport.model.StatutFacture;
import com.sallesport.model.TypeFacture;
import com.sallesport.payment.FacturePdfService;
import com.sallesport.payment.ModePaiement;
import com.sallesport.payment.OperateurPaiement;
import com.sallesport.payment.OperateurPaiementService;
import com.sallesport.payment.PaiementDemoServeur;
import com.sallesport.payment.paydunya.PayDunyaClient;
import com.sallesport.payment.paydunya.PayDunyaConfig;
import com.sallesport.payment.paydunya.PayDunyaException;
import com.sallesport.service.FactureService;
import com.sallesport.service.PaiementService;
import com.sallesport.shell.ShellController;
import com.sallesport.util.QRCodeUtil;
import com.sallesport.shell.VueAvecSaisie;
import com.sallesport.shell.VueGymFit;
import com.sallesport.shell.VueParametre;
import com.sallesport.ui.form.BarreActions;
import com.sallesport.ui.form.Champ;
import com.sallesport.ui.form.ChampMontant;
import com.sallesport.ui.form.Formulaire;
import com.sallesport.ui.form.Regles;
import com.sallesport.ui.form.SelectRecherche;
import com.sallesport.ui.form.Selects;
import com.sallesport.ui.format.Formats;
import com.sallesport.ui.overlay.Dialogue;
import com.sallesport.ui.overlay.FactureDialogue;
import com.sallesport.ui.overlay.SimulationPaiement;
import com.sallesport.ui.overlay.Toast;

import javafx.concurrent.Task;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.VBox;

public class AjouterPaiementController implements Initializable, VueGymFit, VueAvecSaisie, VueParametre {

    private static final long MONTANT_MAX = 5_000_000;

    private static final String STATUT_VALIDE = "VALIDE";
    private static final String STATUT_PAYE = "PAYE";
    private static final String STATUT_EN_ATTENTE = "EN_ATTENTE";

    private static final DateTimeFormatter HORODATAGE = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    public enum Mode {
        NOUVEAU, MODIFIER
    }

    public record Donnee(Mode mode, Paiement paiement) {
    }

    private record ResultatEnregistrement(boolean enregistre, FactureDetail facture,
                                          Path facturePdf, String erreurFacture) {
    }

    @FXML private Formulaire formulaire;
    @FXML private BarreActions barreActions;
    @FXML private Button boutonEnregistrer;
    @FXML private Label labelTitre;
    @FXML private Label labelDescription;
    @FXML private Label labelSituation;
    @FXML private Champ champMembre;
    @FXML private Champ champAbonnement;
    @FXML private Champ champMontant;
    @FXML private Champ champMode;
    @FXML private Champ champDate;
    @FXML private Champ champStatut;
    @FXML private Champ champReference;
    @FXML private VBox zonePaiementOperateur;
    @FXML private Label labelBadgeOperateur;
    @FXML private Label labelNomOperateur;
    @FXML private Label labelLienPaiementTitre;
    @FXML private Label labelLienPaiement;
    @FXML private Label labelStatutPaiement;
    @FXML private Label labelNotePaiement;
    @FXML private ImageView imageQrPaiement;
    @FXML private Button boutonGenererQr;
    @FXML private Button boutonOuvrirPaiement;
    @FXML private Button boutonCopierLien;
    @FXML private Button boutonVerifierPaiement;
    @FXML private Button boutonVoirFacture;
    @FXML private SelectRecherche<Membre> selectMembre;
    @FXML private ComboBox<Abonnement> comboAbonnement;
    @FXML private ChampMontant saisieMontant;
    @FXML private ComboBox<String> comboModePaiement;
    @FXML private DatePicker saisieDate;
    @FXML private ComboBox<String> comboStatut;
    @FXML private TextField saisieReference;

    private final MembreDAO membreDAO = new MembreDAO();
    private final AbonnementDAO abonnementDAO = new AbonnementDAO();
    private final PaiementDAO paiementDAO = new PaiementDAO();
    private final FactureService factureService = new FactureService();
    private final PaiementService paiementService =
            new PaiementService(paiementDAO, abonnementDAO, factureService);

    private final PayDunyaConfig payDunyaConfig = PayDunyaConfig.depuisEnvironnement();
    private final PayDunyaClient payDunya = new PayDunyaClient(payDunyaConfig);

    private String urlPaiementEnLigne;
    private String tokenPaiementEnLigne;
    private String recuPaiementUrl;
    private boolean factureLocale;
    private volatile boolean paiementEnLigneConfirme;
    private boolean creationFactureEnCours;
    private long generationFacture;

    private List<Abonnement> tousLesAbonnements = List.of();

    private ShellController shell;
    private Mode mode = Mode.NOUVEAU;
    private Paiement existant;
    /** Facture émise lors du dernier enregistrement, conservée pour l'aperçu. */
    private FactureDetail derniereFacture;

    @Override
    public void setShell(ShellController shell) {
        this.shell = shell;
    }

    @Override
    public void setDonnee(Object donnee) {
        if (donnee instanceof Abonnement abonnement) {
            prefillerDepuisAbonnement(abonnement);
            return;
        }
        if (donnee instanceof Donnee demande && demande.paiement() != null) {
            mode = Mode.MODIFIER;
            existant = demande.paiement();
            prefillerPaiement(existant);
        }
    }

    private void prefillerDepuisAbonnement(Abonnement abonnement) {
        Membre membre = membreDAO.rechercherParId(abonnement.getMembreId());
        if (membre != null) {
            // Le listener de selectMembre recharge les abonnements actifs du membre.
            selectMembre.setValeur(membre);
        }
        Abonnement choisi = comboAbonnement.getItems().stream()
                .filter(a -> a.getId() == abonnement.getId())
                .findFirst()
                .orElse(null);
        if (choisi == null) {
            comboAbonnement.getItems().add(abonnement);
            choisi = abonnement;
        }
        comboAbonnement.setDisable(false);
        comboAbonnement.setValue(choisi);
        saisieMontant.setMontant(Math.round(choisi.getPrix()));
        champMembre.valider();
    }

    private void prefillerPaiement(Paiement paiement) {
        labelTitre.setText("Modifier le paiement");
        labelDescription.setText("Corrigez le montant, le mode, la date, le statut ou la référence "
                + "du règlement. L'adhérent et l'abonnement restent inchangés.");
        boutonEnregistrer.setText("Enregistrer les modifications");

        Membre membre = membreDAO.rechercherParId(paiement.getMembreId());
        if (membre != null) {
            selectMembre.setValeur(membre);
        }
        Abonnement abonnement = abonnementDAO.rechercherParId(paiement.getAbonnementId());
        if (abonnement == null) {
            abonnement = comboAbonnement.getItems().stream()
                    .filter(a -> a.getId() == paiement.getAbonnementId())
                    .findFirst().orElse(null);
        } else if (comboAbonnement.getItems().stream().noneMatch(a -> a.getId() == paiement.getAbonnementId())) {
            comboAbonnement.getItems().add(abonnement);
        }
        comboAbonnement.setValue(abonnement);
        // L'identite d'un reglement ne se deplace pas : on verrouille le couple.
        selectMembre.setDisable(true);
        comboAbonnement.setDisable(true);

        saisieMontant.setMontant(Math.round(paiement.getMontant()));
        comboModePaiement.setValue(paiement.getModePaiement());
        saisieDate.setValue(paiement.getDatePaiement() == null
                ? LocalDate.now() : paiement.getDatePaiement().toLocalDate());
        comboStatut.setValue(STATUT_VALIDE.equalsIgnoreCase(paiement.getStatut())
                ? STATUT_VALIDE : STATUT_EN_ATTENTE);
        saisieReference.setText(paiement.getReference() == null ? "" : paiement.getReference());
        tokenPaiementEnLigne = null;
        urlPaiementEnLigne = null;
        majSituation();
        formulaire.reinitialiserValidation();
        formulaire.marquerPropre();
    }

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        selectMembre.setLibelle(m -> Formats.nomComplet(m.getPrenom(), m.getNom()));
        selectMembre.setDescription(m -> m.getNumeroMembre()
                + (m.getTelephone() == null || m.getTelephone().isBlank() ? "" : " · " + m.getTelephone()));
        selectMembre.setElements(membreDAO.listerTout());

        abonnementDAO.mettreAJourStatutsExpirés();
        tousLesAbonnements = abonnementDAO.listerTout();
        Selects.configurer(comboAbonnement,
                a -> Formats.capitaliser(a.getType()) + " · " + Formats.montant(a.getPrix()),
                a -> Formats.echeance(a.getDateFin(), LocalDate.now()));
        comboAbonnement.setDisable(true);

        comboModePaiement.getItems().setAll(
                ModePaiement.ESPECES.getCode(),
                ModePaiement.WAVE.getCode(),
                ModePaiement.ORANGE_MONEY.getCode(),
                ModePaiement.MTN_MOBILE_MONEY.getCode(),
                ModePaiement.CARTE_BANCAIRE.getCode());
        Selects.configurer(comboModePaiement, Formats::modePaiement);
        comboModePaiement.valueProperty().addListener((obs, ancien, nouveau) -> {
            majPaiementOperateur();
        });

        comboStatut.getItems().setAll(STATUT_VALIDE, STATUT_EN_ATTENTE);
        Selects.configurer(comboStatut, code -> STATUT_EN_ATTENTE.equals(code)
                ? "En attente de confirmation" : "Encaissé (validé)");
        comboStatut.setValue(STATUT_VALIDE);

        Selects.configurer(saisieDate);
        saisieDate.setValue(LocalDate.now());
        champReference.setLongueurMax(60);

        // Quand on choisit un membre, on ne propose que SES abonnements actifs.
        selectMembre.valeurProperty().addListener((obs, ancien, membre) -> {
            comboAbonnement.getItems().clear();
            comboAbonnement.setValue(null);
            saisieMontant.setMontant(null);
            if (membre == null) {
                comboAbonnement.setDisable(true);
                majSituation();
                return;
            }
            abonnementDAO.mettreAJourStatutsExpirés();
            List<Abonnement> abonnementsDuMembre = abonnementDAO.listerActifsParMembre(membre.getId());
            if (abonnementsDuMembre.isEmpty()) {
                abonnementsDuMembre = tousLesAbonnements.stream()
                        .filter(a -> a.getMembreId() == membre.getId())
                        .filter(a -> "ACTIF".equalsIgnoreCase(a.getStatut()))
                        .toList();
            }
            comboAbonnement.getItems().setAll(abonnementsDuMembre);
            comboAbonnement.setDisable(abonnementsDuMembre.isEmpty());
            comboAbonnement.setPromptText(abonnementsDuMembre.isEmpty()
                    ? "Aucun abonnement actif" : "Choisir l'abonnement…");
            if (abonnementsDuMembre.size() == 1) {
                comboAbonnement.setValue(abonnementsDuMembre.get(0));
            }
            // Evaluation APRES la mise a jour des abonnements : un adherent sans
            // abonnement actif est une information bloquante, dite tout de suite
            // et au bon endroit ; elle disparait si l'on choisit un autre adherent.
            champMembre.valider();
            majSituation();
        });

        // Quand on choisit l'abonnement, on pre-remplit le montant et la reference.
        comboAbonnement.valueProperty().addListener((obs, ancien, abonnement) -> {
            if (abonnement != null) {
                saisieMontant.setMontant(Math.round(abonnement.getPrix()));
                if (saisieReference.getText() == null || saisieReference.getText().isBlank()) {
                    saisieReference.setText(genererReference(abonnement));
                }
            }
            majSituation();
            majPaiementOperateur();
        });

        saisieMontant.texteProperty().addListener((obs, ancien, nouveau) -> majPaiementOperateur());
        saisieReference.textProperty().addListener((obs, ancien, nouveau) -> majPaiementOperateur());

        champMembre.setRegle(() -> {
            if (selectMembre.getValeur() == null) {
                return "Choisissez l'adhérent qui règle.";
            }
            return comboAbonnement.getItems().isEmpty()
                    ? "Cet adhérent n'a aucun abonnement actif : créez ou renouvelez d'abord son abonnement."
                    : null;
        });

        champAbonnement.setRegle(() -> comboAbonnement.getItems().isEmpty() ? null
                : Regles.requis(comboAbonnement.getValue(), "Choisissez l'abonnement réglé."));
        champMontant.setRegle(() -> Regles.premiere(
                Regles.requis(saisieMontant.getMontant(), "Indiquez le montant encaissé."),
                Regles.montant(saisieMontant.getMontant(), 100, MONTANT_MAX)));
        champMode.setRegle(() -> Regles.requis(comboModePaiement.getValue(), "Choisissez le mode de paiement."));
        champDate.setRegle(() -> Regles.requis(saisieDate.getValue(), "Indiquez la date du règlement."));
        champStatut.setRegle(() -> Regles.requis(comboStatut.getValue(), "Choisissez le statut du règlement."));

        barreActions.suivre(formulaire.modifieProperty());
        formulaire.marquerPropre();
    }

    private void majSituation() {
        Abonnement abonnement = comboAbonnement.getValue();
        Membre membre = selectMembre.getValeur();
        if (abonnement == null || membre == null) {
            labelSituation.setText("");
            labelSituation.setManaged(false);
            return;
        }
        double dejaEncaisse = paiementDAO.listerParMembre(membre.getId()).stream()
                .filter(p -> p.getAbonnementId() == abonnement.getId())
                .filter(p -> STATUT_VALIDE.equalsIgnoreCase(p.getStatut()))
                .filter(p -> existant == null || p.getId() != existant.getId())
                .mapToDouble(Paiement::getMontant)
                .sum();
        double prix = abonnement.getPrix();
        double reste = Math.max(0, prix - dejaEncaisse);
        String complement = reste <= 0.5 ? "abonnement soldé" : "reste " + Formats.montant(reste);
        labelSituation.setText("Prix : " + Formats.montant(prix)
                + "   ·   déjà encaissé : " + Formats.montant(dejaEncaisse)
                + "   ·   " + complement);
        labelSituation.setManaged(true);
    }

    private void majPaiementOperateur() {
        String code = comboModePaiement.getValue();
        if (code == null || ModePaiement.fromCode(code).isCash()) {
            masquerZonePaiement();
            if (mode == Mode.NOUVEAU) {
                comboStatut.setValue(STATUT_VALIDE);
            }
            return;
        }

        OperateurPaiement operateur = OperateurPaiementService.getForCode(code);
        if (operateur == null) {
            masquerZonePaiement();
            return;
        }

        reinitialiserFacture();
        if (mode == Mode.NOUVEAU) {
            comboStatut.setValue(STATUT_EN_ATTENTE);
        }
        afficherOperateur(operateur);

        if (payDunyaConfig.estConfigure()) {
            labelLienPaiementTitre.setText("Lien de paiement sécurisé PayDunya");
            labelLienPaiement.setText("Cliquez sur « Ouvrir le paiement » pour générer le lien.");
            labelNotePaiement.setText("Paiement réel via PayDunya ("
                    + ("live".equals(payDunyaConfig.mode()) ? "production" : "test")
                    + "). Le client règle sur la page sécurisée, puis cliquez sur « Vérifier le paiement ».");
            imageQrPaiement.setImage(null);
        } else {
            try {
                String url = PaiementDemoServeur.urlPaiement(
                        operateur.modePaiement(), montantCourant(), referenceCourante(), membreCourant());
                labelLienPaiementTitre.setText("Lien de la page de démonstration");
                labelLienPaiement.setText(url);
                labelNotePaiement.setText("PayDunya n'est pas configuré : démonstration locale, "
                        + "aucun paiement réel. Scannez le QR ou cliquez sur « Ouvrir le paiement », "
                        + "puis sur « Vérifier le paiement ».");
                imageQrPaiement.setImage(QRCodeUtil.generer(url, 180));
                boutonVerifierPaiement.setVisible(true);
                boutonVerifierPaiement.setManaged(true);
                boutonVerifierPaiement.setDisable(false);
            } catch (IOException e) {
                masquerZonePaiement();
                Toast.erreur(boutonOuvrirPaiement,
                        "La page de démonstration n'a pas pu démarrer : " + e.getMessage());
                return;
            }
        }

        zonePaiementOperateur.setVisible(true);
        zonePaiementOperateur.setManaged(true);
    }

    private void afficherOperateur(OperateurPaiement operateur) {
        labelBadgeOperateur.setText("");
        labelBadgeOperateur.setGraphic(null);
        if (operateur.logo() != null && !operateur.logo().isBlank()) {
            var resource = getClass().getResource(operateur.logo());
            if (resource != null) {
                Image imageOperateur = new Image(resource.toExternalForm(), 90, 90, true, true, true);
                ImageView vueLogo = new ImageView(imageOperateur);
                vueLogo.setPreserveRatio(true);
                vueLogo.setFitWidth(90);
                vueLogo.setFitHeight(90);
                labelBadgeOperateur.setGraphic(vueLogo);
            } else {
                labelBadgeOperateur.setText(operateur.modePaiement().getLibelle());
            }
        }
        labelBadgeOperateur.setStyle("-fx-background-color: transparent; -fx-padding: 0; -fx-border-width: 0;");
        labelNomOperateur.setText(operateur.libelle());
    }

    private void masquerZonePaiement() {
        zonePaiementOperateur.setVisible(false);
        zonePaiementOperateur.setManaged(false);
        reinitialiserFacture();
        labelLienPaiement.setText("");
    }

    private void reinitialiserFacture() {
        boolean factureExistait = tokenPaiementEnLigne != null;
        generationFacture++;
        urlPaiementEnLigne = null;
        tokenPaiementEnLigne = null;
        paiementEnLigneConfirme = false;
        creationFactureEnCours = false;
        imageQrPaiement.setImage(null);
        boutonVerifierPaiement.setVisible(false);
        boutonVerifierPaiement.setManaged(false);
        boutonVerifierPaiement.setDisable(false);
        recuPaiementUrl = null;
        factureLocale = false;
        derniereFacture = null;
        afficherBoutonFacture(false);
        afficherStatut("", false);
        if (factureExistait && comboStatut != null && STATUT_VALIDE.equals(comboStatut.getValue())) {
            comboStatut.setValue(STATUT_EN_ATTENTE);
        }
    }

    private String referenceCourante() {
        if (saisieReference.getText() != null && !saisieReference.getText().isBlank()) {
            return saisieReference.getText().trim();
        }
        return genererReference(comboAbonnement.getValue());
    }

    private long montantCourant() {
        Long montant = saisieMontant.getMontant();
        if (montant != null) {
            return montant;
        }
        return comboAbonnement.getValue() == null ? 0L : Math.round(comboAbonnement.getValue().getPrix());
    }

    private String membreCourant() {
        Membre membre = selectMembre.getValeur();
        return membre == null ? "inconnu" : Formats.nomComplet(membre.getPrenom(), membre.getNom());
    }

    private enum ActionLien {
        GENERER, OUVRIR, COPIER
    }

    @FXML
    private void onGenererQr(ActionEvent event) {
        if (payDunyaConfig.estConfigure()) {
            genererFacture(ActionLien.GENERER);
        } else {
            majPaiementOperateur();
        }
    }

    @FXML
    private void onOuvrirPaiement(ActionEvent event) {
        if (payDunyaConfig.estConfigure()) {
            if (urlPaiementEnLigne == null || urlPaiementEnLigne.isBlank()) {
                genererFacture(ActionLien.OUVRIR);
                return;
            }
            ouvrirNavigateur(urlPaiementEnLigne);
            return;
        }
        ouvrirNavigateur(labelLienPaiement.getText());
    }

    @FXML
    private void onCopierLien(ActionEvent event) {
        if (payDunyaConfig.estConfigure()) {
            if (urlPaiementEnLigne == null || urlPaiementEnLigne.isBlank()) {
                genererFacture(ActionLien.COPIER);
                return;
            }
            copierLien(urlPaiementEnLigne);
            return;
        }
        copierLien(labelLienPaiement.getText());
    }

    private void genererFacture(ActionLien action) {
        if (creationFactureEnCours) {
            return;
        }
        Membre membre = selectMembre.getValeur();
        Abonnement abonnement = comboAbonnement.getValue();
        Long montant = saisieMontant.getMontant();
        if (membre == null || abonnement == null || montant == null || montant <= 0) {
            Toast.erreur(boutonOuvrirPaiement,
                    "Choisissez l'adhérent, l'abonnement et un montant valide avant de générer le lien.");
            return;
        }

        Paiement paiement = new Paiement();
        paiement.setMembreId(membre.getId());
        paiement.setAbonnementId(abonnement.getId());
        paiement.setMontant(montant);
        paiement.setModePaiement(comboModePaiement.getValue());
        paiement.setReference(referenceCourante());
        paiement.setDatePaiement(LocalDateTime.now());
        paiement.setStatut(STATUT_EN_ATTENTE);

        ModePaiement mode = ModePaiement.fromCode(comboModePaiement.getValue());
        long generation = ++generationFacture;
        creationFactureEnCours = true;
        boutonGenererQr.setDisable(true);
        boutonOuvrirPaiement.setDisable(true);
        boutonCopierLien.setDisable(true);
        labelLienPaiement.setText("Génération du lien de paiement…");
        afficherStatut("Génération de la facture PayDunya…", true);

        Task<PayDunyaClient.Facture> tache = new Task<>() {
            @Override
            protected PayDunyaClient.Facture call() throws Exception {
                return payDunya.creerFacture(paiement, membre, mode);
            }
        };
        tache.setOnSucceeded(e -> {
            if (generation != generationFacture) {
                return;
            }
            creationFactureEnCours = false;
            boutonGenererQr.setDisable(false);
            boutonOuvrirPaiement.setDisable(false);
            boutonCopierLien.setDisable(false);
            PayDunyaClient.Facture facture = tache.getValue();
            urlPaiementEnLigne = facture.url();
            tokenPaiementEnLigne = facture.token();
            paiementEnLigneConfirme = false;
            labelLienPaiement.setText(facture.url());
            imageQrPaiement.setImage(QRCodeUtil.generer(facture.url(), 180));
            afficherStatut("Facture créée. En attente du règlement.", true);
            boutonVerifierPaiement.setVisible(true);
            boutonVerifierPaiement.setManaged(true);
            boutonVerifierPaiement.setDisable(false);
            Toast.info(boutonOuvrirPaiement, "Lien de paiement généré.");
            if (action == ActionLien.OUVRIR) {
                ouvrirNavigateur(facture.url());
            } else if (action == ActionLien.COPIER) {
                copierLien(facture.url());
            }
        });
        tache.setOnFailed(e -> {
            if (generation != generationFacture) {
                return;
            }
            creationFactureEnCours = false;
            boutonGenererQr.setDisable(false);
            boutonOuvrirPaiement.setDisable(false);
            boutonCopierLien.setDisable(false);
            urlPaiementEnLigne = null;
            tokenPaiementEnLigne = null;
            labelLienPaiement.setText("Le lien n'a pas pu être généré.");
            afficherStatut("Échec de la génération.", true);
            Toast.erreur(boutonOuvrirPaiement, messageLisible(tache.getException()));
        });
        Thread fil = new Thread(tache, "gymfit-paydunya-facture");
        fil.setDaemon(true);
        fil.start();
    }

    @FXML
    private void onVerifierPaiement(ActionEvent event) {
        if (!payDunyaConfig.estConfigure()) {
            confirmerPaiementSimule();
            return;
        }
        if (tokenPaiementEnLigne == null || tokenPaiementEnLigne.isBlank()) {
            Toast.info(boutonVerifierPaiement, "Générez d'abord le lien de paiement.");
            return;
        }
        long generation = generationFacture;
        String token = tokenPaiementEnLigne;
        Paiement paiement = new Paiement();
        paiement.setMembreId(selectMembre.getValeur() == null
                ? 0 : selectMembre.getValeur().getId());
        paiement.setAbonnementId(comboAbonnement.getValue() == null
                ? 0 : comboAbonnement.getValue().getId());
        paiement.setMontant(montantCourant());
        paiement.setModePaiement(comboModePaiement.getValue());
        paiement.setReference(referenceCourante());
        paiement.setTokenPaydunya(token);
        boutonVerifierPaiement.setDisable(true);
        afficherStatut("Vérification du paiement…", true);

        Task<PayDunyaClient.Statut> tache = new Task<>() {
            @Override
            protected PayDunyaClient.Statut call() throws Exception {
                return payDunya.confirmerPour(paiement);
            }
        };
        tache.setOnSucceeded(e -> {
            if (generation != generationFacture) {
                return;
            }
            boutonVerifierPaiement.setDisable(false);
            appliquerStatut(tache.getValue());
        });
        tache.setOnFailed(e -> {
            if (generation != generationFacture) {
                return;
            }
            boutonVerifierPaiement.setDisable(false);
            afficherStatut("Vérification impossible.", true);
            Toast.erreur(boutonVerifierPaiement, messageLisible(tache.getException()));
        });
        Thread fil = new Thread(tache, "gymfit-paydunya-verification");
        fil.setDaemon(true);
        fil.start();
    }

    private void confirmerPaiementSimule() {
        long montant = montantCourant();
        if (montant <= 0) {
            Toast.erreur(boutonVerifierPaiement, "Indiquez un montant valide avant de confirmer le paiement.");
            return;
        }
        OperateurPaiement operateur = OperateurPaiementService.getForCode(comboModePaiement.getValue());
        boolean paye = SimulationPaiement.confirmer(boutonVerifierPaiement, operateur, montant,
                membreCourant(), referenceCourante());
        if (!paye) {
            return;
        }
        paiementEnLigneConfirme = false;
        factureLocale = false;
        recuPaiementUrl = null;
        comboStatut.setValue(STATUT_EN_ATTENTE);
        afficherStatut("Simulation terminée : aucun paiement réel n'a été validé. "
                + "Configurez PayDunya pour enregistrer un paiement en ligne.", true);
        Toast.info(boutonVerifierPaiement,
                "Simulation uniquement. Aucun paiement ne sera enregistré comme encaissé.");
        boutonVerifierPaiement.setVisible(false);
        boutonVerifierPaiement.setManaged(false);
        afficherBoutonFacture(false);
    }

    @FXML
    private void onVoirFacture(ActionEvent event) {
        if (derniereFacture != null) {
            FactureDialogue.afficher(boutonVoirFacture, derniereFacture, factureService, null);
            return;
        }
        if (factureLocale) {
            Membre membre = selectMembre.getValeur();
            long montant = montantCourant();
            FactureDetail apercu = FactureDetail.builder()
                    .numero("SIM-" + referenceCourante())
                    .dateEmission(LocalDate.now())
                    .type(TypeFacture.FACTURE_ABONNEMENT)
                    .statut(StatutFacture.PAYEE)
                    .adherent(new FactureDetail.AdherentInfo(
                            membreCourant(),
                            membre == null ? "" : membre.getNumeroMembre(),
                            membre == null ? "" : membre.getTelephone()))
                    .paiement(new FactureDetail.PaiementInfo(
                            ModePaiement.fromCode(comboModePaiement.getValue()), referenceCourante()))
                    .lignes(List.of(LigneFacture.nouvelle(
                            "Règlement d'abonnement", "Paiement simulé", 1, montant)))
                    .sousTotal(montant)
                    .total(montant)
                    .build();
            FactureDialogue.afficher(boutonVoirFacture, apercu, null, null);
            return;
        }
        Toast.info(boutonVoirFacture, "La facture n'est pas encore disponible.");
    }

    private void afficherBoutonFacture(boolean visible) {
        boutonVoirFacture.setVisible(visible);
        boutonVoirFacture.setManaged(visible);
    }

    private void appliquerStatut(PayDunyaClient.Statut statut) {
        String valeur = statut.statut() == null ? "" : statut.statut().toUpperCase(Locale.ROOT);
        switch (valeur) {
            case "COMPLETED" -> {
                long attendu = montantCourant();
                if (statut.montant() != attendu
                        || !referenceCourante().equals(statut.reference())) {
                    paiementEnLigneConfirme = false;
                    comboStatut.setValue(STATUT_EN_ATTENTE);
                    String message = statut.montant() != attendu
                            ? "Montant payé (" + Formats.montant(statut.montant())
                                    + ") différent du montant saisi (" + Formats.montant(attendu) + ")."
                            : "La référence confirmée par PayDunya ne correspond pas à ce paiement.";
                    afficherStatut(message + " Paiement non validé.", true);
                    Toast.erreur(boutonVerifierPaiement, message);
                    return;
                }
                paiementEnLigneConfirme = true;
                comboStatut.setValue(STATUT_VALIDE);
                recuPaiementUrl = statut.recuUrl() == null ? null : statut.recuUrl().trim();
                String payeur = membreCourant();
                afficherStatut("Membre payé : " + payeur + " — " + Formats.montant(statut.montant())
                        + ". Le règlement peut être enregistré.", true);
                Toast.succes(boutonVerifierPaiement,
                        "Membre payé : " + payeur + " (" + Formats.montant(statut.montant()) + ").");
                boutonVerifierPaiement.setVisible(false);
                boutonVerifierPaiement.setManaged(false);
                afficherBoutonFacture(recuPaiementUrl != null && !recuPaiementUrl.isBlank());
            }
            case "PENDING" -> {
                paiementEnLigneConfirme = false;
                comboStatut.setValue(STATUT_EN_ATTENTE);
                afficherStatut("Paiement en attente de confirmation par le client.", true);
                Toast.info(boutonVerifierPaiement, "Le paiement est encore en attente.");
            }
            case "CANCELLED", "CANCELED" -> {
                paiementEnLigneConfirme = false;
                comboStatut.setValue(STATUT_EN_ATTENTE);
                afficherStatut("Paiement annulé" + suffixeEchec(statut) + ".", true);
                Toast.erreur(boutonVerifierPaiement, "Le paiement a été annulé.");
            }
            case "FAILED" -> {
                paiementEnLigneConfirme = false;
                comboStatut.setValue(STATUT_EN_ATTENTE);
                afficherStatut("Paiement échoué" + suffixeEchec(statut) + ".", true);
                Toast.erreur(boutonVerifierPaiement, "Le paiement a échoué.");
            }
            default -> afficherStatut("Statut PayDunya : " + valeur + ".", true);
        }
    }

    private static String suffixeEchec(PayDunyaClient.Statut statut) {
        return statut.messageEchec() == null || statut.messageEchec().isBlank()
                ? "" : " : " + statut.messageEchec();
    }

    private void afficherStatut(String texte, boolean visible) {
        labelStatutPaiement.setText(texte == null ? "" : texte);
        labelStatutPaiement.setVisible(visible);
        labelStatutPaiement.setManaged(visible);
    }

    private void ouvrirNavigateur(String url) {
        if (url == null || url.isBlank()) {
            return;
        }
        try {
            Desktop.getDesktop().browse(new URI(url));
        } catch (Exception e) {
            Toast.erreur(boutonOuvrirPaiement,
                    "Impossible d'ouvrir le lien. Copiez-le et ouvrez-le dans votre navigateur.");
        }
    }

    private void copierLien(String url) {
        if (url == null || url.isBlank()) {
            return;
        }
        javafx.scene.input.Clipboard clipboard = javafx.scene.input.Clipboard.getSystemClipboard();
        javafx.scene.input.ClipboardContent content = new javafx.scene.input.ClipboardContent();
        content.putString(url);
        clipboard.setContent(content);
        Toast.info(boutonCopierLien, "Lien de paiement copié.");
    }

    private static String messageLisible(Throwable erreur) {
        Throwable cause = erreur;
        while (cause != null && !(cause instanceof PayDunyaException) && cause.getCause() != null) {
            cause = cause.getCause();
        }
        String message = cause == null ? null : cause.getMessage();
        if (message == null || message.isBlank()) {
            return "PayDunya n'a pas répondu. Vérifiez la connexion Internet puis réessayez.";
        }
        return message;
    }

    /** Premier message exploitable de la chaîne d'exceptions, pour les toasts. */
    private static String detailErreur(Throwable erreur) {
        Throwable cause = erreur;
        while (cause != null) {
            String message = cause.getMessage();
            if (message != null && !message.isBlank()) {
                return message;
            }
            cause = cause.getCause();
        }
        return "Erreur inconnue.";
    }

    private static boolean estStatutPaye(String statut) {
        return STATUT_PAYE.equalsIgnoreCase(statut) || STATUT_VALIDE.equalsIgnoreCase(statut);
    }

    private static String genererReference(Abonnement abonnement) {
        return "PAY-" + (abonnement == null ? "GEN" : abonnement.getId()) + "-" + LocalDateTime.now().format(HORODATAGE);
    }

    @FXML
    private void onEnregistrer(ActionEvent event) {
        Membre membre = selectMembre.getValeur();
        Abonnement abonnement = comboAbonnement.getValue();
        Long montant = saisieMontant.getMontant();

        Paiement paiement = mode == Mode.MODIFIER && existant != null ? existant : new Paiement();
        paiement.setMembreId(membre == null ? 0 : membre.getId());
        paiement.setAbonnementId(abonnement == null ? 0 : abonnement.getId());
        paiement.setMontant(montant == null ? 0 : montant);
        paiement.setModePaiement(comboModePaiement.getValue());
        paiement.setStatut(comboStatut.getValue() == null ? STATUT_VALIDE : comboStatut.getValue());

        String reference = saisieReference.getText() == null ? "" : saisieReference.getText().trim();
        if (reference.isBlank()) {
            reference = abonnement == null
                    ? "PAY-" + LocalDateTime.now().format(HORODATAGE)
                    : genererReference(abonnement);
        }
        paiement.setReference(reference);
        paiement.setTokenPaydunya(tokenPaiementEnLigne);
        paiement.setUrlPaydunya(urlPaiementEnLigne);

        LocalDate jour = saisieDate.getValue() == null ? LocalDate.now() : saisieDate.getValue();
        paiement.setDatePaiement(LocalDateTime.of(jour, LocalTime.now()));

        boolean modification = mode == Mode.MODIFIER;
        boolean enLigne = !ModePaiement.fromCode(comboModePaiement.getValue()).isCash();
        if (modification && existant != null
                && (estStatutPaye(existant.getStatut())
                        || !isBlank(existant.getTokenPaydunya())
                        || !ModePaiement.fromCode(existant.getModePaiement()).isCash())) {
            Toast.erreur(boutonEnregistrer,
                    "Un paiement encaissé ou en ligne ne peut pas être modifié.");
            return;
        }

        if (enLigne && !payDunyaConfig.estConfigure()) {
            Toast.erreur(boutonEnregistrer,
                    "PayDunya n'est pas configuré. Une simulation ne peut pas être enregistrée comme paiement.");
            return;
        }
        if (payDunyaConfig.estConfigure() && !modification && enLigne
                && STATUT_VALIDE.equals(paiement.getStatut())
                && (tokenPaiementEnLigne == null || tokenPaiementEnLigne.isBlank())) {
            Toast.erreur(boutonEnregistrer,
                    "Générez et vérifiez une facture PayDunya avant de valider ce paiement.");
            return;
        }

        boolean paiementEnLigneValide = enLigne && estStatutPaye(paiement.getStatut());
        if (paiementEnLigneValide
                && (tokenPaiementEnLigne == null || tokenPaiementEnLigne.isBlank()
                        || urlPaiementEnLigne == null || urlPaiementEnLigne.isBlank())) {
            Toast.erreur(boutonEnregistrer,
                    "Le lien PayDunya de ce paiement est absent. Générez une nouvelle facture.");
            return;
        }

        formulaire.soumettre(boutonEnregistrer, "Enregistrement…",
                () -> {
                    PayDunyaClient.Statut confirmation = null;
                    if (paiementEnLigneValide) {
                        confirmation = payDunya.confirmerPour(paiement);
                        if (!confirmation.estPaye()) {
                            throw new PayDunyaException(
                                    "Le paiement n'est pas confirmé par PayDunya (statut : "
                                            + confirmation.statut() + "). Cliquez sur « Vérifier le paiement » "
                                            + "ou choisissez « En attente de confirmation ».");
                        }
                        paiement.setStatut(STATUT_PAYE);
                    }
                    if (modification) {
                        paiementService.modifierEnAttente(paiement);
                    } else if (confirmation != null) {
                        paiementService.enregistrerConfirmePayDunya(paiement, confirmation);
                    } else {
                        paiementService.enregistrer(paiement);
                    }
                    if (!estStatutPaye(paiement.getStatut())) {
                        return new ResultatEnregistrement(true, null, null, null);
                    }
                    FactureDetail facture;
                    try {
                        facture = factureService.creerPourPaiement(paiement);
                    } catch (RuntimeException e) {
                        return new ResultatEnregistrement(true, null, null, detailErreur(e));
                    }
                    Path pdf = null;
                    String erreurFacture = null;
                    try {
                        pdf = new FacturePdfService().exporter(facture);
                        factureService.enregistrerCheminPdf(facture.getId(), pdf.toString());
                    } catch (IOException | RuntimeException e) {
                        erreurFacture = detailErreur(e);
                    }
                    return new ResultatEnregistrement(true, facture, pdf, erreurFacture);
                },
                resultat -> {
                    if (!resultat.enregistre()) {
                        formulaire.afficherErreur("Impossible d'enregistrer le paiement",
                                "La base de données a refusé l'opération. "
                                        + "Vérifiez l'abonnement choisi puis réessayez.");
                        return;
                    }
                    formulaire.marquerPropre();
                    derniereFacture = resultat.facture();
                    String nom = membre == null ? "l'adhérent"
                            : Formats.nomComplet(membre.getPrenom(), membre.getNom());
                    String message = "Paiement de " + Formats.montant(paiement.getMontant())
                            + (modification ? " modifié pour " : " enregistré pour ") + nom + ".";
                    if (!estStatutPaye(paiement.getStatut())) {
                        Toast.succes(boutonEnregistrer, message
                                + " La facture sera émise après validation du paiement.");
                        if (shell != null) shell.retour();
                        return;
                    }
                    FactureDetail facture = resultat.facture();
                    if (facture == null) {
                        Toast.erreur(boutonEnregistrer, message
                                + " Le paiement est enregistré, mais la facture n'a pas pu être créée : "
                                + resultat.erreurFacture());
                    } else if (resultat.facturePdf() != null) {
                        Toast.succes(boutonEnregistrer,
                                message + " Reçu PDF : " + resultat.facturePdf());
                    } else {
                        Toast.succes(boutonEnregistrer, message
                                + " Facture " + facture.getNumero() + ".");
                    }
                    if (shell != null) shell.retour();
                },
                erreur -> {
                    if (estErreurPayDunya(erreur)) {
                        formulaire.afficherErreur("Paiement non confirmé", messageLisible(erreur));
                    } else {
                        formulaire.afficherErreur("Impossible d'enregistrer le paiement",
                                "La base de données ne répond pas. Vos informations sont conservées : "
                                        + "réessayez dans un instant.");
                    }
                });
    }

    private static boolean isBlank(String valeur) {
        return valeur == null || valeur.isBlank();
    }

    private static boolean estErreurPayDunya(Throwable erreur) {
        Throwable cause = erreur;
        while (cause != null) {
            if (cause instanceof PayDunyaException) {
                return true;
            }
            cause = cause.getCause();
        }
        return false;
    }

    @FXML
    private void onAnnuler(ActionEvent event) {
        if (aDesModificationsNonEnregistrees() && !Dialogue.confirmer(boutonEnregistrer, Dialogue.Ton.DANGER,
                "Quitter sans enregistrer ?",
                "Le paiement en cours de saisie ne sera pas enregistré.",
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
