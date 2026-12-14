package com.sallesport.controller;

import com.sallesport.dao.PresencePhysiqueDAO;
import com.sallesport.dao.PresencePhysiqueDAO.FiltreHistorique;
import com.sallesport.dao.PresencePhysiqueDAO.LigneHistorique;
import com.sallesport.dao.PresencePhysiqueDAO.PageHistorique;
import com.sallesport.security.AuthorizationService;
import com.sallesport.shared.enums.Permission;
import com.sallesport.shell.ShellController;
import com.sallesport.shell.VueGymFit;
import com.sallesport.ui.data.Avatar;
import com.sallesport.ui.data.BadgeStatut;
import com.sallesport.ui.data.BarrePagination;
import com.sallesport.ui.data.BoutonRetour;
import com.sallesport.ui.data.Statuts;
import com.sallesport.ui.form.ChampRecherche;
import com.sallesport.ui.form.Selects;
import com.sallesport.ui.overlay.Dialogue;
import com.sallesport.ui.overlay.Toast;
import com.sallesport.util.MatriculeUtil;

import javafx.application.Platform;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.net.URL;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.function.Function;

/**
 * Historique paginé des pointages : filtres date / adhérent / source / statut,
 * et annulation d'un pointage réservée aux profils disposant de
 * {@link Permission#PRESENCE_OVERRIDE}.
 *
 * <p>Toutes les lectures et écritures passent par un {@link Task} : le thread
 * JavaFX ne touche jamais la base.</p>
 */
public class PresencesHistoriqueController implements Initializable, VueGymFit {

    private static final DateTimeFormatter DATE_HEURE =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final String TOUS = "Toutes";
    private static final String TOUS_STATUTS = "Tous les statuts";
    private static final List<String> CLASSES_BADGE = List.of(
            "badge--succes", "badge--alerte", "badge--erreur", "badge--neutre", "badge--info");

    @FXML private BoutonRetour boutonRetour;
    @FXML private DatePicker filtreDu;
    @FXML private DatePicker filtreAu;
    @FXML private ChampRecherche filtreAdherent;
    @FXML private ComboBox<String> filtreSource;
    @FXML private ComboBox<String> filtreStatut;
    @FXML private Label resumeFiltres;
    @FXML private Label labelCompte;
    @FXML private StackPane zoneTableau;
    @FXML private TableView<LigneHistorique> tableHistorique;
    @FXML private TableColumn<LigneHistorique, String> colDate;
    @FXML private TableColumn<LigneHistorique, LigneHistorique> colAdherent;
    @FXML private TableColumn<LigneHistorique, String> colSource;
    @FXML private TableColumn<LigneHistorique, String> colStatut;
    @FXML private TableColumn<LigneHistorique, String> colOperateur;
    @FXML private TableColumn<LigneHistorique, String> colMotif;
    @FXML private TableColumn<LigneHistorique, LigneHistorique> colActions;
    @FXML private BarrePagination pagination;

    private final PresencePhysiqueDAO presenceDAO = new PresencePhysiqueDAO();

    private ShellController shell;
    private boolean chargement;
    private boolean rechargementDemande;

    @Override
    public void setShell(ShellController shell) {
        this.shell = shell;
        if (boutonRetour != null) {
            boutonRetour.setShell(shell);
        }
    }

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        configurerFiltres();
        configurerColonnes();

        tableHistorique.setFixedCellSize(52);
        tableHistorique.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        tableHistorique.setPlaceholder(new Label("Aucun pointage ne correspond à ces filtres."));

        pagination.setOnChangement(this::chargerPage);
        chargerPage();
    }

    // =========================================================
    // FILTRES
    // =========================================================

    private void configurerFiltres() {
        Selects.configurer(filtreDu);
        Selects.configurer(filtreAu);

        filtreSource.getItems().setAll(TOUS, "QR code", "USB", "Caméra", "Manuel", "Accueil");
        Selects.configurer(filtreSource, Function.identity());
        filtreSource.setValue(TOUS);

        filtreStatut.getItems().setAll(TOUS_STATUTS, "Présent", "Refusé", "Doublon", "Annulé");
        Selects.configurer(filtreStatut, Function.identity());
        filtreStatut.setValue(TOUS_STATUTS);

        filtreAdherent.setOnRecherche(terme -> chargerPage());
        filtreSource.valueProperty().addListener((o, a, n) -> chargerPage());
        filtreStatut.valueProperty().addListener((o, a, n) -> chargerPage());
        filtreDu.valueProperty().addListener((o, a, n) -> chargerPage());
        filtreAu.valueProperty().addListener((o, a, n) -> chargerPage());
    }

    @FXML
    private void onAppliquer() {
        chargerPage();
    }

    @FXML
    private void onReinitialiser() {
        filtreDu.setValue(null);
        filtreAu.setValue(null);
        filtreAdherent.setTexte("");
        filtreSource.setValue(TOUS);
        filtreStatut.setValue(TOUS_STATUTS);
        chargerPage();
    }

    @FXML
    private void onActualiser() {
        chargerPage();
    }

    private FiltreHistorique filtreCourant() {
        return new FiltreHistorique(
                filtreDu.getValue(),
                filtreAu.getValue(),
                filtreAdherent.getTexte(),
                codeSource(filtreSource.getValue()),
                codeStatut(filtreStatut.getValue()));
    }

    /** Traduit le libellé affiché en code stocké en base. */
    private static String codeSource(String libelle) {
        if (libelle == null || TOUS.equals(libelle)) {
            return "";
        }
        return switch (libelle) {
            case "QR code" -> "QR_CODE";
            case "USB" -> "USB";
            case "Caméra" -> "CAMERA";
            case "Manuel" -> "MANUEL";
            case "Accueil" -> "ACCUEIL";
            default -> libelle;
        };
    }

    private static String codeStatut(String libelle) {
        if (libelle == null || TOUS_STATUTS.equals(libelle)) {
            return "";
        }
        return switch (libelle) {
            case "Présent" -> "ACCEPTE";
            case "Refusé" -> "REFUSE";
            case "Doublon" -> "DOUBLON";
            case "Annulé" -> "ANNULE";
            default -> libelle;
        };
    }

    // =========================================================
    // COLONNES
    // =========================================================

    private void configurerColonnes() {
        colDate.setCellValueFactory(c -> new SimpleStringProperty(
                formaterDate(c.getValue().presentLe())));

        colAdherent.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue()));
        colAdherent.setCellFactory(colonne -> new TableCell<>() {
            @Override
            protected void updateItem(LigneHistorique ligne, boolean vide) {
                super.updateItem(ligne, vide);
                if (vide || ligne == null) {
                    setText(null);
                    setGraphic(null);
                    return;
                }
                HBox zone = new HBox(10,
                        new Avatar(ligne.nomComplet(), Avatar.Taille.NORMAL,
                                ligne.photo(), ligne.membreId()));
                zone.setAlignment(Pos.CENTER_LEFT);

                Label nom = new Label(ligne.nomComplet());
                nom.getStyleClass().add("cellule-identite__nom");
                Label matricule = new Label(MatriculeUtil.versAffichage(ligne.numeroMembre()));
                matricule.getStyleClass().add("cellule-identite__meta");
                VBox textes = new VBox(2, nom, matricule);
                textes.setMinWidth(0);
                textes.setAlignment(Pos.CENTER_LEFT);
                zone.getChildren().add(textes);

                setText(null);
                setGraphic(zone);
            }
        });

        colSource.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().source()));
        colSource.setCellFactory(colonne -> new TableCell<>() {
            private final Label badge = new Label();

            @Override
            protected void updateItem(String source, boolean vide) {
                super.updateItem(source, vide);
                if (vide) {
                    setText(null);
                    setGraphic(null);
                    return;
                }
                appliquerBadgeSource(badge, source);
                setText(null);
                setGraphic(badge);
            }
        });

        colStatut.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().resultat()));
        colStatut.setCellFactory(colonne -> new TableCell<>() {
            @Override
            protected void updateItem(String resultat, boolean vide) {
                super.updateItem(resultat, vide);
                if (vide) {
                    setText(null);
                    setGraphic(null);
                    return;
                }
                Statuts.Ton ton = switch (normaliser(resultat)) {
                    case "ANNULE" -> Statuts.Ton.NEUTRE;
                    case "REFUSE" -> Statuts.Ton.ERREUR;
                    case "DEJA_POINTE", "DOUBLON" -> Statuts.Ton.ALERTE;
                    default -> Statuts.Ton.SUCCES;
                };
                setText(null);
                setGraphic(new BadgeStatut(libelleStatut(resultat), ton));
            }
        });

        colOperateur.setCellValueFactory(c -> new SimpleStringProperty(
                vide(c.getValue().operateur()) ? "—" : c.getValue().operateur()));

        colMotif.setCellValueFactory(c -> new SimpleStringProperty(
                vide(c.getValue().motif()) ? "—" : c.getValue().motif()));
        colMotif.setCellFactory(colonne -> new TableCell<>() {
            @Override
            protected void updateItem(String motif, boolean vide) {
                super.updateItem(motif, vide);
                if (vide) {
                    setText(null);
                    setTooltip(null);
                    return;
                }
                setText(motif);
                setTooltip(vide(motif) || "—".equals(motif)
                        ? null : new javafx.scene.control.Tooltip(motif));
            }
        });

        boolean peutAnnuler = AuthorizationService.estAutorise(Permission.PRESENCE_OVERRIDE);
        colActions.setVisible(peutAnnuler);
        colActions.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue()));
        colActions.setCellFactory(colonne -> new TableCell<>() {
            private final Button bouton = new Button("Annuler");

            {
                bouton.getStyleClass().addAll("btn", "btn--danger", "btn--sm");
            }

            @Override
            protected void updateItem(LigneHistorique ligne, boolean vide) {
                super.updateItem(ligne, vide);
                if (vide || ligne == null || !ligne.annulable() || !peutAnnuler) {
                    setText(null);
                    setGraphic(null);
                    return;
                }
                bouton.setOnAction(e -> annuler(ligne));
                setText(null);
                setGraphic(bouton);
            }
        });
    }

    // =========================================================
    // CHARGEMENT
    // =========================================================

    private void chargerPage() {
        if (chargement) {
            rechargementDemande = true;
            return;
        }
        chargement = true;
        FiltreHistorique filtre = filtreCourant();
        int debut = pagination.getDebut();
        int taille = pagination.getTaillePage();
        labelCompte.setText("Chargement…");
        afficherResumeFiltres(filtre);

        Task<PageHistorique> tache = new Task<>() {
            @Override
            protected PageHistorique call() {
                return presenceDAO.historique(filtre, debut, taille);
            }
        };
        tache.setOnSucceeded(e -> {
            chargement = false;
            PageHistorique page = tache.getValue();
            tableHistorique.setItems(FXCollections.observableArrayList(page.lignes()));
            pagination.setTotal(page.total());
            labelCompte.setText(page.total() == 1
                    ? "1 pointage" : page.total() + " pointages");
            relancerSiDemande();
        });
        tache.setOnFailed(e -> {
            chargement = false;
            tableHistorique.setItems(FXCollections.observableArrayList());
            labelCompte.setText("Historique indisponible");
            Throwable erreur = tache.getException();
            Toast.erreur(zoneTableau, "Lecture de l'historique impossible : "
                    + messageErreur(erreur));
            relancerSiDemande();
        });
        demarrer(tache, "gymfit-historique-presences");
    }

    private void afficherResumeFiltres(FiltreHistorique filtre) {
        StringBuilder resume = new StringBuilder();
        if (filtre.du() != null) {
            resume.append("du ").append(filtre.du());
        }
        if (filtre.au() != null) {
            if (!resume.isEmpty()) {
                resume.append(' ');
            }
            resume.append("au ").append(filtre.au());
        }
        if (!vide(filtre.adherent())) {
            if (!resume.isEmpty()) {
                resume.append(" · ");
            }
            resume.append('«').append(filtre.adherent().trim()).append('»');
        }
        resumeFiltres.setText(resume.isEmpty() ? "Tous les pointages" : resume.toString());
    }

    private void relancerSiDemande() {
        if (rechargementDemande) {
            rechargementDemande = false;
            chargerPage();
        }
    }

    // =========================================================
    // ANNULATION (RÉCEPTION)
    // =========================================================

    private void annuler(LigneHistorique ligne) {
        if (!AuthorizationService.estAutorise(Permission.PRESENCE_OVERRIDE)) {
            Toast.erreur(zoneTableau, "Seule la réception peut annuler un pointage.");
            return;
        }
        TextField motif = new TextField();
        motif.getStyleClass().add("champ-saisie");
        motif.setPromptText("Motif d'annulation (obligatoire)");
        VBox saisie = new VBox(6, new Label("Motif"), motif);

        boolean confirme = Dialogue.demander(zoneTableau,
                "Annuler ce pointage ?",
                ligne.nomComplet() + " · " + formaterDate(ligne.presentLe())
                        + ". L'annulation reste tracée dans l'historique.",
                saisie,
                () -> {
                    String texte = motif.getText() == null ? "" : motif.getText().trim();
                    if (texte.isEmpty()) {
                        return "Le motif d'annulation est obligatoire.";
                    }
                    if (texte.length() > 220) {
                        return "Le motif ne peut pas dépasser 220 caractères.";
                    }
                    return null;
                },
                "Annuler le pointage");
        if (!confirme) {
            return;
        }

        String justification = motif.getText().trim();
        Task<Boolean> tache = new Task<>() {
            @Override
            protected Boolean call() {
                return presenceDAO.annulerPointage(ligne.presenceId(), justification);
            }
        };
        tache.setOnSucceeded(e -> {
            Toast.succes(zoneTableau, "Pointage annulé. L'action est tracée.");
            chargerPage();
        });
        tache.setOnFailed(e -> Toast.erreur(zoneTableau,
                "Annulation impossible : " + messageErreur(tache.getException())));
        demarrer(tache, "gymfit-annulation-presence");
    }

    // =========================================================
    // OUTILS
    // =========================================================

    @Override
    public void fermer() {
        rechargementDemande = false;
    }

    static String libelleStatut(String resultat) {
        return switch (normaliser(resultat)) {
            case "ANNULE" -> "Annulé";
            case "REFUSE" -> "Refusé";
            case "DEJA_POINTE", "DOUBLON" -> "Doublon";
            default -> "Présent";
        };
    }

    private static void appliquerBadgeSource(Label badge, String source) {
        String valeur = normaliser(source);
        badge.setText(switch (valeur) {
            case "QR_CODE" -> "QR code";
            case "USB" -> "USB";
            case "CAMERA" -> "Caméra";
            case "MANUEL" -> "Manuel";
            case "ACCUEIL" -> "Accueil";
            default -> valeur.isEmpty() ? "-" : source;
        });
        badge.getStyleClass().removeAll(CLASSES_BADGE);
        badge.getStyleClass().add(switch (valeur) {
            case "QR_CODE", "USB", "CAMERA" -> "badge--primaire";
            case "MANUEL" -> "badge--info";
            default -> "badge--neutre";
        });
    }

    private static String formaterDate(LocalDateTime date) {
        return date == null ? "—" : date.format(DATE_HEURE);
    }

    private static String normaliser(String valeur) {
        return valeur == null ? "" : valeur.trim().toUpperCase(Locale.ROOT);
    }

    private static boolean vide(String valeur) {
        return valeur == null || valeur.isBlank();
    }

    private static String messageErreur(Throwable erreur) {
        if (erreur == null) {
            return "Erreur inconnue.";
        }
        String message = erreur.getMessage();
        return message == null || message.isBlank()
                ? erreur.getClass().getSimpleName() : message;
    }

    private static void demarrer(Task<?> tache, String nom) {
        Thread fil = new Thread(tache, nom);
        fil.setDaemon(true);
        fil.start();
    }
}
