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
import com.sallesport.model.ObjectifAdherent;
import com.sallesport.dao.PaiementDAO;
import com.sallesport.database.DatabaseErrorMapper;
import com.sallesport.exception.DatabaseException;
import com.sallesport.export.ListeAdherentsExport;
import com.sallesport.service.StatutAdherentService;
import com.sallesport.model.Abonnement;
import com.sallesport.model.Membre;
import com.sallesport.model.Paiement;
import com.sallesport.shell.ShellController;
import com.sallesport.shell.VueGymFit;
import com.sallesport.shell.VueParametre;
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
import com.sallesport.util.MatriculeAffichage;

import org.kordamp.ikonli.javafx.FontIcon;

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
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseButton;
import javafx.stage.FileChooser;
import javafx.stage.Window;
import javafx.print.PrinterJob;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

public class GestionMembresController implements Initializable, VueGymFit, VueParametre {

    public record Ligne(Membre membre, Abonnement abonnement) {
        String nom() {
            return Formats.nomComplet(membre.getPrenom(), membre.getNom());
        }

        String objectif() {
            return ObjectifAdherent.libelle(membre.getObjectif());
        }
    }

    private static final String TOUS = "Tous les statuts";
    private static final String ACTIF = "ACTIF";
    private static final String EXPIRE = "EXPIRE";
    private static final String INACTIF = "INACTIF";
    private static final Map<String, String> STATUTS = Map.of(
            "Actif", ACTIF, "Actifs", ACTIF,
            "Expiré", EXPIRE, "Expirés", EXPIRE,
            "Inactif", INACTIF, "Inactifs", INACTIF);
    private static final double HAUTEUR_LIGNE = 60;
    private static final int ALERTE_JOURS = 7;

    @FXML private ChampRecherche recherche;
    @FXML private ComboBox<String> filtreStatut;
    @FXML private Label labelCompte;
    @FXML private Label kpiTotal;
    @FXML private Label kpiTotalMeta;
    @FXML private Label kpiActifs;
    @FXML private Label kpiActifsMeta;
    @FXML private Label kpiExpires;
    @FXML private Label kpiExpiresMeta;
    @FXML private StackPane zoneTableau;
    @FXML private TableView<Ligne> tableMembres;
    @FXML private TableColumn<Ligne, Ligne> colPhoto;
    @FXML private TableColumn<Ligne, String> colIdentite;
    @FXML private TableColumn<Ligne, Ligne> colTelephone;
    @FXML private TableColumn<Ligne, Ligne> colObjectif;
    @FXML private TableColumn<Ligne, Ligne> colStatut;
    @FXML private TableColumn<Ligne, Ligne> colActions;
    @FXML private BarrePagination pagination;
    @FXML private Button boutonAjouter;
    @FXML private Button boutonImprimer;
    @FXML private Button boutonExportPdf;
    @FXML private Button boutonExportExcel;
    private final MembreDAO membreDAO = new MembreDAO();
    private final AbonnementDAO abonnementDAO = new AbonnementDAO();
    private final PaiementDAO paiementDAO = new PaiementDAO();

    private final List<Ligne> toutes = new ArrayList<>();
    private List<Ligne> filtrees = List.of();
    private final ObservableList<Ligne> page = FXCollections.observableArrayList();
    private String numeroAOuvrir;
    private boolean triEnCours;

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
    public void setDonnee(Object donnee) {
        if (donnee instanceof String numero && !numero.isBlank()) {
            numeroAOuvrir = numero;
        }
    }

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        configurerColonnes();

        tableMembres.setItems(page);
        tableMembres.setFixedCellSize(HAUTEUR_LIGNE);
        tableMembres.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        // Le tri porte sur toute la liste filtree : trier la seule page
        // affichee donnerait un ordre faux des qu'il y a deux pages.
        tableMembres.setSortPolicy(t -> {
            if (!triEnCours) {
                afficherPage();
            }
            return true;
        });
        tableMembres.setRowFactory(t -> {
            TableRow<Ligne> ligne = new TableRow<>();
            ligne.setOnMouseClicked(e -> {
                if (e.getButton() == MouseButton.PRIMARY && !ligne.isEmpty()) {
                    ouvrirFiche(ligne.getItem());
                }
            });
            return ligne;
        });
        tableMembres.setOnKeyPressed(e -> {
            Ligne choisie = tableMembres.getSelectionModel().getSelectedItem();
            if (e.getCode() == KeyCode.ENTER && choisie != null) {
                ouvrirFiche(choisie);
                e.consume();
            }
        });
        // Responsive : on priorise, on ne reduit pas tout jusqu'a l'illisible.
        tableMembres.widthProperty().addListener((o, a, largeur) -> {
            colTelephone.setVisible(largeur.doubleValue() >= 760);
            colObjectif.setVisible(largeur.doubleValue() >= 620);
        });

        filtreStatut.getItems().setAll(TOUS, "Actif", "Expiré", "Inactif");
        Selects.configurer(filtreStatut, Function.identity());
        filtreStatut.setValue(TOUS);
        filtreStatut.valueProperty().addListener(o -> appliquerFiltres());
        recherche.setOnRecherche(t -> appliquerFiltres());
        pagination.setOnChangement(this::afficherPage);

        charger();
    }

    private void configurerColonnes() {
        Collator alphabetique = Collator.getInstance(Formats.FR);
        alphabetique.setStrength(Collator.PRIMARY);

        colPhoto.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue()));
        colPhoto.setCellFactory(c -> cellule(l -> {
            // Chaque adherent affiche sa propre photo : deux fiches peuvent
            // partager le meme portrait sans que l'une perde son image.
            HBox zone = new HBox(new Avatar(l.nom(), Avatar.Taille.NORMAL,
                    l.membre().getPhoto(), l.membre().getId()));
            zone.setAlignment(Pos.CENTER);
            return zone;
        }));

        colIdentite.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().nom()));
        colIdentite.setComparator(alphabetique::compare);
        colIdentite.setCellFactory(c -> cellule(l -> {
            Label nom = new Label(l.nom());
            nom.getStyleClass().add("cellule-identite__nom");
            String matriculeTechnique = l.membre().getNumeroMembre();
            Label matricule = new Label(MatriculeAffichage.deNumero(matriculeTechnique));
            matricule.getStyleClass().add("cellule-identite__meta");
            matricule.setTooltip(new Tooltip("Identifiant de pointage : " + matriculeTechnique));
            VBox textes = new VBox(2, nom, matricule);
            textes.setMinWidth(0);
            textes.setAlignment(Pos.CENTER_LEFT);
            return textes;
        }));

        colTelephone.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue()));
        colTelephone.setCellFactory(c -> cellule(l -> deuxLignes(
                vide(l.membre().getTelephone()) ? "Aucun téléphone" : l.membre().getTelephone(),
                vide(l.membre().getEmail()) ? "Aucun e-mail" : l.membre().getEmail(), null)));

        colObjectif.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue()));
        colObjectif.setCellFactory(c -> cellule(l -> {
            String objectif = l.objectif();
            if (objectif == null || objectif.isBlank()) {
                Label vide = new Label("Non défini");
                vide.getStyleClass().add("cellule-objectif-vide");
                return vide;
            }
            String titre = objectif.length() > 24 ? objectif.substring(0, 23) + "…" : objectif;
            BadgeStatut badge = new BadgeStatut(titre, Statuts.Ton.INFO);
            badge.setTooltip(new Tooltip(objectif));
            return badge;
        }));

        colStatut.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue()));
        colStatut.setCellFactory(c -> cellule(l -> {
            String code = codeStatut(l);
            Statuts.Ton ton = ACTIF.equals(code) ? Statuts.Ton.SUCCES
                    : EXPIRE.equals(code) ? Statuts.Ton.ERREUR : Statuts.Ton.NEUTRE;
            return new BadgeStatut(ListeAdherentsExport.libelleStatut(code), ton);
        }));

        colActions.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue()));
        colActions.setCellFactory(c -> cellule(l -> {
            Button voir = new Button();
            voir.getStyleClass().addAll("btn-action-table");
            voir.setGraphic(new FontIcon("fa-id-card-o"));
            voir.setTooltip(new Tooltip("Voir la carte"));
            voir.setOnAction(e -> ouvrirFiche(l));
            Button modifierBtn = new Button();
            modifierBtn.getStyleClass().addAll("btn-action-table");
            modifierBtn.setGraphic(new FontIcon("fa-pencil"));
            modifierBtn.setTooltip(new Tooltip("Modifier"));
            modifierBtn.setOnAction(e -> modifier(l));
            Button supprimerBtn = new Button();
            supprimerBtn.getStyleClass().addAll("btn-action-table", "btn-action-table--danger");
            supprimerBtn.setGraphic(new FontIcon("fa-trash-o"));
            supprimerBtn.setTooltip(new Tooltip("Supprimer"));
            supprimerBtn.setOnAction(e -> supprimer(l));
            HBox zone = new HBox(6, voir, modifierBtn, supprimerBtn);
            zone.setAlignment(Pos.CENTER_RIGHT);
            return zone;
        }));
    }

    /** Un adherent est actif si son abonnement est valide et sa fiche active. */
    static String codeStatut(Ligne l) {
        return StatutAdherentService.codeStatut(l.abonnement());
    }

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

    private static VBox deuxLignes(String valeur, String precision, String ton) {
        Label haut = new Label(valeur);
        haut.getStyleClass().add("cellule-double__valeur");
        Label bas = new Label(precision);
        bas.getStyleClass().add("cellule-double__precision");
        if (ton != null) {
            bas.getStyleClass().add("cellule-double__precision--" + ton);
        }
        VBox bloc = new VBox(haut, bas);
        bloc.getStyleClass().add("cellule-double");
        bloc.setMinWidth(0);
        return bloc;
    }

    private static boolean vide(String s) {
        return s == null || s.isBlank();
    }

    private void charger() {
        Node squelette = EtatVide.squeletteTableau(6, 0.5, 2.4, 1.4, 1.6, 1.0, 0.5);
        tableMembres.setVisible(false);
        zoneTableau.getChildren().removeIf(n -> n != tableMembres);
        zoneTableau.getChildren().add(squelette);
        labelCompte.setText("Chargement…");

        Task<List<Ligne>> tache = new Task<>() {
            @Override
            protected List<Ligne> call() {
                List<Membre> membres = membreDAO.listerTout();
                Map<Integer, Abonnement> dernier = new HashMap<>();
                for (Abonnement a : abonnementDAO.listerTout()) {
                    Abonnement connu = dernier.get(a.getMembreId());
                    if (a.getDateFin() != null
                            && (connu == null || connu.getDateFin() == null || a.getDateFin().isAfter(connu.getDateFin()))) {
                        dernier.put(a.getMembreId(), a);
                    }
                }
                List<Ligne> lignes = new ArrayList<>();
                for (Membre m : membres) {
                    lignes.add(new Ligne(m, dernier.get(m.getId())));
                }
                return lignes;
            }
        };
        tache.setOnSucceeded(e -> {
            zoneTableau.getChildren().remove(squelette);
            tableMembres.setVisible(true);
            toutes.clear();
            toutes.addAll(tache.getValue());
            mettreAJourCartesStat();
            appliquerFiltres();
            ouvrirDemande();
        });
        tache.setOnFailed(e -> {
            zoneTableau.getChildren().remove(squelette);
            labelCompte.setText("");
            Throwable erreur = tache.getException();
            String titre = "Impossible de charger les adhérents";
            String detail = "La liste des adhérents n'a pas pu être chargée. Réessayez.";
            if (erreur instanceof DatabaseException) {
                DatabaseErrorMapper.Message message = DatabaseErrorMapper.traduire(erreur);
                titre = message.titre();
                detail = message.detail();
            }
            zoneTableau.getChildren().add(EtatVide.creer(EtatVide.Ton.ERREUR, "fa-plug",
                    titre,
                    detail,
                    EtatVide.action("Réessayer", this::charger)));
        });
        Thread fil = new Thread(tache, "gymfit-chargement-adherents");
        fil.setDaemon(true);
        fil.start();
    }

    private void mettreAJourCartesStat() {
        long actifs = toutes.stream().filter(l -> ACTIF.equals(codeStatut(l))).count();
        long expires = toutes.size() - actifs;
        kpiTotal.setText(String.valueOf(toutes.size()));
        kpiActifs.setText(String.valueOf(actifs));
        kpiExpires.setText(String.valueOf(expires));
        kpiActifsMeta.setText(actifs > 1 ? "abonnements en cours" : "abonnement en cours");
        kpiExpiresMeta.setText("à relancer");
    }

    private void ouvrirDemande() {
        if (numeroAOuvrir == null) {
            return;
        }
        String numero = numeroAOuvrir;
        numeroAOuvrir = null;
        for (int i = 0; i < filtrees.size(); i++) {
            Ligne l = filtrees.get(i);
            if (numero.equals(l.membre().getNumeroMembre())) {
                pagination.allerA(i / pagination.getTaillePage());
                tableMembres.getSelectionModel().select(l);
                tableMembres.scrollTo(l);
                ouvrirFiche(l);
                return;
            }
        }
    }

    private void appliquerFiltres() {
        String terme = recherche.getTexte() == null ? "" : recherche.getTexte().trim();
        String statut = STATUTS.get(filtreStatut.getValue());
        List<Ligne> resultat = new ArrayList<>();
        for (Ligne l : toutes) {
            Membre m = l.membre();
            boolean statutOk = statut == null || statut.equals(codeStatut(l));
            boolean texteOk = terme.isEmpty() || Formats.correspond(
                    l.nom() + " " + MatriculeAffichage.pourRecherche(m.getNumeroMembre())
                            + " " + m.getTelephone() + " " + m.getEmail(), terme);
            if (statutOk && texteOk) {
                resultat.add(l);
            }
        }
        filtrees = resultat;
        pagination.setTotal(filtrees.size());
        pagination.allerA(0);
        afficherPage();

        boolean filtre = !terme.isEmpty() || statut != null;
        tableMembres.setPlaceholder(etatVide(terme, filtre));
    }

    private void afficherPage() {
        triEnCours = true;
        List<Ligne> triees = new ArrayList<>(filtrees);
        Comparator<Ligne> ordre = tableMembres.getComparator();
        if (ordre != null) {
            triees.sort(ordre);
        } else {
            Collator alphabetique = Collator.getInstance(Formats.FR);
            alphabetique.setStrength(Collator.PRIMARY);
            triees.sort(Comparator.comparingInt(
                            (Ligne l) -> ACTIF.equals(codeStatut(l)) ? 0 : 1)
                    .thenComparing(Ligne::nom, alphabetique::compare));
        }
        int debut = Math.min(pagination.getDebut(), triees.size());
        int fin = Math.min(triees.size(), debut + pagination.getTaillePage());
        page.setAll(triees.subList(debut, fin));
        if (filtrees.isEmpty()) {
            labelCompte.setText("Affichage de 0 sur 0 adhérent");
        } else {
            labelCompte.setText("Affichage de " + (debut + 1) + " à " + fin + " sur " + filtrees.size() + " adhérents");
        }
        triEnCours = false;
    }

    private Node etatVide(String terme, boolean filtre) {
        if (toutes.isEmpty()) {
            Button ajouter = EtatVide.action("Ajouter un adhérent", () -> onNouveauMembre(null));
            ajouter.getStyleClass().setAll("button", "btn", "btn--primaire");
            return EtatVide.creer(EtatVide.Ton.NEUTRE, "fa-users", "Aucun adhérent",
                    "Les adhérents enregistrés apparaîtront ici.", ajouter);
        }
        if (!terme.isEmpty()) {
            return EtatVide.creer(EtatVide.Ton.NEUTRE, "fa-search", "Aucun résultat",
                    "Aucun adhérent ne correspond à « " + terme + " ».",
                    EtatVide.action("Effacer la recherche", () -> {
                        recherche.effacer();
                        appliquerFiltres();
                    }));
        }
        return EtatVide.creer(EtatVide.Ton.NEUTRE, "fa-filter", "Aucun résultat",
                filtre ? "Aucun adhérent ne correspond à ce filtre." : "",
                EtatVide.action("Réinitialiser les filtres", () -> filtreStatut.setValue(TOUS)));
    }

    @FXML
    private void onNouveauMembre(ActionEvent event) {
        if (shell != null) {
            shell.ouvrirEcran("ajouter-membre", "Nouvel adhérent");
        }
    }

    private Window fenetre() {
        return tableMembres.getScene() == null ? null : tableMembres.getScene().getWindow();
    }

    private List<ListeAdherentsExport.Ligne> lignesPourExport() {
        return filtrees.stream()
                .map(l -> new ListeAdherentsExport.Ligne(
                        MatriculeAffichage.deNumero(l.membre().getNumeroMembre()),
                        l.nom(),
                        vide(l.membre().getTelephone()) ? "" : l.membre().getTelephone(),
                        libelleObjectif(l.objectif()),
                        ListeAdherentsExport.libelleStatut(codeStatut(l))))
                .toList();
    }

    private static String libelleObjectif(String objectif) {
        return objectif == null || objectif.isBlank() ? "Aucun" : objectif;
    }

    @FXML
    private void onImprimer(ActionEvent event) {
        if (filtrees.isEmpty()) {
            Toast.info(boutonImprimer, "Aucun adhérent à imprimer avec ces filtres.");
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
        boolean imprime = travail.printPage(feuilleImpression());
        if (imprime && travail.endJob()) {
            Toast.succes(boutonImprimer, filtrees.size() + " adhérent(s) envoyés à l'imprimante.");
        } else {
            travail.cancelJob();
            Toast.erreur(boutonImprimer, "Impression impossible : vérifiez l'imprimante puis réessayez.");
        }
    }

    /** Feuille explicite : un TableView virtualise ses lignes et ne s'imprime pas bien. */
    private Node feuilleImpression() {
        VBox feuille = new VBox(6);
        Label titre = new Label("GYMFIT — Liste des adhérents (" + filtrees.size() + ")");
        titre.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: #17191f;");
        feuille.getChildren().add(titre);
        for (ListeAdherentsExport.Ligne l : lignesPourExport()) {
            feuille.getChildren().add(new Label(l.matricule() + "   " + l.adherent()
                    + "   " + l.telephone() + "   " + l.objectif() + "   " + l.statut()));
        }
        feuille.setStyle("-fx-padding: 24; -fx-background-color: white;");
        return feuille;
    }

    @FXML
    private void onExportPdf(ActionEvent event) {
        List<ListeAdherentsExport.Ligne> lignes = lignesPourExport();
        if (lignes.isEmpty()) {
            Toast.info(boutonExportPdf, "Aucun adhérent à exporter avec ces filtres.");
            return;
        }
        FileChooser choix = new FileChooser();
        choix.setTitle("Exporter la liste des adhérents en PDF");
        choix.getExtensionFilters().add(new FileChooser.ExtensionFilter("PDF (*.pdf)", "*.pdf"));
        choix.setInitialFileName("adherents-" + LocalDate.now() + ".pdf");
        File fichier = choix.showSaveDialog(fenetre());
        if (fichier == null) {
            return;
        }
        Task<Void> tache = new Task<>() {
            @Override
            protected Void call() throws IOException {
                ListeAdherentsExport.ecrirePdf(fichier.toPath(), "Liste des adhérents", lignes);
                return null;
            }
        };
        tache.setOnSucceeded(e -> Toast.succes(boutonExportPdf, "PDF enregistré : " + fichier.getName()));
        tache.setOnFailed(e -> Toast.erreur(boutonExportPdf, "Export PDF impossible : "
                + tache.getException().getMessage()));
        Thread fil = new Thread(tache, "gymfit-export-pdf");
        fil.setDaemon(true);
        fil.start();
    }

    @FXML
    private void onExportExcel(ActionEvent event) {
        List<ListeAdherentsExport.Ligne> lignes = lignesPourExport();
        if (lignes.isEmpty()) {
            Toast.info(boutonExportExcel, "Aucun adhérent à exporter avec ces filtres.");
            return;
        }
        FileChooser choix = new FileChooser();
        choix.setTitle("Exporter la liste des adhérents (Excel)");
        choix.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV (Excel) (*.csv)", "*.csv"));
        choix.setInitialFileName("adherents-" + LocalDate.now() + ".csv");
        File fichier = choix.showSaveDialog(fenetre());
        if (fichier == null) {
            return;
        }
        Task<Void> tache = new Task<>() {
            @Override
            protected Void call() throws IOException {
                ListeAdherentsExport.ecrireCsv(fichier.toPath(), lignes);
                return null;
            }
        };
        tache.setOnSucceeded(e -> Toast.succes(boutonExportExcel, "CSV enregistré : " + fichier.getName()));
        tache.setOnFailed(e -> Toast.erreur(boutonExportExcel, "Export impossible : "
                + tache.getException().getMessage()));
        Thread fil = new Thread(tache, "gymfit-export-csv");
        fil.setDaemon(true);
        fil.start();
    }

    private void modifier(Ligne l) {
        if (shell != null) {
            shell.ouvrirEcran("ajouter-membre", "Modifier " + l.nom(), l.membre());
        }
    }

    private void supprimer(Ligne l) {
        boolean confirme = Dialogue.confirmer(tableMembres, Dialogue.Ton.DANGER,
                "Supprimer " + l.nom() + " ?",
                "La fiche de l'adhérent sera définitivement supprimée. Cette action est irréversible.",
                "Supprimer l'adhérent", "Annuler");
        if (!confirme) {
            return;
        }
        Task<Boolean> tache = new Task<>() {
            @Override
            protected Boolean call() {
                return membreDAO.supprimer(l.membre().getId());
            }
        };
        tache.setOnSucceeded(e -> {
            if (Boolean.TRUE.equals(tache.getValue())) {
                Toast.succes(tableMembres, l.nom() + " a été supprimé.");
                charger();
            } else {
                Toast.erreur(tableMembres, "Suppression impossible : l'adhérent a encore des "
                        + "abonnements ou des paiements enregistrés.");
            }
        });
        tache.setOnFailed(e -> Toast.erreur(tableMembres, "Suppression impossible : la base de données ne répond pas."));
        Thread fil = new Thread(tache, "gymfit-suppression-adherent");
        fil.setDaemon(true);
        fil.start();
    }

    private void ouvrirFiche(Ligne l) {
        if (shell == null) {
            Toast.erreur(tableMembres, "Navigation indisponible : shell non initialisé.");
            return;
        }
        try {
            shell.ouvrirEcran("carte-adherent", "Carte d'adhérent", l.membre());
        } catch (Exception e) {
            e.printStackTrace();
            Toast.erreur(tableMembres, "Ouverture carte impossible : " + e.getMessage());
        }
    }

    private static VBox section(String titre, Node contenu) {
        Label t = new Label(titre);
        t.getStyleClass().add("fiche__titre-section");
        VBox s = new VBox(t, contenu);
        s.getStyleClass().add("fiche__section");
        return s;
    }

    private static Node blocAbonnement(Abonnement a) {
        if (a == null) {
            Label vide = new Label("Aucun abonnement enregistré pour cet adhérent.");
            vide.getStyleClass().add("fiche__vide");
            vide.setWrapText(true);
            return vide;
        }
        Label type = new Label(Formats.capitaliser(a.getType()));
        type.getStyleClass().add("fiche__valeur-forte");
        Label periode = new Label("Du " + Formats.date(a.getDateDebut()) + " au " + Formats.date(a.getDateFin()));
        periode.getStyleClass().add("fiche__meta");

        long jours = ChronoUnit.DAYS.between(LocalDate.now(), a.getDateFin());
        BadgeStatut echeance = jours < 0
                ? new BadgeStatut(Formats.echeance(a.getDateFin(), LocalDate.now()), Statuts.Ton.ERREUR)
                : jours <= ALERTE_JOURS
                        ? new BadgeStatut(Formats.echeance(a.getDateFin(), LocalDate.now()), Statuts.Ton.ALERTE)
                        : new BadgeStatut(a.getStatut());
        Label prix = new Label(Formats.montant(a.getPrix()));
        prix.getStyleClass().add("montant");
        Region pousse = new Region();
        HBox.setHgrow(pousse, Priority.ALWAYS);
        HBox bas = new HBox(8, echeance, pousse, prix);
        bas.setAlignment(Pos.CENTER_LEFT);

        VBox encadre = new VBox(type, periode, bas);
        encadre.getStyleClass().add("fiche__encadre");
        return encadre;
    }

    private static GridPane grilleCoordonnees(Membre m) {
        GridPane grille = new GridPane();
        grille.getStyleClass().add("grille-infos");
        ligneInfo(grille, 0, "Téléphone", m.getTelephone());
        ligneInfo(grille, 1, "E-mail", m.getEmail());
        ligneInfo(grille, 2, "Adresse", m.getAdresse());
        ligneInfo(grille, 3, "Né(e) le", m.getDateNaissance() == null ? null : Formats.date(m.getDateNaissance()));
        ligneInfo(grille, 4, "Sexe", "M".equals(m.getSexe()) ? "Homme" : "F".equals(m.getSexe()) ? "Femme" : null);
        return grille;
    }

    private static void ligneInfo(GridPane grille, int rang, String libelle, String valeur) {
        Label l = new Label(libelle);
        l.getStyleClass().add("info__label");
        l.setMinWidth(110);
        Label v = new Label(vide(valeur) ? Formats.VIDE : valeur);
        v.getStyleClass().add("info__valeur");
        v.setWrapText(true);
        grille.addRow(rang, l, v);
    }

    private void chargerPaiements(Membre m, VBox zone) {
        Task<List<Paiement>> tache = new Task<>() {
            @Override
            protected List<Paiement> call() {
                return paiementDAO.listerTout().stream()
                        .filter(p -> p.getMembreId() == m.getId())
                        .sorted(Comparator.comparing(Paiement::getDatePaiement,
                                Comparator.nullsLast(Comparator.reverseOrder())))
                        .limit(5)
                        .toList();
            }
        };
        tache.setOnSucceeded(e -> {
            zone.getChildren().clear();
            List<Paiement> liste = tache.getValue();
            if (liste.isEmpty()) {
                Label vide = new Label("Aucun paiement enregistré.");
                vide.getStyleClass().add("fiche__vide");
                zone.getChildren().add(vide);
                return;
            }
            for (int i = 0; i < liste.size(); i++) {
                Paiement p = liste.get(i);
                Label quand = new Label(Formats.dateRelative(p.getDatePaiement(), java.time.LocalDateTime.now()));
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
            Label erreur = new Label("Paiements indisponibles : la base de données ne répond pas.");
            erreur.getStyleClass().add("fiche__vide");
            zone.getChildren().add(erreur);
        });
        Thread fil = new Thread(tache, "gymfit-paiements-adherent");
        fil.setDaemon(true);
        fil.start();
    }
}
