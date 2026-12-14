package com.sallesport.controller;

import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.text.Collator;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.ResourceBundle;
import java.util.function.Function;

import com.sallesport.dao.AbonnementDAO;
import com.sallesport.dao.MembreDAO;
import com.sallesport.dao.PaiementDAO;
import com.sallesport.export.ListeAbonnementsExport;
import com.sallesport.model.Abonnement;
import com.sallesport.model.Membre;
import com.sallesport.model.Paiement;
import com.sallesport.service.AbonnementService;
import com.sallesport.service.StatutAdherentService;
import com.sallesport.security.AuthorizationService;
import com.sallesport.shared.enums.Permission;
import com.sallesport.shell.ShellController;
import com.sallesport.shell.VueGymFit;
import com.sallesport.ui.data.ActionsLigne;
import com.sallesport.ui.data.Avatar;
import com.sallesport.ui.data.BadgeStatut;
import com.sallesport.ui.data.BarrePagination;
import com.sallesport.ui.data.EtatVide;
import com.sallesport.ui.data.Statuts;
import com.sallesport.ui.form.ChampRecherche;
import com.sallesport.ui.form.Selects;
import com.sallesport.ui.format.Formats;
import com.sallesport.ui.overlay.Dialogue;
import com.sallesport.ui.overlay.PanneauLateral;
import com.sallesport.ui.overlay.Toast;
import com.sallesport.util.ConnexionBD;
import com.sallesport.util.MatriculeAffichage;

import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Window;
import javafx.print.PrinterJob;

public class GestionAbonnementsController implements Initializable, VueGymFit {

    public record Ligne(Abonnement abonnement, Membre membre) {
        String nom() {
            return Formats.nomComplet(abonnement.getPrenomMembre(), abonnement.getNomMembre());
        }

        String matricule() {
            return membre == null ? "" : MatriculeAffichage.deNumero(membre.getNumeroMembre());
        }

        String telephone() {
            return membre == null || membre.getTelephone() == null ? "" : membre.getTelephone();
        }
    }

    private static final String TOUS_STATUTS = "Tous les statuts";
    private static final Map<String, String> STATUTS = Map.of(
            "Actif", "ACTIF",
            "Expiré", "EXPIRE",
            "Suspendu", "SUSPENDU",
            "À venir", "A_VENIR",
            "En attente de paiement", Abonnement.EN_ATTENTE_PAIEMENT,
            "À activer", Abonnement.EN_ATTENTE_ACTIVATION);

    private static final double HAUTEUR_LIGNE = 64;
    private static final int ALERTE_JOURS = 7;

    @FXML private ChampRecherche recherche;
    @FXML private ComboBox<String> filtreStatut;
    @FXML private Label labelCompte;
    @FXML private Label kpiTotal;
    @FXML private Label kpiTotalMeta;
    @FXML private Label kpiActifs;
    @FXML private Label kpiActifsMeta;
    @FXML private Label kpiRenouveler;
    @FXML private Label kpiRenouvelerMeta;
    @FXML private StackPane zoneTableau;
    @FXML private TableView<Ligne> tableAbonnements;
    @FXML private TableColumn<Ligne, String> colAdherent;
    @FXML private TableColumn<Ligne, Ligne> colFormule;
    @FXML private TableColumn<Ligne, Double> colMontant;
    @FXML private TableColumn<Ligne, Ligne> colDebut;
    @FXML private TableColumn<Ligne, Ligne> colFin;
    @FXML private TableColumn<Ligne, Ligne> colDureeRestante;
    @FXML private TableColumn<Ligne, String> colStatut;
    @FXML private TableColumn<Ligne, Ligne> colActions;
    @FXML private BarrePagination pagination;
    @FXML private Button boutonAjouter;
    @FXML private Button boutonImprimer;
    @FXML private Button boutonExportPdf;
    @FXML private Button boutonExportExcel;

    private final AbonnementDAO abonnementDAO = new AbonnementDAO();
    private final MembreDAO membreDAO = new MembreDAO();
    private final PaiementDAO paiementDAO = new PaiementDAO();
    private final AbonnementService abonnementService = new AbonnementService(abonnementDAO, paiementDAO);

    private final List<Ligne> toutes = new ArrayList<>();
    private List<Ligne> filtrees = List.of();
    private final ObservableList<Ligne> page = FXCollections.observableArrayList();
    private boolean triEnCours;

    private PanneauLateral panneauOuvert;
    private ShellController shell;

    @FXML
    private com.sallesport.ui.data.BoutonRetour boutonRetour;

    @Override
    public void setShell(ShellController shell) {
        this.shell = shell;
        if (boutonRetour != null) {
            boutonRetour.setShell(shell);
        }
    }

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        configurerColonnes();

        tableAbonnements.setItems(page);
        tableAbonnements.setFixedCellSize(HAUTEUR_LIGNE);
        tableAbonnements.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        // Le tri porte sur toute la liste filtree : trier la seule page
        // affichee donnerait un ordre faux des qu'il y a deux pages.
        tableAbonnements.setSortPolicy(t -> {
            if (!triEnCours) {
                afficherPage();
            }
            return true;
        });
        tableAbonnements.setRowFactory(t -> {
            TableRow<Ligne> ligne = new TableRow<>();
            ligne.setOnMouseClicked(e -> {
                if (e.getButton() == MouseButton.PRIMARY && !ligne.isEmpty()) {
                    ouvrirFiche(ligne.getItem());
                }
            });
            return ligne;
        });
        tableAbonnements.setOnKeyPressed(e -> {
            Ligne choisie = tableAbonnements.getSelectionModel().getSelectedItem();
            if (e.getCode() == KeyCode.ENTER && choisie != null) {
                ouvrirFiche(choisie);
                e.consume();
            }
        });
        // Responsive : on priorise, on ne reduit pas tout jusqu'a l'illisible.
        tableAbonnements.widthProperty().addListener((o, a, largeur) -> {
            colDebut.setVisible(largeur.doubleValue() >= 900);
            colFin.setVisible(largeur.doubleValue() >= 820);
            colDureeRestante.setVisible(largeur.doubleValue() >= 720);
        });

        filtreStatut.getItems().setAll(TOUS_STATUTS, "Actif", "Expiré", "Suspendu",
                "À venir", "En attente de paiement", "À activer");
        Selects.configurer(filtreStatut, Function.identity());
        filtreStatut.setValue(TOUS_STATUTS);

        filtreStatut.valueProperty().addListener(o -> appliquerFiltres());
        recherche.setOnRecherche(t -> appliquerFiltres());
        pagination.setOnChangement(this::afficherPage);

        boutonAjouter.setVisible(autorise(Permission.SUBSCRIPTION_CREATE));
        boutonAjouter.setManaged(boutonAjouter.isVisible());

        charger();
    }

    // ------------------------------------------------------------- colonnes

    private void configurerColonnes() {
        Collator alphabetique = Collator.getInstance(Formats.FR);
        alphabetique.setStrength(Collator.PRIMARY);

        colAdherent.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().nom()));
        colAdherent.setComparator(alphabetique::compare);
        colAdherent.setCellFactory(c -> cellule(l -> {
            Label nom = new Label(l.nom());
            nom.getStyleClass().add("cellule-identite__nom");
            Label detail = new Label(l.matricule().isBlank() ? Formats.VIDE : l.matricule());
            detail.getStyleClass().add("cellule-identite__meta");
            VBox textes = new VBox(2, nom, detail);
            textes.setMinWidth(0);
            textes.setAlignment(Pos.CENTER_LEFT);
            HBox identite = new HBox(new Avatar(l.nom(), Avatar.Taille.NORMAL,
                    l.membre() == null ? null : l.membre().getPhoto()), textes);
            identite.getStyleClass().add("cellule-identite");
            return identite;
        }));

        colFormule.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue()));
        colFormule.setComparator(Comparator.comparing(
                (Ligne l) -> l.abonnement().getType(),
                Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)));
        colFormule.setCellFactory(c -> cellule(l -> new BadgeStatut(
                Formats.capitaliser(l.abonnement().getType()), Statuts.Ton.INFO)));

        colMontant.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().abonnement().getPrix()));
        colMontant.setComparator(Comparator.nullsLast(Comparator.naturalOrder()));
        colMontant.setCellFactory(c -> new TableCell<>() {
            @Override
            protected void updateItem(Double item, boolean vide) {
                super.updateItem(item, vide);
                if (vide || item == null) {
                    setText(null);
                    setAlignment(Pos.CENTER_LEFT);
                    getStyleClass().remove("montant");
                } else {
                    if (!getStyleClass().contains("montant")) {
                        getStyleClass().add("montant");
                    }
                    setText(Formats.montant(item));
                    setAlignment(Pos.CENTER_RIGHT);
                }
            }
        });

        colDebut.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue()));
        colDebut.setComparator(Comparator.comparing(
                (Ligne l) -> l.abonnement().getDateDebut(),
                Comparator.nullsLast(Comparator.naturalOrder())));
        colDebut.setCellFactory(c -> celluleTexte(l -> Formats.dateCourte(l.abonnement().getDateDebut())));

        colFin.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue()));
        colFin.setComparator(Comparator.comparing(
                (Ligne l) -> l.abonnement().getDateFin(),
                Comparator.nullsLast(Comparator.naturalOrder())));
        colFin.setCellFactory(c -> celluleTexte(l -> Formats.dateCourte(l.abonnement().getDateFin())));

        colDureeRestante.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue()));
        colDureeRestante.setComparator(Comparator.comparingLong(l -> joursRestants(l.abonnement())));
        colDureeRestante.setCellFactory(c -> cellule(l -> blocDuree(l.abonnement())));

        colStatut.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(codeStatut(c.getValue().abonnement())));
        colStatut.setCellFactory(c -> cellule(l -> new BadgeStatut(codeStatut(l.abonnement()))));

        colActions.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue()));
        colActions.setCellFactory(c -> cellule(l -> {
            List<javafx.scene.control.MenuItem> elements = new ArrayList<>();
            elements.add(ActionsLigne.element("Voir la fiche", "fa-id-card-o", () -> ouvrirFiche(l)));
            if (autorise(Permission.SUBSCRIPTION_UPDATE)
                    && !Abonnement.EN_ATTENTE_PAIEMENT.equalsIgnoreCase(l.abonnement().getStatut())) {
                elements.add(ActionsLigne.element("Modifier", "fa-pencil", () -> modifier(l)));
            }
            if (autorise(Permission.SUBSCRIPTION_CREATE) && renouvelable(l.abonnement())) {
                elements.add(ActionsLigne.element("Renouveler", "fa-refresh", () -> renouveler(l)));
            }
            if (autorise(Permission.PAYMENT_CREATE) && l.abonnement().estActif(LocalDate.now())) {
                elements.add(ActionsLigne.element(
                        "Enregistrer un paiement", "fa-money", () -> enregistrerPaiement(l)));
            }
            if (autorise(Permission.SUBSCRIPTION_UPDATE)
                    && !Abonnement.EN_ATTENTE_PAIEMENT.equalsIgnoreCase(l.abonnement().getStatut())
                    && !Abonnement.EN_ATTENTE_ACTIVATION.equalsIgnoreCase(l.abonnement().getStatut())) {
                elements.add(ActionsLigne.separateur());
                elements.add(ActionsLigne.element(
                        suspendu(l.abonnement()) ? "Réactiver l'abonnement" : "Suspendre l'abonnement",
                        "fa-pause", () -> basculerSuspension(l)));
            }
            if (autorise(Permission.SUBSCRIPTION_CANCEL)) {
                elements.add(ActionsLigne.danger("Supprimer", "fa-trash-o", () -> supprimer(l)));
            }
            Button actions = ActionsLigne.bouton(
                    "Actions pour l'abonnement de " + l.nom(),
                    elements.toArray(javafx.scene.control.MenuItem[]::new));
            HBox zone = new HBox(actions);
            zone.setAlignment(Pos.CENTER_RIGHT);
            return zone;
        }));
    }

    /** Cellule dont le contenu est construit a partir de la ligne entiere. */
    private <T> TableCell<Ligne, T> cellule(Function<Ligne, Node> rendu) {
        return new TableCell<>() {
            @Override
            protected void updateItem(T valeur, boolean vide) {
                super.updateItem(valeur, vide);
                setText(null);
                Ligne l = vide || getTableRow() == null ? null : getTableRow().getItem();
                setGraphic(l == null ? null : rendu.apply(l));
            }
        };
    }

    private <T> TableCell<Ligne, T> celluleTexte(Function<Ligne, String> texte) {
        return new TableCell<>() {
            @Override
            protected void updateItem(T valeur, boolean vide) {
                super.updateItem(valeur, vide);
                setText(null);
                Ligne l = vide || getTableRow() == null ? null : getTableRow().getItem();
                if (l == null) {
                    setGraphic(null);
                    return;
                }
                Label label = new Label(texte.apply(l));
                label.getStyleClass().add("cellule-double__valeur");
                setGraphic(label);
            }
        };
    }

    private static Node blocDuree(Abonnement a) {
        String ton = tonDuree(a);
        ProgressBar barre = new ProgressBar(progressionRestante(a));
        barre.getStyleClass().addAll("progress-abonnement", "progress-abonnement--" + ton);
        barre.setMaxWidth(Double.MAX_VALUE);

        Label texte = new Label(libelleDuree(a));
        texte.getStyleClass().add("cellule-double__precision");
        if ("alerte".equals(ton)) {
            texte.getStyleClass().add("cellule-double__precision--alerte");
        } else if ("erreur".equals(ton)) {
            texte.getStyleClass().add("cellule-double__precision--erreur");
        }

        VBox bloc = new VBox(4, barre, texte);
        bloc.getStyleClass().add("duree-restante");
        bloc.setMinWidth(0);
        return bloc;
    }

    private static long joursRestants(Abonnement a) {
        if (a.getDateFin() == null) {
            return 0;
        }
        return ChronoUnit.DAYS.between(LocalDate.now(), a.getDateFin());
    }

    private static double progressionRestante(Abonnement a) {
        if (a.getDateDebut() == null || a.getDateFin() == null) {
            return 0;
        }
        long total = a.getDureeJours();
        if (total <= 0) {
            return 0;
        }
        long restants = Math.max(0, joursRestants(a) + 1);
        return Math.max(0, Math.min(1, (double) restants / total));
    }

    private static String libelleDuree(Abonnement a) {
        if (a.getDateFin() == null) {
            return Formats.VIDE;
        }
        if (a.estSuspendu()) {
            return "Suspendu";
        }
        long jours = joursRestants(a);
        if (jours < 0) {
            long retard = -jours;
            return "Expiré depuis " + retard + (retard > 1 ? " jours" : " jour");
        }
        if (jours == 0) {
            return "Dernier jour";
        }
        return jours + (jours > 1 ? " jours restants" : " jour restant");
    }

    private static String tonDuree(Abonnement a) {
        if (a.estSuspendu() || a.getDateFin() == null) {
            return "neutre";
        }
        if (a.estExpire(LocalDate.now()) || joursRestants(a) < 0) {
            return "erreur";
        }
        return joursRestants(a) <= ALERTE_JOURS ? "alerte" : "succes";
    }

    private static String codeStatut(Abonnement a) {
        if (Abonnement.EN_ATTENTE_PAIEMENT.equalsIgnoreCase(a.getStatut())) {
            return Abonnement.EN_ATTENTE_PAIEMENT;
        }
        if (Abonnement.EN_ATTENTE_ACTIVATION.equalsIgnoreCase(a.getStatut())) {
            return Abonnement.EN_ATTENTE_ACTIVATION;
        }
        String statut = a.getStatutEffectif(LocalDate.now());
        return statut == null || statut.isBlank() ? "INCONNU" : statut;
    }

    private boolean estRenouvele(Ligne l) {
        Abonnement courant = l.abonnement();
        return StatutAdherentService.estRenouvele(courant,
                toutes.stream().map(Ligne::abonnement).toList());
    }

    private static boolean suspendu(Abonnement a) {
        return a.estSuspendu();
    }

    private static boolean renouvelable(Abonnement a) {
        return a.estActif(LocalDate.now()) || a.estExpire(LocalDate.now());
    }

    private static boolean aRenouveler(Abonnement a) {
        if (a.estSuspendu() || a.getDateFin() == null) {
            return false;
        }
        return a.estExpire(LocalDate.now()) || joursRestants(a) <= ALERTE_JOURS;
    }

    private static boolean autorise(Permission permission) {
        return AuthorizationService.estAutorise(permission);
    }

    // ------------------------------------------------------------ chargement

    private void charger() {
        Node squelette = EtatVide.squeletteTableau(8, 0.5, 2.4, 1.2, 1.1, 1.0, 1.0, 1.4, 0.5);
        tableAbonnements.setVisible(false);
        zoneTableau.getChildren().removeIf(n -> n != tableAbonnements);
        zoneTableau.getChildren().add(squelette);
        labelCompte.setText("Chargement…");

        Task<List<Ligne>> tache = new Task<>() {
            @Override
            protected List<Ligne> call() {
                // listerTout() synchronise aussi les statuts EXPIRE et le
                // statut INACTIF des adhérents arrivés à échéance.
                List<Abonnement> abonnements = abonnementDAO.listerTout();
                Map<Integer, Membre> parId = new HashMap<>();
                for (Membre m : membreDAO.listerTout()) {
                    parId.put(m.getId(), m);
                }
                if (abonnements.isEmpty() && parId.isEmpty() && !ConnexionBD.baseJoignable()) {
                    throw new IllegalStateException("Base de données injoignable");
                }
                List<Ligne> lignes = new ArrayList<>();
                for (Abonnement a : abonnements) {
                    lignes.add(new Ligne(a, parId.get(a.getMembreId())));
                }
                return lignes;
            }
        };
        tache.setOnSucceeded(e -> {
            zoneTableau.getChildren().remove(squelette);
            tableAbonnements.setVisible(true);
            toutes.clear();
            toutes.addAll(tache.getValue());
            mettreAJourCartesStat();
            appliquerFiltres();
        });
        tache.setOnFailed(e -> {
            zoneTableau.getChildren().remove(squelette);
            labelCompte.setText("");
            zoneTableau.getChildren().add(EtatVide.creer(EtatVide.Ton.ERREUR, "fa-plug",
                    "Impossible de charger les abonnements",
                    "La base de données ne répond pas. Vérifiez que le service MySQL est démarré.",
                    EtatVide.action("Réessayer", this::charger)));
        });
        Thread fil = new Thread(tache, "gymfit-chargement-abonnements");
        fil.setDaemon(true);
        fil.start();
    }

    private void mettreAJourCartesStat() {
        long actifs = toutes.stream().filter(l -> "ACTIF".equals(codeStatut(l.abonnement()))).count();
        long renouveler = toutes.stream().filter(l -> aRenouveler(l.abonnement())).count();
        kpiTotal.setText(String.valueOf(toutes.size()));
        kpiActifs.setText(String.valueOf(actifs));
        kpiRenouveler.setText(String.valueOf(renouveler));
        kpiTotalMeta.setText(toutes.size() > 1 ? "tous les abonnements" : "abonnement enregistré");
        kpiActifsMeta.setText(actifs > 1 ? "abonnements en cours" : "abonnement en cours");
        kpiRenouvelerMeta.setText("expirés ou sous " + ALERTE_JOURS + " jours");
    }

    // ----------------------------------------------------- filtres et pages

    private void appliquerFiltres() {
        String terme = recherche.getTexte() == null ? "" : recherche.getTexte().trim();
        String statutChoisi = STATUTS.get(filtreStatut.getValue());

        List<Ligne> resultat = new ArrayList<>();
        for (Ligne l : toutes) {
            if (statutChoisi != null && !statutChoisi.equals(codeStatut(l.abonnement()))) {
                continue;
            }
            boolean texteOk = terme.isEmpty() || Formats.correspond(
                    l.nom() + " " + l.matricule() + " " + l.telephone()
                            + " " + Formats.capitaliser(l.abonnement().getType()), terme);
            if (texteOk) {
                resultat.add(l);
            }
        }
        filtrees = resultat;
        pagination.setTotal(filtrees.size());
        pagination.allerA(0);
        afficherPage();

        boolean filtre = !terme.isEmpty() || statutChoisi != null;
        labelCompte.setText(resumeCompte(filtre));
        tableAbonnements.setPlaceholder(etatVide(terme, filtre));
    }

    private String resumeCompte(boolean filtre) {
        if (filtre) {
            return filtrees.size() + " sur " + toutes.size()
                    + (toutes.size() > 1 ? " abonnements" : " abonnement");
        }
        long actifs = 0;
        long renouveler = 0;
        for (Ligne l : toutes) {
            if ("ACTIF".equals(codeStatut(l.abonnement()))) {
                actifs++;
            }
            if (aRenouveler(l.abonnement())) {
                renouveler++;
            }
        }
        String base = toutes.size() + (toutes.size() > 1 ? " abonnements" : " abonnement");
        if (renouveler > 0) {
            return base + " · " + actifs + " actifs · " + renouveler + " à renouveler";
        }
        return base + " · " + actifs + " actifs";
    }

    private void afficherPage() {
        triEnCours = true;
        List<Ligne> triees = new ArrayList<>(filtrees);
        Comparator<Ligne> ordre = tableAbonnements.getComparator();
        if (ordre != null) {
            triees.sort(ordre);
        } else {
            triees.sort(Comparator
                    .comparingInt((Ligne l) -> "ACTIF".equals(codeStatut(l.abonnement())) ? 0 : 1)
                    .thenComparing(l -> l.abonnement().getDateFin(),
                            Comparator.nullsLast(Comparator.naturalOrder()))
                    .thenComparing(Ligne::nom, String.CASE_INSENSITIVE_ORDER));
        }
        int debut = Math.min(pagination.getDebut(), triees.size());
        int fin = Math.min(triees.size(), debut + pagination.getTaillePage());
        page.setAll(triees.subList(debut, fin));
        triEnCours = false;
    }

    private Node etatVide(String terme, boolean filtre) {
        if (toutes.isEmpty()) {
            Button ajouter = null;
            if (autorise(Permission.SUBSCRIPTION_CREATE)) {
                ajouter = EtatVide.action("Créer un abonnement", () -> onNouvelAbonnement(null));
                ajouter.getStyleClass().setAll("btn", "btn--primaire");
            }
            return EtatVide.creer(EtatVide.Ton.NEUTRE, "fa-id-card", "Aucun abonnement",
                    "Les abonnements enregistrés apparaîtront ici.", ajouter);
        }
        if (!terme.isEmpty()) {
            return EtatVide.creer(EtatVide.Ton.NEUTRE, "fa-search", "Aucun résultat",
                    "Aucun abonnement ne correspond à « " + terme + " ».",
                    EtatVide.action("Effacer la recherche", () -> {
                        recherche.effacer();
                        appliquerFiltres();
                    }));
        }
        return EtatVide.creer(EtatVide.Ton.NEUTRE, "fa-filter", "Aucun résultat",
                filtre ? "Aucun abonnement ne correspond à ce filtre." : "",
                EtatVide.action("Réinitialiser les filtres", () -> {
                    filtreStatut.setValue(TOUS_STATUTS);
                }));
    }

    // ------------------------------------------------------------- actions

    @FXML
    private void onNouvelAbonnement(ActionEvent event) {
        if (!autorise(Permission.SUBSCRIPTION_CREATE)) {
            Toast.erreur(boutonAjouter, "Votre rôle ne permet pas de créer un abonnement.");
            return;
        }
        ouvrirFormulaire("Nouvel abonnement",
                new AjouterAbonnementController.Donnee(AjouterAbonnementController.Mode.NOUVEAU, null));
    }

    private void modifier(Ligne l) {
        if (!autorise(Permission.SUBSCRIPTION_UPDATE)) {
            Toast.erreur(tableAbonnements, "Votre rôle ne permet pas de modifier un abonnement.");
            return;
        }
        ouvrirFormulaire("Modifier l'abonnement de " + l.nom(),
                new AjouterAbonnementController.Donnee(AjouterAbonnementController.Mode.MODIFIER, l.abonnement()));
    }

    private void renouveler(Ligne l) {
        if (!autorise(Permission.SUBSCRIPTION_CREATE)) {
            Toast.erreur(tableAbonnements, "Votre rôle ne permet pas de renouveler un abonnement.");
            return;
        }
        ouvrirFormulaire("Renouveler l'abonnement de " + l.nom(),
                new AjouterAbonnementController.Donnee(AjouterAbonnementController.Mode.RENOUVELER, l.abonnement()));
    }

    private void ouvrirFormulaire(String libelle, AjouterAbonnementController.Donnee donnee) {
        fermerPanneau();
        if (shell != null) {
            shell.ouvrirEcran("ajouter-abonnement", libelle, donnee);
        }
    }

    private void enregistrerPaiement(Ligne l) {
        if (!autorise(Permission.PAYMENT_CREATE)) {
            Toast.erreur(tableAbonnements, "Votre rôle ne permet pas d'enregistrer un paiement.");
            return;
        }
        fermerPanneau();
        if (shell != null) {
            shell.ouvrirEcran("ajouter-paiement", "Encaisser l'abonnement de " + l.nom(), l.abonnement());
        }
    }

    private void basculerSuspension(Ligne l) {
        if (!autorise(Permission.SUBSCRIPTION_UPDATE)) {
            Toast.erreur(tableAbonnements, "Votre rôle ne permet pas de modifier un abonnement.");
            return;
        }
        Abonnement a = l.abonnement();
        boolean reprise = suspendu(a);

        Task<Boolean> tache = new Task<>() {
            @Override
            protected Boolean call() {
                return abonnementService.basculerSuspension(a);
            }
        };
        tache.setOnSucceeded(e -> {
            if (Boolean.TRUE.equals(tache.getValue())) {
                Toast.succes(tableAbonnements, reprise
                        ? "L'abonnement de " + l.nom() + " a été réactivé."
                        : "L'abonnement de " + l.nom() + " a été suspendu.");
                fermerPanneau();
                charger();
            } else {
                Toast.erreur(tableAbonnements, "Changement de statut impossible : "
                        + "la base de données a refusé l'opération.");
            }
        });
        tache.setOnFailed(e -> Toast.erreur(tableAbonnements,
                "Changement de statut impossible : la base de données ne répond pas."));
        Thread fil = new Thread(tache, "gymfit-statut-abonnement");
        fil.setDaemon(true);
        fil.start();
    }

    private void supprimer(Ligne l) {
        if (!autorise(Permission.SUBSCRIPTION_CANCEL)) {
            Toast.erreur(tableAbonnements, "Votre rôle ne permet pas de supprimer un abonnement.");
            return;
        }
        boolean confirme = Dialogue.confirmer(tableAbonnements, Dialogue.Ton.DANGER,
                "Supprimer l'abonnement de " + l.nom() + " ?",
                "L'abonnement " + Formats.capitaliser(l.abonnement().getType())
                        + " sera définitivement supprimé. Cette action est irréversible.",
                "Supprimer l'abonnement", "Annuler");
        if (!confirme) {
            return;
        }
        Task<Boolean> tache = new Task<>() {
            @Override
            protected Boolean call() {
                return abonnementDAO.supprimer(l.abonnement().getId());
            }
        };
        tache.setOnSucceeded(e -> {
            if (Boolean.TRUE.equals(tache.getValue())) {
                Toast.succes(tableAbonnements, "L'abonnement de " + l.nom() + " a été supprimé.");
                fermerPanneau();
                charger();
            } else {
                Toast.erreur(tableAbonnements, "Suppression impossible : des paiements sont "
                        + "rattachés à cet abonnement. Annulez-les d'abord depuis l'écran Paiements.");
            }
        });
        tache.setOnFailed(e -> Toast.erreur(tableAbonnements,
                "Suppression impossible : la base de données ne répond pas."));
        Thread fil = new Thread(tache, "gymfit-suppression-abonnement");
        fil.setDaemon(true);
        fil.start();
    }

    private void fermerPanneau() {
        if (panneauOuvert != null) {
            panneauOuvert.fermer();
            panneauOuvert = null;
        }
    }

    // ------------------------------------------------------------- exports

    private Window fenetre() {
        return tableAbonnements.getScene() == null ? null : tableAbonnements.getScene().getWindow();
    }

    private List<Ligne> lignesSelectionneesOuFiltrees() {
        List<Ligne> selection = new ArrayList<>(
                tableAbonnements.getSelectionModel().getSelectedItems());
        return selection.isEmpty() ? filtrees : selection;
    }

    private List<ListeAbonnementsExport.Ligne> lignesPourExport() {
        return lignesSelectionneesOuFiltrees().stream()
                .map(l -> new ListeAbonnementsExport.Ligne(
                        l.matricule(),
                        l.nom(),
                        l.telephone(),
                        Formats.capitaliser(l.abonnement().getType()),
                        Formats.montant(l.abonnement().getPrix()),
                        Formats.dateCourte(l.abonnement().getDateDebut()),
                        Formats.dateCourte(l.abonnement().getDateFin()),
                        libelleDuree(l.abonnement()),
                        ListeAbonnementsExport.libelleStatut(codeStatut(l.abonnement()))))
                .toList();
    }

    @FXML
    private void onImprimer(ActionEvent event) {
        List<ListeAbonnementsExport.Ligne> lignes = lignesPourExport();
        if (lignes.isEmpty()) {
            Toast.info(boutonImprimer, "Aucun abonnement à imprimer avec ces filtres.");
            return;
        }
        PrinterJob travail = PrinterJob.createPrinterJob();
        if (travail == null) {
            Toast.erreur(boutonImprimer, "Aucune imprimante n'est disponible sur cet appareil.");
            return;
        }
        if (!travail.showPrintDialog(fenetre())) {
            travail.cancelJob();
            return;
        }
        boolean imprime = travail.printPage(feuilleImpression(lignes));
        if (imprime && travail.endJob()) {
            Toast.succes(boutonImprimer, lignes.size() + " abonnement(s) envoyés à l'imprimante.");
        } else {
            travail.cancelJob();
            Toast.erreur(boutonImprimer, "Impression impossible : vérifiez l'imprimante puis réessayez.");
        }
    }

    /** Feuille explicite : un TableView virtualise ses lignes et ne s'imprime pas bien. */
    private Node feuilleImpression(List<ListeAbonnementsExport.Ligne> lignes) {
        VBox feuille = new VBox(6);
        Label titre = new Label("GYMFIT — Liste des abonnements (" + lignes.size() + ")");
        titre.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: #17191f;");
        feuille.getChildren().add(titre);
        for (ListeAbonnementsExport.Ligne l : lignes) {
            feuille.getChildren().add(new Label(l.matricule() + "   " + l.adherent()
                    + "   " + l.formule() + "   " + l.montant()
                    + "   " + l.debut() + " → " + l.fin()
                    + "   " + l.dureeRestante() + "   " + l.statut()));
        }
        feuille.setStyle("-fx-padding: 24; -fx-background-color: white;");
        return feuille;
    }

    @FXML
    private void onExportPdf(ActionEvent event) {
        List<ListeAbonnementsExport.Ligne> lignes = lignesPourExport();
        if (lignes.isEmpty()) {
            Toast.info(boutonExportPdf, "Aucun abonnement à exporter avec ces filtres.");
            return;
        }
        FileChooser choix = new FileChooser();
        choix.setTitle("Exporter la liste des abonnements en PDF");
        choix.getExtensionFilters().add(new FileChooser.ExtensionFilter("PDF (*.pdf)", "*.pdf"));
        choix.setInitialFileName("abonnements-" + LocalDate.now() + ".pdf");
        File fichier = choix.showSaveDialog(fenetre());
        if (fichier == null) {
            return;
        }
        Task<Void> tache = new Task<>() {
            @Override
            protected Void call() throws IOException {
                ListeAbonnementsExport.ecrirePdf(fichier.toPath(), "Liste des abonnements", lignes);
                return null;
            }
        };
        tache.setOnSucceeded(e -> Toast.succes(boutonExportPdf, "PDF enregistré : " + fichier.getName()));
        tache.setOnFailed(e -> Toast.erreur(boutonExportPdf, "Export PDF impossible : "
                + tache.getException().getMessage()));
        Thread fil = new Thread(tache, "gymfit-export-pdf-abonnements");
        fil.setDaemon(true);
        fil.start();
    }

    @FXML
    private void onExportExcel(ActionEvent event) {
        List<ListeAbonnementsExport.Ligne> lignes = lignesPourExport();
        if (lignes.isEmpty()) {
            Toast.info(boutonExportExcel, "Aucun abonnement à exporter avec ces filtres.");
            return;
        }
        FileChooser choix = new FileChooser();
        choix.setTitle("Exporter la liste des abonnements (Excel)");
        choix.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV (Excel) (*.csv)", "*.csv"));
        choix.setInitialFileName("abonnements-" + LocalDate.now() + ".csv");
        File fichier = choix.showSaveDialog(fenetre());
        if (fichier == null) {
            return;
        }
        Task<Void> tache = new Task<>() {
            @Override
            protected Void call() throws IOException {
                ListeAbonnementsExport.ecrireCsv(fichier.toPath(), lignes);
                return null;
            }
        };
        tache.setOnSucceeded(e -> Toast.succes(boutonExportExcel, "CSV enregistré : " + fichier.getName()));
        tache.setOnFailed(e -> Toast.erreur(boutonExportExcel, "Export impossible : "
                + tache.getException().getMessage()));
        Thread fil = new Thread(tache, "gymfit-export-csv-abonnements");
        fil.setDaemon(true);
        fil.start();
    }

    // --------------------------------------------------------------- fiche

    private void ouvrirFiche(Ligne l) {
        Abonnement a = l.abonnement();
        Membre m = l.membre();
        PanneauLateral panneau = new PanneauLateral("Abonnement");

        Label nom = new Label(l.nom());
        nom.getStyleClass().add("fiche__nom");
        nom.setWrapText(true);
        String numero = l.matricule();
        Label meta = new Label(numero.isBlank()
                ? Formats.capitaliser(a.getType())
                : numero + " · " + Formats.capitaliser(a.getType()));
        meta.getStyleClass().add("fiche__meta");
        HBox statut = new HBox(new BadgeStatut(codeStatut(a)));
        VBox textes = new VBox(4, nom, meta, statut);
        HBox identite = new HBox(new Avatar(l.nom(), Avatar.Taille.GRAND,
                m == null ? null : m.getPhoto()), textes);
        identite.getStyleClass().add("fiche__identite");
        panneau.setEntete(identite);

        VBox historique = new VBox(4);
        historique.getChildren().add(autresAbonnements(l));
        VBox paiements = new VBox(4);
        paiements.getChildren().add(new Label("Chargement des paiements…"));

        VBox fiche = new VBox(
                section("ABONNEMENT", blocDetails(a)),
                section("AUTRES ABONNEMENTS DE L'ADHÉRENT", historique),
                section("PAIEMENTS DE CET ABONNEMENT", paiements));
        fiche.getStyleClass().add("fiche");
        panneau.setCorps(fiche);

        List<Node> actions = new ArrayList<>();
        if (autorise(Permission.SUBSCRIPTION_CANCEL)) {
            Button supprimerBouton = new Button("Supprimer");
            supprimerBouton.getStyleClass().addAll("btn", "btn--danger-doux");
            supprimerBouton.setOnAction(e -> supprimer(l));
            actions.add(supprimerBouton);
        }
        if (autorise(Permission.SUBSCRIPTION_UPDATE)) {
            Button modifierBouton = new Button("Modifier");
            modifierBouton.getStyleClass().addAll("btn", "btn--secondaire");
            modifierBouton.setOnAction(e -> modifier(l));
            actions.add(modifierBouton);
        }
        if (autorise(Permission.SUBSCRIPTION_CREATE) && renouvelable(a)) {
            Button renouvelerBouton = new Button("Renouveler");
            renouvelerBouton.getStyleClass().addAll("btn", "btn--primaire");
            renouvelerBouton.setOnAction(e -> renouveler(l));
            actions.add(renouvelerBouton);
        }
        panneau.setPied(actions.toArray(Node[]::new));
        panneau.setOnFerme(() -> panneauOuvert = null);

        panneauOuvert = panneau;
        if (shell != null) {
            shell.afficherPanneau(panneau);
        } else {
            panneau.ouvrir(zoneTableau);
        }
        chargerPaiements(a, paiements);
    }

    private static VBox section(String titre, Node contenu) {
        Label t = new Label(titre);
        t.getStyleClass().add("fiche__titre-section");
        VBox s = new VBox(t, contenu);
        s.getStyleClass().add("fiche__section");
        return s;
    }

    private static Node blocDetails(Abonnement a) {
        long jours = joursRestants(a);
        Label type = new Label(Formats.capitaliser(a.getType()));
        type.getStyleClass().add("fiche__valeur-forte");
        Label periode = new Label("Du " + Formats.date(a.getDateDebut())
                + " au " + Formats.date(a.getDateFin()));
        periode.getStyleClass().add("fiche__meta");

        String ton = tonDuree(a);
        BadgeStatut echeance = switch (ton) {
            case "erreur" -> new BadgeStatut(Formats.echeance(a.getDateFin(), LocalDate.now()),
                    Statuts.Ton.ERREUR);
            case "alerte" -> new BadgeStatut(Formats.echeance(a.getDateFin(), LocalDate.now()),
                    Statuts.Ton.ALERTE);
            default -> new BadgeStatut(a.getStatut());
        };
        Label prix = new Label(Formats.montant(a.getPrix()));
        prix.getStyleClass().add("montant");
        Region pousse = new Region();
        HBox.setHgrow(pousse, Priority.ALWAYS);
        HBox bas = new HBox(8, echeance, pousse, prix);
        bas.setAlignment(Pos.CENTER_LEFT);

        GridPane grille = new GridPane();
        grille.getStyleClass().add("grille-infos");
        ligneInfo(grille, 0, "Durée restante", libelleDuree(a));
        ligneInfo(grille, 1, "Durée totale", a.getDureeJours() + " jours");
        ligneInfo(grille, 2, "Prix", Formats.montant(a.getPrix()));
        ligneInfo(grille, 3, "Référence", "ABO-" + a.getId());

        VBox encadre = new VBox(type, periode, bas, grille);
        encadre.getStyleClass().add("fiche__encadre");
        return encadre;
    }

    private static void ligneInfo(GridPane grille, int rang, String libelle, String valeur) {
        Label l = new Label(libelle);
        l.getStyleClass().add("info__label");
        l.setMinWidth(110);
        Label v = new Label(valeur == null || valeur.isBlank() ? Formats.VIDE : valeur);
        v.getStyleClass().add("info__valeur");
        v.setWrapText(true);
        grille.addRow(rang, l, v);
    }

    /** Les autres abonnements du meme adherent, les plus recents d'abord. */
    private Node autresAbonnements(Ligne l) {
        if (l.membre() == null) {
            return texteVide("Fiche adhérent introuvable.");
        }
        List<Abonnement> connus = new ArrayList<>();
        for (Ligne autre : toutes) {
            if (autre.membre() != null && autre.membre().getId() == l.membre().getId()
                    && autre.abonnement().getId() != l.abonnement().getId()) {
                connus.add(autre.abonnement());
            }
        }
        if (connus.isEmpty()) {
            return texteVide("C'est le seul abonnement enregistré pour cet adhérent.");
        }
        connus.sort(Comparator.comparing(Abonnement::getDateFin,
                        Comparator.nullsLast(Comparator.naturalOrder()))
                .reversed());
        VBox liste = new VBox(4);
        for (Abonnement autre : connus) {
            Label type = new Label(Formats.capitaliser(autre.getType()));
            type.getStyleClass().add("info__valeur");
            Label fin = new Label(Formats.echeance(autre.getDateFin(), LocalDate.now()));
            fin.getStyleClass().add("fiche__meta");
            Region pousse = new Region();
            HBox.setHgrow(pousse, Priority.ALWAYS);
            HBox ligne = new HBox(new VBox(2, type, fin), pousse,
                    new BadgeStatut(codeStatut(autre)));
            ligne.getStyleClass().add("fiche__ligne");
            liste.getChildren().add(ligne);
        }
        return liste;
    }

    private static Label texteVide(String message) {
        Label vide = new Label(message);
        vide.getStyleClass().add("fiche__vide");
        vide.setWrapText(true);
        return vide;
    }

    private void chargerPaiements(Abonnement a, VBox zone) {
        Task<List<Paiement>> tache = new Task<>() {
            @Override
            protected List<Paiement> call() {
                List<Paiement> rattaches = paiementDAO.listerParMembre(a.getMembreId()).stream()
                        .filter(p -> p.getAbonnementId() == a.getId())
                        .sorted(Comparator.comparing(Paiement::getDatePaiement,
                                Comparator.nullsLast(Comparator.reverseOrder())))
                        .toList();
                if (!rattaches.isEmpty()) {
                    return rattaches;
                }
                // Compatibilite : les anciens paiements portent la reference
                // "PAY-<id>-..." sans abonnement_id renseigne.
                String marque = "PAY-" + a.getId() + "-";
                return paiementDAO.listerParMembre(a.getMembreId()).stream()
                        .filter(p -> p.getReference() != null && p.getReference().startsWith(marque))
                        .sorted(Comparator.comparing(Paiement::getDatePaiement,
                                Comparator.nullsLast(Comparator.reverseOrder())))
                        .toList();
            }
        };
        tache.setOnSucceeded(e -> {
            zone.getChildren().clear();
            List<Paiement> liste = tache.getValue();
            if (liste.isEmpty()) {
                zone.getChildren().add(texteVide("Aucun paiement enregistré pour cet abonnement."));
                return;
            }
            for (int i = 0; i < liste.size(); i++) {
                Paiement p = liste.get(i);
                Label quand = new Label(Formats.dateRelative(p.getDatePaiement(),
                        java.time.LocalDateTime.now()));
                quand.getStyleClass().add("info__valeur");
                Label mode = new Label(Formats.modePaiement(p.getModePaiement()));
                mode.getStyleClass().add("fiche__meta");
                Region pousse = new Region();
                HBox.setHgrow(pousse, Priority.ALWAYS);
                Label montant = new Label(Formats.montant(p.getMontant()));
                montant.getStyleClass().add("montant");
                HBox ligne = new HBox(new VBox(2, quand, mode), pousse, montant);
                ligne.getStyleClass().add("fiche__ligne");
                if (i == liste.size() - 1) {
                    ligne.getStyleClass().add("fiche__ligne--derniere");
                }
                zone.getChildren().add(ligne);
            }
        });
        tache.setOnFailed(e -> {
            zone.getChildren().clear();
            zone.getChildren().add(texteVide(
                    "Paiements indisponibles : la base de données ne répond pas."));
        });
        Thread fil = new Thread(tache, "gymfit-paiements-abonnement");
        fil.setDaemon(true);
        fil.start();
    }
}
