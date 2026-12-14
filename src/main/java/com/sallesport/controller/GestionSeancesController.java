package com.sallesport.controller;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

import com.sallesport.dao.SeanceDAO;
import com.sallesport.model.LigneSeance;
import com.sallesport.shell.ShellController;
import com.sallesport.shell.VueGymFit;
import com.sallesport.ui.form.ChampRecherche;
import com.sallesport.ui.overlay.BoutonsDialogue;

import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.stage.Window;

public class GestionSeancesController implements VueGymFit {

    private static final DateTimeFormatter JOUR = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter JOUR_COURT = DateTimeFormatter.ofPattern("d MMM", Locale.FRENCH);
    private static final DateTimeFormatter JOUR_LONG = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.FRENCH);

    @FXML
    private TableView<LigneSeance> tableSeances;
    @FXML
    private TableColumn<LigneSeance, String> colNom;
    @FXML
    private TableColumn<LigneSeance, String> colType;
    @FXML
    private TableColumn<LigneSeance, String> colCoach;
    @FXML
    private TableColumn<LigneSeance, LocalDate> colDate;
    @FXML
    private TableColumn<LigneSeance, String> colHoraire;
    @FXML
    private TableColumn<LigneSeance, String> colSalle;
    @FXML
    private TableColumn<LigneSeance, LigneSeance> colPlaces;
    @FXML
    private TableColumn<LigneSeance, String> colStatut;
    @FXML
    private Label kpiAujourdhui;
    @FXML
    private Label kpiSemaine;
    @FXML
    private Label kpiTaux;
    @FXML
    private Label kpiCompletes;
    @FXML
    private ChampRecherche champRecherche;
    @FXML
    private ComboBox<String> filtreType;
    @FXML
    private ComboBox<String> filtreStatut;
    @FXML
    private ToggleGroup groupeVue;
    @FXML
    private ToggleButton btnVueListe;
    @FXML
    private ToggleButton btnVueSemaine;
    @FXML
    private HBox barreSemaine;
    @FXML
    private Label labelSemaine;
    @FXML
    private Label labelCompte;
    @FXML
    private StackPane zoneVues;
    @FXML
    private Button btnParticipants;
    @FXML
    private Button btnModifier;
    @FXML
    private Button btnAnnuler;

    private final SeanceDAO seanceDAO = new SeanceDAO();
    private final ObservableList<LigneSeance> toutes = FXCollections.observableArrayList();
    private final FilteredList<LigneSeance> visibles = new FilteredList<>(toutes, l -> true);
    private PlanningSemaine planning;
    private LocalDate lundiAffiche = LocalDate.now().with(DayOfWeek.MONDAY);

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

    @FXML
    public void initialize() {
        configurerColonnes();

        tableSeances.setRowFactory(tv -> {
            TableRow<LigneSeance> ligne = new TableRow<>();
            ligne.setOnMouseClicked(e -> {
                if (e.getClickCount() == 2 && !ligne.isEmpty()) {
                    ouvrirParticipants();
                }
            });
            return ligne;
        });

        filtreType.setItems(FXCollections.observableArrayList("Tous les types"));
        filtreType.getItems().addAll(StylesSeance.TYPES);
        filtreType.setValue("Tous les types");
        filtreStatut.setItems(FXCollections.observableArrayList(
                "Tous les statuts", "À venir", "En cours", "Complète", "Terminée", "Annulée"));
        filtreStatut.setValue("Tous les statuts");
        champRecherche.setOnRecherche(terme -> appliquerFiltre(terme));
        filtreType.valueProperty().addListener((obs, ancien, nouveau) -> appliquerFiltre());
        filtreStatut.valueProperty().addListener((obs, ancien, nouveau) -> appliquerFiltre());

        SortedList<LigneSeance> triees = new SortedList<>(visibles);
        triees.comparatorProperty().bind(tableSeances.comparatorProperty());
        tableSeances.setItems(triees);

        planning = new PlanningSemaine(this::ouvrirDepuisPlanning);
        planning.setVisible(false);
        planning.setManaged(false);
        zoneVues.getChildren().add(planning);
        groupeVue.selectedToggleProperty().addListener((obs, ancien, nouveau) -> {
            if (nouveau == null) {
                groupeVue.selectToggle(ancien);
                return;
            }
            afficherVue(nouveau == btnVueSemaine);
            actualiserStylesVue(nouveau == btnVueSemaine);
        });
        afficherVue(false);
        actualiserStylesVue(false);

        var aucuneSelection = tableSeances.getSelectionModel().selectedItemProperty().isNull();
        btnParticipants.disableProperty().bind(aucuneSelection);
        btnModifier.disableProperty().bind(aucuneSelection);
        btnAnnuler.disableProperty().bind(aucuneSelection);

        chargerSeances();
    }

    private void configurerColonnes() {
        colNom.setCellValueFactory(new PropertyValueFactory<>("nom"));
        colType.setCellValueFactory(new PropertyValueFactory<>("type"));
        colCoach.setCellValueFactory(new PropertyValueFactory<>("nomCoach"));
        colDate.setCellValueFactory(new PropertyValueFactory<>("dateSeance"));
        colHoraire.setCellValueFactory(new PropertyValueFactory<>("horaire"));
        colSalle.setCellValueFactory(new PropertyValueFactory<>("salle"));
        colPlaces.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue()));
        colStatut.setCellValueFactory(new PropertyValueFactory<>("statut"));

        colDate.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(LocalDate date, boolean vide) {
                super.updateItem(date, vide);
                setText(vide || date == null ? null : date.format(JOUR));
            }
        });
        colType.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(String type, boolean vide) {
                super.updateItem(type, vide);
                setText(vide ? null : type);
                setStyle(vide ? "" : "-fx-font-weight: bold; -fx-text-fill: " + StylesSeance.couleurType(type) + ";");
            }
        });
        colStatut.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(String statut, boolean vide) {
                super.updateItem(statut, vide);
                setText(vide ? null : statut);
                setStyle(vide ? "" : "-fx-font-weight: bold; -fx-text-fill: " + StylesSeance.couleurStatut(statut) + ";");
            }
        });
        colPlaces.setCellFactory(col -> new TableCell<>() {
            private final ProgressBar barre = new ProgressBar(0);
            private final Label texte = new Label();
            private final HBox boite = new HBox(8, barre, texte);

            {
                barre.setPrefWidth(56);
                boite.setAlignment(Pos.CENTER_LEFT);
            }

            @Override
            protected void updateItem(LigneSeance l, boolean vide) {
                super.updateItem(l, vide);
                if (vide || l == null) {
                    setGraphic(null);
                    return;
                }
                barre.setProgress(l.getCapacite() == 0 ? 0 : Math.min(1.0, (double) l.getInscrits() / l.getCapacite()));
                texte.setText(l.getPlaces() + (l.getEnAttente() > 0 ? " (+" + l.getEnAttente() + ")" : ""));
                setGraphic(boite);
            }
        });
    }

    private void chargerSeances() {
        toutes.setAll(seanceDAO.listerPlanning());
        majIndicateurs();
        majCompte();
        rafraichirPlanning();
    }

    private void appliquerFiltre() {
        appliquerFiltre(champRecherche.getTexte());
    }

    private void appliquerFiltre(String termeRecherche) {
        String recherche = termeRecherche == null ? "" : termeRecherche.trim().toLowerCase(Locale.ROOT);
        String type = filtreType.getValue();
        String statut = filtreStatut.getValue();
        boolean tousTypes = type == null || type.startsWith("Tous");
        boolean tousStatuts = statut == null || statut.startsWith("Tous");

        visibles.setPredicate(l -> {
            String texte = (l.getNom() + " " + l.getNomCoach() + " " + l.getSalle()).toLowerCase(Locale.ROOT);
            return (tousTypes || l.getType().equals(type))
                    && (tousStatuts || l.getStatut().equals(statut))
                    && (recherche.isEmpty() || texte.contains(recherche));
        });
        majCompte();
        rafraichirPlanning();
    }

    private void majCompte() {
        labelCompte.setText(visibles.size() + (visibles.size() == 1 ? " séance" : " séances"));
    }

    private void actualiserStylesVue(boolean semaine) {
        btnVueListe.getStyleClass().removeAll("btn--primaire", "btn--secondaire");
        btnVueListe.getStyleClass().add(semaine ? "btn--secondaire" : "btn--primaire");
        btnVueSemaine.getStyleClass().removeAll("btn--primaire", "btn--secondaire");
        btnVueSemaine.getStyleClass().add(semaine ? "btn--primaire" : "btn--secondaire");
    }

    private void majIndicateurs() {
        LocalDate aujourdhui = LocalDate.now();
        LocalDate lundi = aujourdhui.with(DayOfWeek.MONDAY);
        LocalDate dimanche = lundi.plusDays(6);

        long aujourdhuiNb = toutes.stream()
                .filter(l -> !l.isAnnulee() && l.getDateSeance().equals(aujourdhui)).count();
        List<LigneSeance> semaine = toutes.stream()
                .filter(l -> !l.isAnnulee() && !l.getDateSeance().isBefore(lundi) && !l.getDateSeance().isAfter(dimanche))
                .toList();
        int capacite = semaine.stream().mapToInt(LigneSeance::getCapacite).sum();
        int inscrits = semaine.stream().mapToInt(LigneSeance::getInscrits).sum();
        long completes = toutes.stream().filter(l -> l.getStatut().equals("Complète")).count();

        kpiAujourdhui.setText(String.valueOf(aujourdhuiNb));
        kpiSemaine.setText(String.valueOf(semaine.size()));
        kpiTaux.setText(capacite == 0 ? "0 %" : Math.round(100.0 * inscrits / capacite) + " %");
        kpiCompletes.setText(String.valueOf(completes));
    }

    private void afficherVue(boolean semaine) {
        tableSeances.setVisible(!semaine);
        tableSeances.setManaged(!semaine);
        planning.setVisible(semaine);
        planning.setManaged(semaine);
        barreSemaine.setVisible(semaine);
        barreSemaine.setManaged(semaine);
        rafraichirPlanning();
    }

    private void rafraichirPlanning() {
        if (planning == null) {
            return;
        }
        LocalDate dimanche = lundiAffiche.plusDays(6);
        labelSemaine.setText(lundiAffiche.format(JOUR_COURT) + " – " + dimanche.format(JOUR_LONG));
        List<LigneSeance> semaine = visibles.stream()
                .filter(l -> !l.getDateSeance().isBefore(lundiAffiche) && !l.getDateSeance().isAfter(dimanche))
                .toList();
        planning.afficher(lundiAffiche, semaine);
    }

    @FXML
    private void onSemainePrecedente(ActionEvent event) {
        lundiAffiche = lundiAffiche.minusWeeks(1);
        rafraichirPlanning();
    }

    @FXML
    private void onSemaineSuivante(ActionEvent event) {
        lundiAffiche = lundiAffiche.plusWeeks(1);
        rafraichirPlanning();
    }

    @FXML
    private void onSemaineCourante(ActionEvent event) {
        lundiAffiche = LocalDate.now().with(DayOfWeek.MONDAY);
        rafraichirPlanning();
    }

    private void ouvrirDepuisPlanning(LigneSeance l) {
        tableSeances.getSelectionModel().select(l);
        ouvrirParticipants();
    }

    private LigneSeance choisie() {
        return tableSeances.getSelectionModel().getSelectedItem();
    }

    @FXML
    private void onAjouter(ActionEvent event) {
        try {
            SeanceFormulaire.afficher(fenetre(), null, seanceDAO).ifPresent(r -> {
                String message = seanceDAO.creer(r.saisie(), r.semaines());
                if (message == null) {
                    chargerSeances();
                } else {
                    erreur(message);
                }
            });
        } catch (RuntimeException e) {
            erreur(e.getMessage() == null ? "Le formulaire de séance n'a pas pu être ouvert." : e.getMessage());
        }
    }

    @FXML
    private void onParticipants(ActionEvent event) {
        ouvrirParticipants();
    }

    private void ouvrirParticipants() {
        LigneSeance l = choisie();
        if (l == null) {
            return;
        }
        ParticipantsDialogue.afficher(fenetre(), l, seanceDAO);
        chargerSeances();
    }

    @FXML
    private void onModifier(ActionEvent event) {
        LigneSeance l = choisie();
        if (l == null) {
            return;
        }
        if (l.getStatut().equals("Terminée") || l.getStatut().equals("Annulée")) {
            info("Une séance " + l.getStatut().toLowerCase(Locale.ROOT) + " ne peut plus être modifiée.");
            return;
        }
        try {
            SeanceFormulaire.afficher(fenetre(), l, seanceDAO).ifPresent(r -> {
                String message = seanceDAO.modifier(l.getId(), r.saisie());
                if (message == null) {
                    chargerSeances();
                } else {
                    erreur(message);
                }
            });
        } catch (RuntimeException e) {
            erreur(e.getMessage() == null ? "Le formulaire de séance n'a pas pu être ouvert." : e.getMessage());
        }
    }

    @FXML
    private void onAnnuler(ActionEvent event) {
        LigneSeance l = choisie();
        if (l == null) {
            return;
        }
        if (l.getStatut().equals("Terminée") || l.getStatut().equals("Annulée")) {
            info("Cette séance est déjà " + l.getStatut().toLowerCase(Locale.ROOT) + ".");
            return;
        }
        ButtonType oui = new ButtonType("Annuler la séance", ButtonBar.ButtonData.OK_DONE);
        ButtonType non = new ButtonType("Garder", ButtonBar.ButtonData.CANCEL_CLOSE);
        String detail = l.getInscrits() > 0
                ? " Les " + l.getInscrits() + " inscriptions sont conservées dans l'historique." : "";
        Alert confirmation = new Alert(Alert.AlertType.CONFIRMATION,
                "La séance « " + l.getNom() + " » du " + l.getDateSeance().format(JOUR)
                        + " sera annulée et n'acceptera plus d'inscription." + detail, oui, non);
        confirmation.setTitle("Annuler la séance ?");
        confirmation.setHeaderText(null);
        BoutonsDialogue.thematiser(confirmation, tableSeances);

        if (confirmation.showAndWait().filter(b -> b == oui).isEmpty()) {
            return;
        }
        if (seanceDAO.annuler(l.getId())) {
            chargerSeances();
        } else {
            erreur("L'annulation a échoué. Consultez la console pour le détail.");
        }
    }

    // ------------------------------------------------------------- utilitaires

    private Window fenetre() {
        return tableSeances.getScene().getWindow();
    }

    private void info(String message) {
        preparerAlerte(new Alert(Alert.AlertType.INFORMATION, message)).showAndWait();
    }

    private void erreur(String message) {
        preparerAlerte(new Alert(Alert.AlertType.ERROR, message)).showAndWait();
    }

    private Alert preparerAlerte(Alert alerte) {
        alerte.setHeaderText(null);
        return BoutonsDialogue.thematiser(alerte, tableSeances);
    }

    @FXML
    private void onRetour(ActionEvent event) {
        if (shell != null) {
            shell.retour();
        }
    }
}
