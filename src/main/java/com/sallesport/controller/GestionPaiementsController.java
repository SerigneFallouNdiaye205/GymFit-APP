package com.sallesport.controller;

import java.awt.Desktop;
import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.Collator;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.ResourceBundle;
import java.util.UUID;
import java.util.function.Function;

import com.sallesport.dao.AbonnementDAO;
import com.sallesport.dao.MembreDAO;
import com.sallesport.dao.PaiementDAO;
import com.sallesport.model.Abonnement;
import com.sallesport.model.FactureDetail;
import com.sallesport.model.Membre;
import com.sallesport.model.Paiement;
import com.sallesport.payment.FacturePdfService;
import com.sallesport.payment.ModePaiement;
import com.sallesport.payment.paydunya.PayDunyaClient;
import com.sallesport.payment.paydunya.PayDunyaConfig;
import com.sallesport.security.AuthorizationService;
import com.sallesport.service.FactureService;
import com.sallesport.service.PaiementService;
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
import com.sallesport.ui.overlay.FactureDialogue;
import com.sallesport.ui.overlay.PanneauLateral;
import com.sallesport.ui.overlay.Toast;
import com.sallesport.util.ConnexionBD;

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
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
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


public class GestionPaiementsController implements Initializable, VueGymFit {

    public record Ligne(Paiement paiement, Membre membre, Abonnement abonnement) {
        String nom() {
            String depuisPaiement = Formats.nomComplet(paiement.getPrenomMembre(), paiement.getNomMembre());
            if (!depuisPaiement.isBlank()) {
                return depuisPaiement;
            }
            return membre == null ? "Adhérent inconnu"
                    : Formats.nomComplet(membre.getPrenom(), membre.getNom());
        }
    }

    private static final String TOUS_MODES = "Tous les modes";
    private static final String TOUS_STATUTS = "Tous les statuts";
    private static final String TOUTE_PERIODE = "Toute la période";

    private static final List<String> MODES = List.of("ESPECES", "WAVE", "ORANGE_MONEY", "CARTE_BANCAIRE");
    private static final List<String> STATUTS = List.of("Validés", "En attente", "Annulés");
    private static final List<String> PERIODES = List.of("Aujourd'hui", "7 derniers jours", "Ce mois-ci", "Mois dernier");

    private static final String STATUT_PAYE = "PAYE";
    private static final String STATUT_EN_ATTENTE = "EN_ATTENTE";
    private static final String STATUT_ANNULE = "ANNULE";

    private static final double HAUTEUR_LIGNE = 64;

    @FXML private ChampRecherche recherche;
    @FXML private ComboBox<String> filtreMode;
    @FXML private ComboBox<String> filtreStatut;
    @FXML private ComboBox<String> filtrePeriode;
    @FXML private Label labelCompte;
    @FXML private StackPane zoneTableau;
    @FXML private TableView<Ligne> tablePaiements;
    @FXML private TableColumn<Ligne, String> colAdherent;
    @FXML private TableColumn<Ligne, Double> colMontant;
    @FXML private TableColumn<Ligne, Ligne> colMode;
    @FXML private TableColumn<Ligne, LocalDateTime> colDate;
    @FXML private TableColumn<Ligne, String> colReference;
    @FXML private TableColumn<Ligne, String> colStatut;
    @FXML private TableColumn<Ligne, Ligne> colActions;
    @FXML private BarrePagination pagination;
    @FXML private Button boutonExporter;
    @FXML private Button boutonEncaisser;
    @FXML private Label totalEncaisse;
    @FXML private Label metaEncaisse;
    @FXML private Label caisseDuJour;
    @FXML private Label metaCaisse;
    @FXML private Label montantEnAttente;
    @FXML private Label metaEnAttente;

    private final PaiementDAO paiementDAO = new PaiementDAO();
    private final MembreDAO membreDAO = new MembreDAO();
    private final AbonnementDAO abonnementDAO = new AbonnementDAO();
    private final FactureService factureService = new FactureService();
    private final PaiementService paiementService =
            new PaiementService(paiementDAO, abonnementDAO, factureService);
    private final PayDunyaConfig payDunyaConfig = PayDunyaConfig.depuisEnvironnement();
    private final PayDunyaClient payDunya = new PayDunyaClient(payDunyaConfig);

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
        boutonEncaisser.setVisible(peutEnregistrer());
        boutonEncaisser.setManaged(peutEnregistrer());

        tablePaiements.setItems(page);
        tablePaiements.setFixedCellSize(HAUTEUR_LIGNE);
        tablePaiements.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        // Le tri porte sur toute la liste filtree : trier la seule page
        // affichee donnerait un ordre faux des qu'il y a deux pages.
        tablePaiements.setSortPolicy(t -> {
            if (!triEnCours) {
                afficherPage();
            }
            return true;
        });
        tablePaiements.setRowFactory(t -> {
            TableRow<Ligne> ligne = new TableRow<>();
            ligne.setOnMouseClicked(e -> {
                if (e.getButton() == MouseButton.PRIMARY && !ligne.isEmpty()) {
                    ouvrirFiche(ligne.getItem());
                }
            });
            return ligne;
        });
        tablePaiements.setOnKeyPressed(e -> {
            Ligne choisie = tablePaiements.getSelectionModel().getSelectedItem();
            if (e.getCode() == KeyCode.ENTER && choisie != null) {
                ouvrirFiche(choisie);
                e.consume();
            }
        });
        // Responsive : on priorise, on ne reduit pas tout jusqu'a l'illisible.
        tablePaiements.widthProperty().addListener((o, a, largeur) -> {
            colReference.setVisible(largeur.doubleValue() >= 1000);
            colMode.setVisible(largeur.doubleValue() >= 820);
        });

        filtreMode.getItems().setAll(TOUS_MODES);
        for (String mode : MODES) {
            filtreMode.getItems().add(Formats.modePaiement(mode));
        }
        Selects.configurer(filtreMode, Function.identity());
        filtreMode.setValue(TOUS_MODES);

        filtreStatut.getItems().setAll(TOUS_STATUTS);
        filtreStatut.getItems().addAll(STATUTS);
        Selects.configurer(filtreStatut, Function.identity());
        filtreStatut.setValue(TOUS_STATUTS);

        filtrePeriode.getItems().setAll(TOUTE_PERIODE);
        filtrePeriode.getItems().addAll(PERIODES);
        Selects.configurer(filtrePeriode, Function.identity());
        filtrePeriode.setValue(TOUTE_PERIODE);

        filtreMode.valueProperty().addListener(o -> appliquerFiltres());
        filtreStatut.valueProperty().addListener(o -> appliquerFiltres());
        filtrePeriode.valueProperty().addListener(o -> appliquerFiltres());
        recherche.setOnRecherche(t -> appliquerFiltres());
        pagination.setOnChangement(this::afficherPage);

        charger();
    }

    private void configurerColonnes() {
        Collator alphabetique = Collator.getInstance(Formats.FR);
        alphabetique.setStrength(Collator.PRIMARY);

        colAdherent.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().nom()));
        colAdherent.setComparator(alphabetique::compare);
        colAdherent.setCellFactory(c -> cellule(l -> {
            Label nom = new Label(l.nom());
            nom.getStyleClass().add("cellule-identite__nom");
            String numero = l.membre() == null ? "" : l.membre().getNumeroMembre();
            Label detail = new Label(numero.isBlank() ? Formats.VIDE : numero);
            detail.getStyleClass().add("cellule-identite__meta");
            VBox textes = new VBox(2, nom, detail);
            textes.setMinWidth(0);
            textes.setAlignment(Pos.CENTER_LEFT);
            HBox identite = new HBox(new Avatar(l.nom(), Avatar.Taille.NORMAL,
                    l.membre() == null ? null : l.membre().getPhoto()), textes);
            identite.getStyleClass().add("cellule-identite");
            return identite;
        }));

        colMontant.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().paiement().getMontant()));
        colMontant.setComparator(Comparator.nullsLast(Comparator.naturalOrder()));
        colMontant.setCellFactory(c -> new TableCell<>() {
            @Override
            protected void updateItem(Double item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    getStyleClass().remove("montant");
                } else {
                    if (!getStyleClass().contains("montant")) {
                        getStyleClass().add("montant");
                    }
                    setText(Formats.montant(item));
                }
            }
        });

        colMode.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue()));
        colMode.setComparator(Comparator.comparing(
                l -> Formats.modePaiement(l.paiement().getModePaiement()), alphabetique::compare));
        colMode.setCellFactory(c -> cellule(l -> deuxLignes(
                Formats.modePaiement(l.paiement().getModePaiement()),
                l.abonnement() == null ? "Abonnement non renseigné"
                        : "Abonnement " + Formats.capitaliser(l.abonnement().getType()),
                null)));

        colDate.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().paiement().getDatePaiement()));
        colDate.setComparator(Comparator.nullsLast(Comparator.naturalOrder()));
        colDate.setCellFactory(c -> cellule(l -> deuxLignes(
                Formats.dateRelative(l.paiement().getDatePaiement(), LocalDateTime.now()),
                l.paiement().getDatePaiement() == null ? Formats.VIDE
                        : Formats.dateCourte(l.paiement().getDatePaiement().toLocalDate()),
                null)));

        colReference.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(lReference(c.getValue())));
        colReference.setComparator(alphabetique::compare);
        colReference.setCellFactory(c -> cellule(l -> {
            Label reference = new Label(lReference(l));
            reference.getStyleClass().add("cellule-double__valeur");
            return reference;
        }));

        colStatut.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().paiement().getStatut()));
        colStatut.setCellFactory(c -> cellule(l -> new BadgeStatut(l.paiement().getStatut())));

        colActions.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue()));
        colActions.setCellFactory(c -> cellule(l -> {
            HBox zone = new HBox(actionsDe(l));
            zone.setAlignment(Pos.CENTER_RIGHT);
            return zone;
        }));
    }

    /** Le menu "..." d'une ligne : il ne duplique pas la fiche, il agit. */
    private Node actionsDe(Ligne l) {
        Paiement p = l.paiement();
        List<javafx.scene.control.MenuItem> elements = new ArrayList<>();
        elements.add(ActionsLigne.element("Voir le détail", "fa-id-card-o", () -> ouvrirFiche(l)));
        elements.add(ActionsLigne.element("Copier le reçu", "fa-clipboard", () -> copierRecu(l)));
        elements.add(ActionsLigne.element("Voir la facture détaillée", "fa-file-text-o", () -> voirFacture(l)));
        boolean enLigne = !ModePaiement.fromCode(p.getModePaiement()).isCash();
        boolean aUnToken = !vide(p.getTokenPaydunya());
        boolean verifierPaydunya = estEnAttente(p) && aUnToken && peutEnregistrer();
        boolean ouvrirPaydunya = estEnAttente(p) && aUnToken && !vide(p.getUrlPaydunya());
        boolean creerLienPaydunya = estEnAttente(p) && enLigne && !aUnToken
                && payDunyaConfig.estConfigure() && peutEnregistrer();
        boolean relancerPaydunya = estTerminalPayDunya(p) && enLigne
                && abonnementEnAttente(l) && payDunyaConfig.estConfigure() && peutEnregistrer();
        boolean peutValider = peutValiderManuellement(p) && peutEnregistrer();
        boolean peutAnnuler = estValide(p) && peutRembourser();
        boolean peutSupprimer = peutEnregistrer() && estEnAttente(p) && !aUnToken;
        if (verifierPaydunya || ouvrirPaydunya || creerLienPaydunya || relancerPaydunya
                || peutValider || peutAnnuler || peutSupprimer) {
            elements.add(ActionsLigne.separateur());
        }
        if (verifierPaydunya) {
            elements.add(ActionsLigne.element("Vérifier PayDunya", "fa-refresh", () -> verifierPayDunya(l)));
        }
        if (ouvrirPaydunya) {
            elements.add(ActionsLigne.element("Ouvrir PayDunya", "fa-external-link",
                    () -> ouvrirLienPayDunya(l.paiement().getUrlPaydunya())));
        }
        if (creerLienPaydunya) {
            elements.add(ActionsLigne.element("Créer le lien PayDunya", "fa-link",
                    () -> creerLienPayDunya(l)));
        }
        if (relancerPaydunya) {
            elements.add(ActionsLigne.element("Réessayer PayDunya", "fa-refresh",
                    () -> creerLienPayDunya(l)));
        }
        if (peutValider) {
            elements.add(ActionsLigne.element("Valider le règlement", "fa-check", () -> valider(l)));
        }
        if (peutAnnuler) {
            elements.add(ActionsLigne.danger("Annuler / rembourser", "fa-undo", () -> annuler(l)));
        }
        if (peutSupprimer) {
            elements.add(ActionsLigne.danger("Supprimer", "fa-trash-o", () -> supprimer(l)));
        }
        return ActionsLigne.bouton("Actions pour le paiement de " + l.nom(),
                elements.toArray(new javafx.scene.control.MenuItem[0]));
    }

    private static String lReference(Ligne l) {
        String ref = l.paiement().getReference();
        return ref == null || ref.isBlank() ? "PAY-" + l.paiement().getId() : ref;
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

    private static boolean estValide(Paiement p) {
        String s = p.getStatut();
        return "VALIDE".equalsIgnoreCase(s) || STATUT_PAYE.equalsIgnoreCase(s);
    }

    private static boolean estEnAttente(Paiement p) {
        return STATUT_EN_ATTENTE.equalsIgnoreCase(p.getStatut());
    }


    private void charger() {
        Node squelette = EtatVide.squeletteTableau(6, 2.6, 1.4, 1.8, 1.6, 1.6, 0.8, 0.5);
        tablePaiements.setVisible(false);
        zoneTableau.getChildren().removeIf(n -> n != tablePaiements);
        zoneTableau.getChildren().add(squelette);
        labelCompte.setText("Chargement…");

        Task<List<Ligne>> tache = new Task<>() {
            @Override
            protected List<Ligne> call() {
                List<Paiement> paiements = paiementDAO.listerTout();
                Map<Integer, Membre> membresParId = new HashMap<>();
                for (Membre m : membreDAO.listerTout()) {
                    membresParId.put(m.getId(), m);
                }
                if (paiements.isEmpty() && membresParId.isEmpty() && !ConnexionBD.baseJoignable()) {
                    throw new IllegalStateException("Base de données injoignable");
                }
                // Une seule lecture des abonnements, indexee : l'abonnement regle
                // par chaque paiement est retrouve sans requete par ligne.
                Map<Integer, Abonnement> abonnementsParId = new HashMap<>();
                for (Abonnement a : abonnementDAO.listerTout()) {
                    abonnementsParId.put(a.getId(), a);
                }
                List<Ligne> lignes = new ArrayList<>();
                for (Paiement p : paiements) {
                    lignes.add(new Ligne(p, membresParId.get(p.getMembreId()),
                            abonnementsParId.get(p.getAbonnementId())));
                }
                return lignes;
            }
        };
        tache.setOnSucceeded(e -> {
            zoneTableau.getChildren().remove(squelette);
            tablePaiements.setVisible(true);
            toutes.clear();
            toutes.addAll(tache.getValue());
            appliquerFiltres();
        });
        tache.setOnFailed(e -> {
            zoneTableau.getChildren().remove(squelette);
            labelCompte.setText("");
            zoneTableau.getChildren().add(EtatVide.creer(EtatVide.Ton.ERREUR, "fa-plug",
                    "Impossible de charger les paiements",
                    "La base de données ne répond pas. Vérifiez que le service MySQL est démarré.",
                    EtatVide.action("Réessayer", this::charger)));
        });
        Thread fil = new Thread(tache, "gymfit-chargement-paiements");
        fil.setDaemon(true);
        fil.start();
    }

    // ----------------------------------------------------- filtres et pages

    private void appliquerFiltres() {
        String terme = recherche.getTexte() == null ? "" : recherche.getTexte().trim();
        String modeChoisi = TOUS_MODES.equals(filtreMode.getValue()) ? null : codeMode(filtreMode.getValue());
        String statutChoisi = filtreStatut.getValue();
        String periodeChoisie = filtrePeriode.getValue();

        List<Ligne> resultat = new ArrayList<>();
        for (Ligne l : toutes) {
            Paiement p = l.paiement();
            if (modeChoisi != null && !modeChoisi.equalsIgnoreCase(p.getModePaiement())) {
                continue;
            }
            if (statutChoisi != null && !TOUS_STATUTS.equals(statutChoisi) && !correspondAuStatut(p, statutChoisi)) {
                continue;
            }
            if (periodeChoisie != null && !TOUTE_PERIODE.equals(periodeChoisie)
                    && !dansPeriode(p.getDatePaiement(), periodeChoisie)) {
                continue;
            }
            String texte = l.nom()
                    + " " + (l.membre() == null ? "" : l.membre().getNumeroMembre())
                    + " " + lReference(l)
                    + " " + Formats.modePaiement(p.getModePaiement())
                    + " " + libelleStatut(p.getStatut())
                    + " " + (l.abonnement() == null ? "" : Formats.capitaliser(l.abonnement().getType()));
            if (Formats.correspond(texte, terme)) {
                resultat.add(l);
            }
        }
        filtrees = resultat;
        pagination.setTotal(filtrees.size());
        pagination.allerA(0);
        afficherPage();

        boolean filtre = !terme.isEmpty() || modeChoisi != null
                || (statutChoisi != null && !TOUS_STATUTS.equals(statutChoisi))
                || (periodeChoisie != null && !TOUTE_PERIODE.equals(periodeChoisie));
        labelCompte.setText(resumeCompte(filtre));
        tablePaiements.setPlaceholder(etatVide(terme, filtre));
        majIndicateurs();
    }

    private static boolean correspondAuStatut(Paiement p, String famille) {
        String statut = p.getStatut() == null ? "" : p.getStatut().toUpperCase(Locale.ROOT);
        return switch (famille) {
            case "Validés" -> statut.contains("VALIDE") || statut.contains("PAYE");
            case "En attente" -> statut.contains("ATTENTE");
            case "Annulés" -> statut.contains("ANNULE");
            default -> true;
        };
    }

    private static boolean dansPeriode(LocalDateTime quand, String periode) {
        if (quand == null) {
            return false;
        }
        LocalDate jour = quand.toLocalDate();
        LocalDate aujourdHui = LocalDate.now();
        return switch (periode) {
            case "Aujourd'hui" -> jour.equals(aujourdHui);
            case "7 derniers jours" -> !jour.isBefore(aujourdHui.minusDays(6)) && !jour.isAfter(aujourdHui);
            case "Ce mois-ci" -> jour.getMonth() == aujourdHui.getMonth()
                    && jour.getYear() == aujourdHui.getYear();
            case "Mois dernier" -> {
                LocalDate precedent = aujourdHui.minusMonths(1);
                yield jour.getMonth() == precedent.getMonth() && jour.getYear() == precedent.getYear();
            }
            default -> true;
        };
    }

    private String resumeCompte(boolean filtre) {
        if (filtre) {
            return filtrees.size() + " sur " + toutes.size()
                    + (toutes.size() > 1 ? " paiements" : " paiement");
        }
        double encaisse = totalValide(toutes);
        String base = toutes.size() + (toutes.size() > 1 ? " paiements" : " paiement");
        return base + " · " + montantCompact(encaisse) + " FCFA encaissés";
    }

    private void afficherPage() {
        triEnCours = true;
        List<Ligne> triees = new ArrayList<>(filtrees);
        Comparator<Ligne> ordre = tablePaiements.getComparator();
        if (ordre != null) {
            triees.sort(ordre);
        }
        int debut = Math.min(pagination.getDebut(), triees.size());
        int fin = Math.min(triees.size(), debut + pagination.getTaillePage());
        page.setAll(triees.subList(debut, fin));
        triEnCours = false;
    }

    private Node etatVide(String terme, boolean filtre) {
        if (toutes.isEmpty()) {
            Button encaisser = null;
            if (peutEnregistrer()) {
                encaisser = EtatVide.action("Encaisser un paiement", () -> onNouveauPaiement(null));
                encaisser.getStyleClass().setAll("btn", "btn--primaire");
            }
            return EtatVide.creer(EtatVide.Ton.NEUTRE, "fa-money", "Aucun paiement",
                    "Les règlements encaissés apparaîtront ici.", encaisser);
        }
        if (!terme.isEmpty()) {
            return EtatVide.creer(EtatVide.Ton.NEUTRE, "fa-search", "Aucun résultat",
                    "Aucun paiement ne correspond à « " + terme + " ».",
                    EtatVide.action("Effacer la recherche", () -> {
                        recherche.effacer();
                        appliquerFiltres();
                    }));
        }
        return EtatVide.creer(EtatVide.Ton.NEUTRE, "fa-filter", "Aucun résultat",
                filtre ? "Aucun paiement ne correspond à ce filtre." : "",
                EtatVide.action("Réinitialiser les filtres", () -> {
                    filtreMode.setValue(TOUS_MODES);
                    filtreStatut.setValue(TOUS_STATUTS);
                    filtrePeriode.setValue(TOUTE_PERIODE);
                }));
    }

    /** "Espèces" -> ESPECES : l'ecran affiche, la base stocke le code. */
    private static String codeMode(String libelle) {
        if (libelle == null) {
            return null;
        }
        return libelle.trim().toUpperCase(Locale.ROOT).replace(' ', '_');
    }

    // ----------------------------------------------------------- indicateurs

    private void majIndicateurs() {
        double total = totalValide(filtrees);
        long nbFiltres = filtrees.size();
        totalEncaisse.setText(montantCompact(total));
        metaEncaisse.setText(nbFiltres == 0 ? "FCFA · aucun paiement"
                : "FCFA · " + nbFiltres + (nbFiltres > 1 ? " paiements filtrés" : " paiement filtré"));

        LocalDate aujourdHui = LocalDate.now();
        List<Ligne> duJour = toutes.stream()
                .filter(l -> estValide(l.paiement()))
                .filter(l -> l.paiement().getDatePaiement() != null
                        && aujourdHui.equals(l.paiement().getDatePaiement().toLocalDate()))
                .toList();
        caisseDuJour.setText(montantCompact(totalValide(duJour)));
        metaCaisse.setText("FCFA · " + duJour.size()
                + (duJour.size() > 1 ? " règlements aujourd'hui" : " règlement aujourd'hui"));

        List<Ligne> attente = toutes.stream().filter(l -> estEnAttente(l.paiement())).toList();
        montantEnAttente.setText(montantCompact(totalValide(attente)));
        metaEnAttente.setText(attente.isEmpty() ? "FCFA · rien à valider"
                : "FCFA · " + attente.size()
                        + (attente.size() > 1 ? " règlements à valider" : " règlement à valider"));
    }

    private static double totalValide(List<Ligne> lignes) {
        return lignes.stream()
                .filter(l -> estValide(l.paiement()))
                .mapToDouble(l -> l.paiement().getMontant())
                .sum();
    }

    private static String montantCompact(double montant) {
        return String.format("%,.0f", montant).replace(',', ' ');
    }

    @FXML
    private void onNouveauPaiement(ActionEvent event) {
        if (!peutEnregistrer()) {
            Toast.erreur(boutonEncaisser, "Accès refusé : votre rôle ne permet pas d’encaisser un paiement.");
            return;
        }
        fermerPanneau();
        if (shell != null) {
            shell.ouvrirEcran("ajouter-paiement", "Encaisser un paiement");
        }
    }

    private static boolean peutEnregistrer() {
        return AuthorizationService.estAutorise(Permission.PAYMENT_CREATE);
    }

    private static boolean peutRembourser() {
        return AuthorizationService.estAutorise(Permission.PAYMENT_REFUND);
    }

    @FXML
    private void onExporter(ActionEvent event) {
        if (filtrees.isEmpty()) {
            Toast.info(boutonExporter, "Aucun paiement à exporter avec ces filtres.");
            return;
        }
        FileChooser choix = new FileChooser();
        choix.setTitle("Exporter les paiements");
        choix.getExtensionFilters().add(new FileChooser.ExtensionFilter("Fichier CSV (*.csv)", "*.csv"));
        choix.setInitialFileName("paiements-" + LocalDate.now() + ".csv");
        Window fenetre = boutonExporter.getScene() == null ? null : boutonExporter.getScene().getWindow();
        File fichier = choix.showSaveDialog(fenetre);
        if (fichier == null) {
            return;
        }
        String contenu = construireCsv(filtrees);
        int nombre = filtrees.size();
        Task<Void> tache = new Task<>() {
            @Override
            protected Void call() throws IOException {
                Files.writeString(fichier.toPath(), contenu, StandardCharsets.UTF_8);
                return null;
            }
        };
        tache.setOnSucceeded(e -> Toast.succes(boutonExporter,
                nombre + (nombre > 1 ? " paiements exportés vers " : " paiement exporté vers ")
                        + fichier.getName() + "."));
        tache.setOnFailed(e -> Toast.erreur(boutonExporter,
                "Export impossible : le fichier n'a pas pu être écrit."));
        Thread fil = new Thread(tache, "gymfit-export-paiements");
        fil.setDaemon(true);
        fil.start();
    }

    private static String construireCsv(List<Ligne> lignes) {
        StringBuilder sb = new StringBuilder();
        sb.append('\uFEFF');
        sb.append("Référence;Date;Heure;Adhérent;Numéro;Montant FCFA;Mode;Statut;Abonnement\n");
        for (Ligne l : lignes) {
            Paiement p = l.paiement();
            sb.append(csv(lReference(l))).append(';')
                    .append(csv(p.getDatePaiement() == null ? "" : Formats.dateCourte(p.getDatePaiement().toLocalDate()))).append(';')
                    .append(csv(p.getDatePaiement() == null ? "" : Formats.HEURE.format(p.getDatePaiement()))).append(';')
                    .append(csv(l.nom())).append(';')
                    .append(csv(l.membre() == null ? "" : l.membre().getNumeroMembre())).append(';')
                    .append(csv(String.format(Locale.ROOT, "%.0f", p.getMontant()))).append(';')
                    .append(csv(Formats.modePaiement(p.getModePaiement()))).append(';')
                    .append(csv(libelleStatut(p.getStatut()))).append(';')
                    .append(csv(l.abonnement() == null ? "" : Formats.capitaliser(l.abonnement().getType())))
                    .append('\n');
        }
        return sb.toString();
    }

    private static String csv(String valeur) {
        if (valeur == null) {
            return "";
        }
        String propre = valeur.replace('\n', ' ').replace('\r', ' ');
        return propre.contains(";") || propre.contains("\"")
                ? "\"" + propre.replace("\"", "\"\"") + "\""
                : propre;
    }

    private void valider(Ligne l) {
        if (!peutValiderManuellement(l.paiement()) || !peutEnregistrer()) {
            Toast.erreur(tablePaiements,
                    "Seul un paiement en espèces en attente peut être validé manuellement.");
            return;
        }
        Paiement paiement = copiePaiement(l.paiement());
        Task<String> tache = new Task<>() {
            @Override
            protected String call() {
                return paiementService.validerManuellement(paiement);
            }
        };
        tache.setOnSucceeded(e -> {
            l.paiement().setStatut(STATUT_PAYE);
            String statutAbonnement = tache.getValue();
            String message = "Règlement de " + Formats.montant(l.paiement().getMontant())
                    + " validé pour " + l.nom() + ".";
            if (Abonnement.EN_ATTENTE_ACTIVATION.equalsIgnoreCase(statutAbonnement)) {
                message += " L'abonnement reste à activer car sa période chevauche un autre contrat actif.";
            }
            Toast.succes(tablePaiements, message);
            fermerPanneau();
            charger();
            genererFacture(l);
        });
        tache.setOnFailed(e -> Toast.erreur(tablePaiements,
                "Validation impossible : " + detailErreur(tache.getException())));
        Thread fil = new Thread(tache, "gymfit-validation-paiement");
        fil.setDaemon(true);
        fil.start();
    }

    private void verifierPayDunya(Ligne l) {
        if (!peutEnregistrer()) {
            Toast.erreur(tablePaiements, "Votre rôle ne permet pas de confirmer un paiement.");
            return;
        }
        String token = l.paiement().getTokenPaydunya();
        if (vide(token)) {
            Toast.info(tablePaiements, "Aucun token PayDunya pour ce paiement.");
            return;
        }
        Paiement paiement = copiePaiement(l.paiement());
        Task<ResultatPayDunya> tache = new Task<>() {
            @Override
            protected ResultatPayDunya call() throws Exception {
                PayDunyaClient.Statut statut = payDunya.confirmerPour(paiement);
                String statutAbonnement = paiementService.appliquerStatutPayDunya(paiement, statut);
                return new ResultatPayDunya(statut, statutAbonnement);
            }
        };
        tache.setOnSucceeded(e -> {
            ResultatPayDunya resultat = tache.getValue();
            PayDunyaClient.Statut statut = resultat.statut();
            String valeur = statut.statut() == null ? "" : statut.statut().toUpperCase(Locale.ROOT);
            if ("COMPLETED".equals(valeur)) {
                l.paiement().setStatut(STATUT_PAYE);
                String message = "Paiement confirmé par PayDunya pour " + l.nom() + ".";
                if (Abonnement.EN_ATTENTE_ACTIVATION.equalsIgnoreCase(resultat.statutAbonnement())) {
                    message += " L'abonnement reste à activer car sa période chevauche un autre contrat actif.";
                }
                Toast.succes(tablePaiements, message);
                fermerPanneau();
                charger();
                genererFacture(l);
            } else if ("PENDING".equals(valeur)) {
                Toast.info(tablePaiements, "Le paiement est encore en attente chez PayDunya.");
            } else {
                l.paiement().setStatut(statutPaiement(valeur));
                Toast.erreur(tablePaiements, "Statut PayDunya : " + valeur + ".");
                charger();
            }
        });
        tache.setOnFailed(e -> Toast.erreur(tablePaiements,
                "Vérification PayDunya impossible : " + messageLisiblePayDunya(tache.getException())));
        Thread fil = new Thread(tache, "gymfit-verif-paydunya");
        fil.setDaemon(true);
        fil.start();
    }

    private void creerLienPayDunya(Ligne l) {
        boolean relance = estTerminalPayDunya(l.paiement()) && abonnementEnAttente(l);
        boolean creation = estEnAttente(l.paiement())
                && vide(l.paiement().getTokenPaydunya());
        if (!peutEnregistrer() || !payDunyaConfig.estConfigure() || (!relance && !creation)) {
            Toast.erreur(tablePaiements, "PayDunya doit être configuré pour créer un lien.");
            return;
        }
        Paiement paiement = copiePaiement(l.paiement());
        if (relance || vide(paiement.getReference())) {
            paiement.setReference("PAY-" + paiement.getId() + "-"
                    + UUID.randomUUID().toString().replace("-", ""));
        }
        Task<PayDunyaClient.Facture> tache = new Task<>() {
            @Override
            protected PayDunyaClient.Facture call() throws Exception {
                PayDunyaClient.Facture facture = payDunya.creerFacture(
                        paiement, l.membre(), ModePaiement.fromCode(paiement.getModePaiement()));
                boolean enregistre = relance
                        ? paiementDAO.renouvelerCheckout(paiement.getId(), paiement.getReference(),
                                facture.token(), facture.url())
                        : paiementDAO.enregistrerCheckout(paiement.getId(), paiement.getReference(),
                                facture.token(), facture.url());
                if (!enregistre) {
                    throw new IllegalStateException(
                            "Le paiement n'est plus en attente ou le lien n'a pas pu être enregistré.");
                }
                return facture;
            }
        };
        tache.setOnSucceeded(e -> {
            l.paiement().setReference(paiement.getReference());
            l.paiement().setTokenPaydunya(tache.getValue().token());
            l.paiement().setUrlPaydunya(tache.getValue().url());
            l.paiement().setStatut(STATUT_EN_ATTENTE);
            Toast.succes(tablePaiements, "Lien PayDunya créé pour " + l.nom() + ".");
            charger();
            ouvrirLienPayDunya(tache.getValue().url());
        });
        tache.setOnFailed(e -> Toast.erreur(tablePaiements,
                "Création du lien PayDunya impossible : " + detailErreur(tache.getException())));
        Thread fil = new Thread(tache, "gymfit-paydunya-creation-lien");
        fil.setDaemon(true);
        fil.start();
    }

    private void ouvrirLienPayDunya(String url) {
        if (vide(url)) {
            Toast.info(tablePaiements, "Aucun lien PayDunya n'est enregistré pour ce paiement.");
            return;
        }
        try {
            Desktop.getDesktop().browse(URI.create(url));
        } catch (Exception e) {
            Toast.erreur(tablePaiements,
                    "Impossible d'ouvrir le lien PayDunya. Il reste enregistré sur le paiement.");
        }
    }

    private static boolean peutValiderManuellement(Paiement paiement) {
        return PaiementService.peutValiderManuellement(paiement);
    }

    private static boolean estTerminalPayDunya(Paiement paiement) {
        String statut = paiement == null || paiement.getStatut() == null
                ? "" : paiement.getStatut().toUpperCase(Locale.ROOT);
        return "ANNULE".equals(statut) || "ECHEC".equals(statut) || "EXPIRE".equals(statut);
    }

    private static boolean abonnementEnAttente(Ligne ligne) {
        return ligne.abonnement() != null
                && Abonnement.EN_ATTENTE_PAIEMENT.equalsIgnoreCase(ligne.abonnement().getStatut());
    }

    private static String statutPaiement(String statutPayDunya) {
        return switch (statutPayDunya) {
            case "CANCELLED", "CANCELED" -> "ANNULE";
            case "FAILED" -> "ECHEC";
            case "EXPIRED" -> "EXPIRE";
            default -> STATUT_EN_ATTENTE;
        };
    }

    private static Paiement copiePaiement(Paiement source) {
        Paiement copie = new Paiement();
        copie.setId(source.getId());
        copie.setMembreId(source.getMembreId());
        copie.setAbonnementId(source.getAbonnementId());
        copie.setMontant(source.getMontant());
        copie.setDatePaiement(source.getDatePaiement());
        copie.setModePaiement(source.getModePaiement());
        copie.setStatut(source.getStatut());
        copie.setReference(source.getReference());
        copie.setTokenPaydunya(source.getTokenPaydunya());
        copie.setUrlPaydunya(source.getUrlPaydunya());
        copie.setNomMembre(source.getNomMembre());
        copie.setPrenomMembre(source.getPrenomMembre());
        return copie;
    }

    private static boolean vide(String valeur) {
        return valeur == null || valeur.isBlank();
    }

    private record ResultatPayDunya(PayDunyaClient.Statut statut, String statutAbonnement) { }

    private static String messageLisiblePayDunya(Throwable erreur) {
        Throwable cause = erreur;
        while (cause != null && !(cause instanceof com.sallesport.payment.paydunya.PayDunyaException)
                && cause.getCause() != null) {
            cause = cause.getCause();
        }
        String message = cause == null ? null : cause.getMessage();
        return message == null || message.isBlank()
                ? "PayDunya n'a pas répondu." : message;
    }

    private void annuler(Ligne l) {
        boolean confirme = Dialogue.confirmer(tablePaiements, Dialogue.Ton.DANGER,
                "Annuler le règlement de " + l.nom() + " ?",
                "Le paiement de " + Formats.montant(l.paiement().getMontant())
                        + " ne comptera plus dans les recettes. Cette action est réversible en revalidant.",
                "Annuler le règlement", "Conserver");
        if (!confirme) {
            return;
        }
        changerStatut(l, STATUT_ANNULE,
                "Règlement de " + l.nom() + " annulé.");
    }

    private void changerStatut(Ligne l, String statut, String messageSucces) {
        changerStatut(l, statut, messageSucces, null);
    }

    private void changerStatut(Ligne l, String statut, String messageSucces, Runnable apresSucces) {
        int id = l.paiement().getId();
        Task<Boolean> tache = new Task<>() {
            @Override
            protected Boolean call() {
                return paiementDAO.changerStatut(id, statut);
            }
        };
        tache.setOnSucceeded(e -> {
            if (Boolean.TRUE.equals(tache.getValue())) {
                l.paiement().setStatut(statut);
                Toast.succes(tablePaiements, messageSucces);
                fermerPanneau();
                charger();
                if (apresSucces != null) {
                    apresSucces.run();
                }
            } else {
                Toast.erreur(tablePaiements,
                        "Changement de statut impossible : la base de données a refusé l'opération.");
            }
        });
        tache.setOnFailed(e -> Toast.erreur(tablePaiements,
                "Changement de statut impossible : la base de données ne répond pas."));
        Thread fil = new Thread(tache, "gymfit-statut-paiement");
        fil.setDaemon(true);
        fil.start();
    }

    private void modifier(Ligne l) {
        if (estValide(l.paiement()) || !vide(l.paiement().getTokenPaydunya())
                || !ModePaiement.fromCode(l.paiement().getModePaiement()).isCash()) {
            Toast.erreur(tablePaiements,
                    "Un paiement encaissé ou en ligne ne peut pas être modifié.");
            return;
        }
        fermerPanneau();
        if (shell != null) {
            shell.ouvrirEcran("ajouter-paiement", "Modifier le paiement de " + l.nom(),
                    new AjouterPaiementController.Donnee(AjouterPaiementController.Mode.MODIFIER, l.paiement()));
        }
    }

    /**
     * Ouvre l'aperçu détaillé de la facture attachée à un paiement.
     * La facture est lue hors du fil JavaFX : le dialogue ne s'ouvre qu'une
     * fois le {@code FactureDetail} complet chargé.
     */
    private void voirFacture(Ligne l) {
        int paiementId = l.paiement().getId();
        Task<FactureDetail> tache = new Task<>() {
            @Override
            protected FactureDetail call() {
                return factureService.detailPourPaiement(paiementId);
            }
        };
        tache.setOnSucceeded(e -> FactureDialogue.afficher(
                tablePaiements, tache.getValue(), factureService, this::charger));
        tache.setOnFailed(e -> Toast.info(tablePaiements,
                "Aucune facture pour ce paiement. Validez d'abord le règlement."));
        Thread fil = new Thread(tache, "gymfit-facture-paiement");
        fil.setDaemon(true);
        fil.start();
    }

    /**
     * Émet la facture d'un paiement qui vient d'être validé, exporte son PDF
     * puis ouvre l'aperçu. L'émission est idempotente : revalider un paiement
     * déjà facturé réaffiche la facture existante.
     */
    private void genererFacture(Ligne l) {
        Paiement paiement = l.paiement();
        Task<FactureDetail> tache = new Task<>() {
            @Override
            protected FactureDetail call() {
                FactureDetail facture = factureService.creerPourPaiement(paiement);
                try {
                    Path pdf = new FacturePdfService().exporter(facture);
                    factureService.enregistrerCheminPdf(facture.getId(), pdf.toString());
                } catch (Exception ignore) {
                    // Le dialogue propose « Exporter en PDF » : un échec
                    // d'export initial ne doit pas bloquer l'émission.
                }
                return facture;
            }
        };
        tache.setOnSucceeded(e -> FactureDialogue.afficher(
                tablePaiements, tache.getValue(), factureService, this::charger));
        tache.setOnFailed(e -> Toast.erreur(tablePaiements,
                "Règlement validé, mais la facture n'a pas pu être créée : "
                        + detailErreur(tache.getException())));
        Thread fil = new Thread(tache, "gymfit-facture-emission");
        fil.setDaemon(true);
        fil.start();
    }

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

    private void supprimer(Ligne l) {
        if (!peutEnregistrer() || !estEnAttente(l.paiement())
                || !vide(l.paiement().getTokenPaydunya())) {
            Toast.erreur(tablePaiements,
                    "Seuls les paiements en attente sans lien PayDunya peuvent être supprimés.");
            return;
        }
        boolean confirme = Dialogue.confirmer(tablePaiements, Dialogue.Ton.DANGER,
                "Supprimer le paiement de " + l.nom() + " ?",
                "Le règlement de " + Formats.montant(l.paiement().getMontant())
                        + " sera définitivement supprimé. Cette action est irréversible.",
                "Supprimer le paiement", "Annuler");
        if (!confirme) {
            return;
        }
        int id = l.paiement().getId();
        Task<Boolean> tache = new Task<>() {
            @Override
            protected Boolean call() {
                return paiementDAO.supprimer(id);
            }
        };
        tache.setOnSucceeded(e -> {
            if (Boolean.TRUE.equals(tache.getValue())) {
                Toast.succes(tablePaiements, "Le paiement de " + l.nom() + " a été supprimé.");
                fermerPanneau();
                charger();
            } else {
                Toast.erreur(tablePaiements, "Suppression impossible : la base de données a refusé l'opération.");
            }
        });
        tache.setOnFailed(e -> Toast.erreur(tablePaiements,
                "Suppression impossible : la base de données ne répond pas."));
        Thread fil = new Thread(tache, "gymfit-suppression-paiement");
        fil.setDaemon(true);
        fil.start();
    }

    private void copierRecu(Ligne l) {
        ClipboardContent contenu = new ClipboardContent();
        contenu.putString(texteRecu(l));
        Clipboard.getSystemClipboard().setContent(contenu);
        Toast.succes(tablePaiements, "Reçu de " + l.nom() + " copié dans le presse-papiers.");
    }

    private void fermerPanneau() {
        if (panneauOuvert != null) {
            panneauOuvert.fermer();
            panneauOuvert = null;
        }
    }

    private void ouvrirFiche(Ligne l) {
        Paiement p = l.paiement();
        Membre m = l.membre();
        PanneauLateral panneau = new PanneauLateral("Paiement");

        Label nom = new Label(l.nom());
        nom.getStyleClass().add("fiche__nom");
        nom.setWrapText(true);
        String numero = m == null ? "" : m.getNumeroMembre();
        Label meta = new Label(numero.isBlank()
                ? Formats.modePaiement(p.getModePaiement())
                : numero + " · " + Formats.modePaiement(p.getModePaiement()));
        meta.getStyleClass().add("fiche__meta");
        VBox textes = new VBox(4, nom, meta, new HBox(new BadgeStatut(p.getStatut())));
        HBox identite = new HBox(new Avatar(l.nom(), Avatar.Taille.GRAND,
                m == null ? null : m.getPhoto()), textes);
        identite.getStyleClass().add("fiche__identite");
        panneau.setEntete(identite);

        VBox fiche = new VBox(
                section("PAIEMENT", blocDetails(l)),
                section("ABONNEMENT RÉGLÉ", blocAbonnement(l)),
                section("REÇU", blocRecu(l)),
                section("AUTRES PAIEMENTS DE L'ADHÉRENT", autresPaiements(l)));
        fiche.getStyleClass().add("fiche");
        panneau.setCorps(fiche);

        List<Node> actions = new ArrayList<>();
        if (peutEnregistrer() && estEnAttente(p) && vide(p.getTokenPaydunya())) {
            Button supprimerBouton = new Button("Supprimer");
            supprimerBouton.getStyleClass().addAll("btn", "btn--danger-doux");
            supprimerBouton.setOnAction(e -> supprimer(l));
            actions.add(supprimerBouton);
        }
        Button imprimerBouton = new Button("Voir la facture détaillée");
        imprimerBouton.getStyleClass().addAll("btn", "btn--secondaire");
        imprimerBouton.setOnAction(e -> voirFacture(l));
        actions.add(imprimerBouton);
        if (estEnAttente(p) && !vide(p.getTokenPaydunya())) {
            if (!vide(p.getUrlPaydunya())) {
                Button ouvrirBouton = new Button("Ouvrir PayDunya");
                ouvrirBouton.getStyleClass().addAll("btn", "btn--secondaire");
                ouvrirBouton.setOnAction(e -> ouvrirLienPayDunya(p.getUrlPaydunya()));
                actions.add(ouvrirBouton);
            }
            if (peutEnregistrer()) {
                Button verifierBouton = new Button("Vérifier PayDunya");
                verifierBouton.getStyleClass().addAll("btn", "btn--primaire");
                verifierBouton.setOnAction(e -> verifierPayDunya(l));
                actions.add(verifierBouton);
            }
        } else if (estEnAttente(p) && !ModePaiement.fromCode(p.getModePaiement()).isCash()
                && payDunyaConfig.estConfigure() && peutEnregistrer()) {
            Button lienBouton = new Button("Créer le lien PayDunya");
            lienBouton.getStyleClass().addAll("btn", "btn--primaire");
            lienBouton.setOnAction(e -> creerLienPayDunya(l));
            actions.add(lienBouton);
        } else if (estTerminalPayDunya(p) && !ModePaiement.fromCode(p.getModePaiement()).isCash()
                && abonnementEnAttente(l) && payDunyaConfig.estConfigure() && peutEnregistrer()) {
            Button relancerBouton = new Button("Réessayer PayDunya");
            relancerBouton.getStyleClass().addAll("btn", "btn--primaire");
            relancerBouton.setOnAction(e -> creerLienPayDunya(l));
            actions.add(relancerBouton);
        } else if (peutValiderManuellement(p) && peutEnregistrer()) {
                Button validerBouton = new Button("Valider le règlement");
                validerBouton.getStyleClass().addAll("btn", "btn--primaire");
                validerBouton.setOnAction(e -> valider(l));
                actions.add(validerBouton);
        } else if (estValide(p) && peutRembourser()) {
            Button annulerBouton = new Button("Annuler / rembourser");
            annulerBouton.getStyleClass().addAll("btn", "btn--secondaire");
            annulerBouton.setOnAction(e -> annuler(l));
            actions.add(annulerBouton);
        }
        panneau.setPied(actions.toArray(Node[]::new));
        panneau.setOnFerme(() -> panneauOuvert = null);

        panneauOuvert = panneau;
        if (shell != null) {
            shell.afficherPanneau(panneau);
        } else {
            panneau.ouvrir(zoneTableau);
        }
    }

    private static VBox section(String titre, Node contenu) {
        Label t = new Label(titre);
        t.getStyleClass().add("fiche__titre-section");
        VBox s = new VBox(t, contenu);
        s.getStyleClass().add("fiche__section");
        return s;
    }

    private static Node blocDetails(Ligne l) {
        Paiement p = l.paiement();
        Label montant = new Label(Formats.montant(p.getMontant()));
        montant.getStyleClass().add("fiche__valeur-forte");
        Label quand = new Label(Formats.dateRelative(p.getDatePaiement(), LocalDateTime.now()));
        quand.getStyleClass().add("fiche__meta");

        BadgeStatut statut = new BadgeStatut(p.getStatut());
        Region pousse = new Region();
        HBox.setHgrow(pousse, Priority.ALWAYS);
        HBox bas = new HBox(8, statut, pousse);
        bas.setAlignment(Pos.CENTER_LEFT);

        GridPane grille = new GridPane();
        grille.getStyleClass().add("grille-infos");
        ligneInfo(grille, 0, "Date", horodatage(p.getDatePaiement()));
        ligneInfo(grille, 1, "Mode", Formats.modePaiement(p.getModePaiement()));
        ligneInfo(grille, 2, "Référence", lReference(l));
        ligneInfo(grille, 3, "Statut", Statuts.rendu(p.getStatut()).libelle());

        VBox encadre = new VBox(montant, quand, bas, grille);
        encadre.getStyleClass().add("fiche__encadre");
        return encadre;
    }

    private static Node blocAbonnement(Ligne l) {
        Abonnement a = l.abonnement();
        if (a == null) {
            return texteVide("Abonnement introuvable : il a peut-être été supprimé.");
        }
        Label type = new Label(Formats.capitaliser(a.getType()));
        type.getStyleClass().add("fiche__valeur-forte");
        Label periode = new Label("Du " + Formats.date(a.getDateDebut())
                + " au " + Formats.date(a.getDateFin()));
        periode.getStyleClass().add("fiche__meta");
        Label prix = new Label(Formats.montant(a.getPrix()));
        prix.getStyleClass().add("montant");
        BadgeStatut statut = new BadgeStatut(a.getStatut());
        Region pousse = new Region();
        HBox.setHgrow(pousse, Priority.ALWAYS);
        HBox bas = new HBox(8, statut, pousse, prix);
        bas.setAlignment(Pos.CENTER_LEFT);
        VBox encadre = new VBox(type, periode, bas);
        encadre.getStyleClass().add("fiche__encadre");
        return encadre;
    }

    private static Node blocRecu(Ligne l) {
        Label texte = new Label(texteRecu(l));
        texte.getStyleClass().add("recu");
        texte.setWrapText(true);
        texte.setMaxWidth(Double.MAX_VALUE);
        VBox encadre = new VBox(texte);
        encadre.getStyleClass().add("fiche__encadre");
        return encadre;
    }

    private static String texteRecu(Ligne l) {
        Paiement p = l.paiement();
        StringBuilder sb = new StringBuilder();
        sb.append("REÇU DE PAIEMENT").append('\n');
        sb.append("Référence : ").append(lReference(l)).append('\n');
        sb.append("Date       : ").append(horodatage(p.getDatePaiement())).append('\n');
        sb.append("Adhérent   : ").append(l.nom())
                .append(l.membre() == null || l.membre().getNumeroMembre() == null
                        ? "" : " (" + l.membre().getNumeroMembre() + ")")
                .append('\n');
        if (l.abonnement() != null) {
            sb.append("Formule    : ").append(Formats.capitaliser(l.abonnement().getType()))
                    .append(" — du ").append(Formats.dateCourte(l.abonnement().getDateDebut()))
                    .append(" au ").append(Formats.dateCourte(l.abonnement().getDateFin())).append('\n');
        }
        sb.append("Montant    : ").append(Formats.montant(p.getMontant())).append('\n');
        sb.append("Mode       : ").append(Formats.modePaiement(p.getModePaiement())).append('\n');
        sb.append("Statut     : ").append(libelleStatut(p.getStatut())).append('\n');
        return sb.toString();
    }

    private static String horodatage(LocalDateTime quand) {
        return quand == null ? Formats.VIDE
                : Formats.dateCourte(quand.toLocalDate()) + " à " + Formats.HEURE.format(quand);
    }

    private static String libelleStatut(String code) {
        return Statuts.rendu(code).libelle();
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

    private Node autresPaiements(Ligne l) {
        if (l.membre() == null) {
            return texteVide("Fiche adhérent introuvable.");
        }
        List<Paiement> connus = new ArrayList<>();
        for (Ligne autre : toutes) {
            if (autre.membre() != null && autre.membre().getId() == l.membre().getId()
                    && autre.paiement().getId() != l.paiement().getId()) {
                connus.add(autre.paiement());
            }
        }
        if (connus.isEmpty()) {
            return texteVide("C'est le seul paiement enregistré pour cet adhérent.");
        }
        connus.sort(Comparator.comparing(Paiement::getDatePaiement,
                Comparator.nullsLast(Comparator.reverseOrder())));
        VBox liste = new VBox(4);
        for (Paiement p : connus) {
            Label quand = new Label(Formats.dateRelative(p.getDatePaiement(), LocalDateTime.now()));
            quand.getStyleClass().add("info__valeur");
            Label mode = new Label(Formats.modePaiement(p.getModePaiement()));
            mode.getStyleClass().add("fiche__meta");
            Region pousse = new Region();
            HBox.setHgrow(pousse, Priority.ALWAYS);
            Label montant = new Label(Formats.montant(p.getMontant()));
            montant.getStyleClass().add("montant");
            HBox ligne = new HBox(new VBox(2, quand, mode), pousse, montant, new BadgeStatut(p.getStatut()));
            ligne.setAlignment(Pos.CENTER_LEFT);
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
}
