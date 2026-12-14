package com.sallesport.controller;

import java.awt.Desktop;
import java.net.URI;
import java.net.URL;
import java.time.LocalDate;
import java.util.List;
import java.util.ResourceBundle;
import java.util.UUID;
import java.util.function.Function;

import com.sallesport.dao.AbonnementDAO;
import com.sallesport.dao.MembreDAO;
import com.sallesport.dao.PaiementDAO;
import com.sallesport.exception.AppException;
import com.sallesport.model.Abonnement;
import com.sallesport.model.Membre;
import com.sallesport.model.Paiement;
import com.sallesport.payment.ModePaiement;
import com.sallesport.payment.paydunya.PayDunyaClient;
import com.sallesport.payment.paydunya.PayDunyaConfig;
import com.sallesport.payment.paydunya.PayDunyaException;
import com.sallesport.service.AbonnementService;
import com.sallesport.shell.ShellController;
import com.sallesport.shell.VueAvecSaisie;
import com.sallesport.shell.VueGymFit;
import com.sallesport.shell.VueParametre;
import com.sallesport.ui.form.BarreActions;
import com.sallesport.ui.form.Champ;
import com.sallesport.ui.form.ChampMontant;
import com.sallesport.ui.form.Formulaire;
import com.sallesport.ui.form.Regles;
import com.sallesport.ui.form.SectionFormulaire;
import com.sallesport.ui.form.SelectRecherche;
import com.sallesport.ui.form.Selects;
import com.sallesport.ui.format.Formats;
import com.sallesport.ui.overlay.Dialogue;
import com.sallesport.ui.overlay.Toast;

import javafx.concurrent.Task;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;

public class AjouterAbonnementController implements Initializable, VueGymFit, VueParametre, VueAvecSaisie {

    public enum Mode { NOUVEAU, MODIFIER, RENOUVELER }

    public record Donnee(Mode mode, Abonnement abonnement) { }

    private record ResultatEnregistrement(boolean enregistre, Abonnement abonnement,
                                          String urlPaiement) { }

    private record Tarif(String type, int jours, long prix) { }

    private static final List<Tarif> TARIFS = List.of(
            new Tarif("JOURNALIER", 1, 1_000),
            new Tarif("HEBDOMADAIRE", 7, 5_000),
            new Tarif("MENSUEL", 30, 15_000),
            new Tarif("TRIMESTRIEL", 90, 40_000),
            new Tarif("SEMESTRIEL", 180, 75_000),
            new Tarif("ANNUEL", 365, 150_000));

    private static final String TYPE_DEFAUT = "MENSUEL";
    private static final List<String> STATUTS = List.of("ACTIF", "SUSPENDU",
            Abonnement.EN_ATTENTE_PAIEMENT, Abonnement.EN_ATTENTE_ACTIVATION);

    private static final long PRIX_MAX = 5_000_000;

    @FXML private Formulaire formulaire;
    @FXML private BarreActions barreActions;
    @FXML private Button boutonEnregistrer;
    @FXML private Label labelTitre;
    @FXML private Label labelDescription;
    @FXML private Champ champMembre;
    @FXML private Champ champType;
    @FXML private Champ champPrix;
    @FXML private Champ champDebut;
    @FXML private Champ champFin;
    @FXML private Champ champPaiement;
    @FXML private Champ champStatut;
    @FXML private SectionFormulaire sectionPaiement;
    @FXML private SectionFormulaire sectionStatut;
    @FXML private SelectRecherche<Membre> selectMembre;
    @FXML private ComboBox<String> comboType;
    @FXML private ChampMontant saisiePrix;
    @FXML private DatePicker saisieDebut;
    @FXML private DatePicker saisieFin;
    @FXML private ComboBox<ModePaiement> comboPaiement;
    @FXML private ComboBox<String> comboStatut;

    private final MembreDAO membreDAO = new MembreDAO();
    private final AbonnementDAO abonnementDAO = new AbonnementDAO();
    private final PaiementDAO paiementDAO = new PaiementDAO();
    private final AbonnementService abonnementService =
            new AbonnementService(abonnementDAO, paiementDAO);
    private final PayDunyaConfig payDunyaConfig = PayDunyaConfig.depuisEnvironnement();
    private final PayDunyaClient payDunya = new PayDunyaClient(payDunyaConfig);

    private ShellController shell;

    private Mode mode = Mode.NOUVEAU;
    private Abonnement existant;
    private boolean remplissage;
    private boolean membresCharges;
    private int generationChargementMembres;

    @Override
    public void setShell(ShellController shell) {
        this.shell = shell;
    }

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        selectMembre.setLibelle(m -> Formats.nomComplet(m.getPrenom(), m.getNom()));
        selectMembre.setDescription(m -> m.getNumeroMembre()
                + (m.getTelephone() == null || m.getTelephone().isBlank() ? "" : " · " + m.getTelephone()));

        comboType.getItems().setAll(TARIFS.stream().map(Tarif::type).toList());
        Selects.configurer(comboType, Formats::capitaliser);

        comboPaiement.getItems().setAll(ModePaiement.values());
        Selects.configurer(comboPaiement, ModePaiement::getLibelle);
        comboPaiement.setValue(ModePaiement.ESPECES);

        comboStatut.getItems().setAll(STATUTS);
        Selects.configurer(comboStatut, Formats::capitaliser);
        comboStatut.setValue("ACTIF");

        Selects.configurer(saisieDebut);
        Selects.configurer(saisieFin);

        // La formule fixe la duree et le tarif de reference.
        comboType.valueProperty().addListener((obs, ancien, type) -> {
            if (remplissage || type == null) {
                return;
            }
            Tarif tarif = tarifDe(type);
            saisiePrix.setMontant(tarif.prix());
            recalculerFin(tarif);
        });

        // La periode se deduit du debut et de la formule.
        saisieDebut.valueProperty().addListener((obs, ancien, debut) -> {
            if (remplissage || debut == null) {
                return;
            }
            recalculerFin(tarifDe(comboType.getValue()));
        });

        selectMembre.valeurProperty().addListener((obs, ancien, membre) -> champMembre.valider());

        champMembre.setRegle(() -> selectMembre.getValeur() == null
                ? "Choisissez l'adhérent à abonner." : null);
        champType.setRegle(() -> Regles.requis(comboType.getValue(), "Choisissez la formule."));
        champPrix.setRegle(() -> Regles.premiere(
                Regles.requis(saisiePrix.getMontant(), "Indiquez le prix de l'abonnement."),
                Regles.montant(saisiePrix.getMontant(), 100, PRIX_MAX)));
        champDebut.setRegle(() -> Regles.requis(saisieDebut.getValue(), "Indiquez le début de la période."));
        champFin.setRegle(() -> Regles.premiere(
                Regles.requis(saisieFin.getValue(), "Indiquez la fin de la période."),
                saisieDebut.getValue() != null && saisieFin.getValue() != null
                        && saisieFin.getValue().isBefore(saisieDebut.getValue())
                                ? "La fin ne peut pas précéder le début."
                                : null));
        champPaiement.setRegle(() -> mode == Mode.MODIFIER
                ? null
                : Regles.requis(comboPaiement.getValue(),
                        "Choisissez le mode de paiement."));
        champStatut.setRegle(() -> Regles.requis(comboStatut.getValue(), "Choisissez le statut."));

        barreActions.suivre(formulaire.modifieProperty());

        remplissage = true;
        comboType.setValue(TYPE_DEFAUT);
        saisiePrix.setMontant(tarifDe(TYPE_DEFAUT).prix());
        saisieDebut.setValue(LocalDate.now());
        recalculerFin(tarifDe(TYPE_DEFAUT));
        remplissage = false;

        formulaire.marquerPropre();
        chargerMembres();
    }

    /** Les adhérents sont lus hors du fil JavaFX, jamais pendant l'affichage. */
    private void chargerMembres() {
        int generation = ++generationChargementMembres;
        Mode modeChargement = mode;
        membresCharges = false;
        Task<List<Membre>> tache = new Task<>() {
            @Override
            protected List<Membre> call() {
                return modeChargement == Mode.NOUVEAU
                        ? membreDAO.listerDisponiblesPourAbonnement()
                        : membreDAO.listerTout();
            }
        };
        tache.setOnSucceeded(e -> {
            if (generation != generationChargementMembres) {
                return;
            }
            membresCharges = true;
            List<Membre> membres = tache.getValue() == null ? List.of() : tache.getValue();
            selectMembre.setElements(membres);
            selectMembre.setPromptText(modeChargement == Mode.NOUVEAU && membres.isEmpty()
                    ? "Aucun adhérent disponible" : "Choisir un adhérent");
            if (existant != null) {
                appliquerDonnee();
            }
        });
        tache.setOnFailed(e -> {
            if (generation == generationChargementMembres) {
                Toast.erreur(formulaire,
                        "Impossible de charger la liste des adhérents : la base de données ne répond pas.");
            }
        });
        Thread fil = new Thread(tache, "gymfit-abonnement-membres");
        fil.setDaemon(true);
        fil.start();
    }

    @Override
    public void setDonnee(Object donnee) {
        if (!(donnee instanceof Donnee demande) || demande.abonnement() == null) {
            mode = Mode.NOUVEAU;
            existant = null;
            appliquerLibelles();
            return;
        }
        mode = demande.mode() == null ? Mode.MODIFIER : demande.mode();
        existant = demande.abonnement();
        appliquerLibelles();
        chargerMembres();
    }

    private void appliquerDonnee() {
        if (existant == null || !membresCharges) {
            return;
        }
        remplissage = true;
        Membre membre = membreParId(existant.getMembreId());
        selectMembre.setValeur(membre);
        // Le contrat appartient a un adherent : on ne le deplace pas.
        selectMembre.setDisable(true);
        comboType.setValue(existant.getType());
        saisiePrix.setMontant(Math.round(existant.getPrix()));
        comboStatut.setValue(existant.getStatut() == null ? "ACTIF" : existant.getStatut());

        if (mode == Mode.RENOUVELER) {
            // Le nouveau contrat prend la suite de l'ancien : la date de fin
            // etant incluse, il demarre le lendemain de l'echeance. Si celle-ci
            // est deja passee, il demarre aujourd'hui.
            LocalDate debut = LocalDate.now();
            if (existant.getDateFin() != null && existant.getDateFin().isAfter(LocalDate.now())) {
                debut = existant.getDateFin().plusDays(1);
            }
            saisieDebut.setValue(debut);
            saisieFin.setValue(Abonnement.dateFinPourDuree(
                    debut, tarifDe(existant.getType()).jours()));
            comboStatut.setValue("ACTIF");
            comboPaiement.setValue(ModePaiement.ESPECES);
        } else {
            saisieDebut.setValue(existant.getDateDebut() == null
                    ? LocalDate.now() : existant.getDateDebut());
            saisieFin.setValue(existant.getDateFin());
        }
        remplissage = false;

        appliquerLibelles();
        formulaire.reinitialiserValidation();
        formulaire.marquerPropre();
    }

    private Membre membreParId(int id) {
        for (Membre m : selectMembre.getElements()) {
            if (m.getId() == id) {
                return m;
            }
        }
        return null;
    }

    private void appliquerLibelles() {
        boolean modification = mode == Mode.MODIFIER;
        sectionPaiement.setVisible(!modification);
        sectionPaiement.setManaged(!modification);
        sectionStatut.setVisible(modification);
        sectionStatut.setManaged(modification);

        comboStatut.setDisable(!modification);
        if (mode == Mode.NOUVEAU) {
            labelTitre.setText("Nouvel abonnement");
            labelDescription.setText("Choisissez l'adhérent et la formule : la durée, le prix "
                    + "et le paiement s'ajustent automatiquement.");
            champMembre.setAide(
                    "Seuls les adhérents sans abonnement actif ou en attente sont proposés.");
        } else if (mode == Mode.RENOUVELER) {
            labelTitre.setText("Renouvellement d'abonnement");
            labelDescription.setText("Le renouvellement ouvre un nouveau contrat pour le même adhérent : "
                    + "il prend la suite de l'actuel, et l'ancien reste dans l'historique.");
            // Le champ est verrouille : on dit pourquoi, sinon il a l'air casse.
            champMembre.setAide("Renouveler conserve l'adhérent. Pour un autre adhérent, "
                    + "créez un nouvel abonnement.");
        } else {
            labelTitre.setText("Modification d'abonnement");
            labelDescription.setText(            "Ajustez la formule, le prix ou la période. "
                    + "L'adhérent rattaché ne peut pas être modifié.");
            champMembre.setAide("L'adhérent rattaché ne peut pas être modifié. "
                    + "Créez un nouvel abonnement pour un autre adhérent.");
        }
    }

    private static Tarif tarifDe(String type) {
        if (type != null) {
            for (Tarif tarif : TARIFS) {
                if (tarif.type().equalsIgnoreCase(type)) {
                    return tarif;
                }
            }
        }
        return TARIFS.stream().filter(t -> t.type().equals(TYPE_DEFAUT)).findFirst().orElseThrow();
    }

    private void recalculerFin(Tarif tarif) {
        if (tarif != null && saisieDebut.getValue() != null) {
            // La date de fin est incluse : un abonnement de 30 jours commencé
            // le 1er se termine le 30, pas le 31.
            saisieFin.setValue(Abonnement.dateFinPourDuree(
                    saisieDebut.getValue(), tarif.jours()));
        }
    }

    // ------------------------------------------------------------ enregistrer

    @FXML
    private void onEnregistrer(ActionEvent event) {
        Membre membre = selectMembre.getValeur();
        if (membre == null && existant != null) {
            membre = membreDAO.rechercherParId(existant.getMembreId());
        }
        Abonnement abonnement = new Abonnement();
        if (mode == Mode.MODIFIER) {
            abonnement.setId(existant.getId());
            abonnement.setStatut(comboStatut.getValue());
        } else {
            abonnement.setStatut("ACTIF");
        }
        if (membre != null) {
            abonnement.setMembreId(membre.getId());
        } else if (existant != null) {
            abonnement.setMembreId(existant.getMembreId());
        }
        abonnement.setType(comboType.getValue());
        Long prix = saisiePrix.getMontant();
        abonnement.setPrix(prix == null ? 0 : prix);
        abonnement.setDateDebut(saisieDebut.getValue());
        abonnement.setDateFin(saisieFin.getValue());

        boolean modification = mode == Mode.MODIFIER;
        ModePaiement modePaiement = comboPaiement.getValue();
        Membre membreSelectionne = membre;

        formulaire.soumettre(boutonEnregistrer, "Enregistrement…",
                () -> {
                    if (modification) {
                        return new ResultatEnregistrement(abonnementService.modifier(abonnement),
                                abonnement, null);
                    }
                    AbonnementService.Demande demande = new AbonnementService.Demande(
                            abonnement.getMembreId(),
                            abonnement.getType(),
                            abonnement.getPrix(),
                            abonnement.getDateDebut(),
                            abonnement.getDateFin(),
                            modePaiement == null ? ModePaiement.ESPECES.getCode() : modePaiement.getCode());
                    ModePaiement choisi = modePaiement == null ? ModePaiement.ESPECES : modePaiement;
                    if (choisi.isCash()) {
                        Abonnement cree = mode == Mode.RENOUVELER
                                ? abonnementService.renouveler(existant.getId(), demande)
                                : abonnementService.creer(demande);
                        return new ResultatEnregistrement(true, cree, null);
                    }
                    if (!payDunyaConfig.estConfigure()) {
                        throw new PayDunyaException(
                                "PayDunya n'est pas configuré. Choisissez les espèces ou configurez les clés API.");
                    }

                    String reference = "SUB-" + abonnement.getMembreId() + "-"
                            + UUID.randomUUID().toString().replace("-", "");
                    Paiement paiement = new Paiement();
                    paiement.setMembreId(abonnement.getMembreId());
                    paiement.setMontant(abonnement.getPrix());
                    paiement.setModePaiement(choisi.getCode());
                    paiement.setReference(reference);
                    paiement.setStatut("EN_ATTENTE");
                    PayDunyaClient.Facture facture = payDunya.creerFacture(paiement,
                            membreSelectionne, choisi);
                    Abonnement cree = mode == Mode.RENOUVELER
                            ? abonnementService.renouvelerEnAttente(existant.getId(), demande,
                                    reference, facture.token(), facture.url())
                            : abonnementService.creerEnAttente(demande,
                                    reference, facture.token(), facture.url());
                    return new ResultatEnregistrement(true, cree, facture.url());
                },
                resultat -> {
                    if (!resultat.enregistre()) {
                        formulaire.afficherErreur("Impossible d'enregistrer l'abonnement",
                                "La base de données a refusé l'opération. Vérifiez l'adhérent "
                                        + "et la période puis réessayez.");
                        return;
                    }
                    formulaire.marquerPropre();
                    String verbe = modification ? "modifié"
                            : mode == Mode.RENOUVELER ? "renouvelé" : "enregistré";
                    Toast.succes(boutonEnregistrer, "Abonnement " + verbe + " pour "
                            + (membreSelectionne == null ? "l'adhérent"
                                    : Formats.nomComplet(membreSelectionne.getPrenom(), membreSelectionne.getNom()))
                            + (resultat.urlPaiement() == null ? "." : " — en attente du paiement PayDunya."));
                    if (resultat.urlPaiement() != null) {
                        ouvrirLienPaiement(resultat.urlPaiement());
                    }
                    if (shell != null) {
                        shell.retour();
                    }
                },
                erreur -> formulaire.afficherErreur(
                        erreur instanceof PayDunyaException ? "Paiement PayDunya impossible"
                                : "Impossible d'enregistrer l'abonnement",
                        messageErreur(erreur)));
    }

    private static String messageErreur(Throwable erreur) {
        if (erreur instanceof PayDunyaException payDunyaErreur
                && payDunyaErreur.getMessage() != null
                && !payDunyaErreur.getMessage().isBlank()) {
            return payDunyaErreur.getMessage();
        }
        if (erreur instanceof AppException applicative
                && applicative.getMessage() != null
                && !applicative.getMessage().isBlank()) {
            return applicative.getMessage();
        }
        return "La base de données ne répond pas. Vos informations sont conservées : "
                + "réessayez dans un instant.";
    }

    private void ouvrirLienPaiement(String url) {
        try {
            Desktop.getDesktop().browse(URI.create(url));
        } catch (Exception e) {
            Toast.erreur(boutonEnregistrer,
                    "Abonnement en attente. Le lien PayDunya est conservé dans la fiche du paiement.");
        }
    }

    @FXML
    private void onAnnuler(ActionEvent event) {
        if (aDesModificationsNonEnregistrees() && !Dialogue.confirmer(boutonEnregistrer, Dialogue.Ton.DANGER,
                "Quitter sans enregistrer ?",
                "L'abonnement en cours de saisie ne sera pas enregistré.",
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
