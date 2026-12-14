package com.sallesport.controller;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

import com.sallesport.dao.SeanceDAO;
import com.sallesport.model.LigneSeance;
import com.sallesport.shell.ShellController;
import com.sallesport.shell.VueGymFit;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.stage.Window;

public class CoachSeancesController implements VueGymFit {

    private static final DateTimeFormatter JOUR = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    @FXML
    private TableView<LigneSeance> tableSeances;
    @FXML
    private TableColumn<LigneSeance, String> colNom;
    @FXML
    private TableColumn<LigneSeance, String> colType;
    @FXML
    private TableColumn<LigneSeance, LocalDate> colDate;
    @FXML
    private TableColumn<LigneSeance, String> colHoraire;
    @FXML
    private TableColumn<LigneSeance, String> colSalle;
    @FXML
    private TableColumn<LigneSeance, String> colPlaces;
    @FXML
    private TableColumn<LigneSeance, String> colStatut;
    @FXML
    private Label kpiAujourdhui;
    @FXML
    private Label kpiAVenir;
    @FXML
    private Label kpiInscrits;
    @FXML
    private Label kpiAdherents;
    @FXML
    private Label messageCompte;
    @FXML
    private ComboBox<String> filtre;
    @FXML
    private Button btnAppel;

    private final SeanceDAO dao = new SeanceDAO();
    private final ObservableList<LigneSeance> toutes = FXCollections.observableArrayList();
    private final FilteredList<LigneSeance> visibles = new FilteredList<>(toutes, l -> true);

    private ShellController shell;

    @Override
    public void setShell(ShellController shell) {
        this.shell = shell;
        charger();
    }

    @FXML
    public void initialize() {
        colNom.setCellValueFactory(new PropertyValueFactory<>("nom"));
        colType.setCellValueFactory(new PropertyValueFactory<>("type"));
        colDate.setCellValueFactory(new PropertyValueFactory<>("dateSeance"));
        colHoraire.setCellValueFactory(new PropertyValueFactory<>("horaire"));
        colSalle.setCellValueFactory(new PropertyValueFactory<>("salle"));
        colPlaces.setCellValueFactory(new PropertyValueFactory<>("places"));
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

        filtre.setItems(FXCollections.observableArrayList("À venir", "Aujourd'hui", "Terminées", "Annulées", "Toutes"));
        filtre.setValue("À venir");
        filtre.valueProperty().addListener((obs, ancien, nouveau) -> appliquerFiltre());
        appliquerFiltre();

        tableSeances.setItems(visibles);
        tableSeances.setPlaceholder(new Label("Aucune séance pour ce filtre."));
        tableSeances.setRowFactory(tv -> {
            TableRow<LigneSeance> ligne = new TableRow<>();
            ligne.setOnMouseClicked(e -> {
                if (e.getClickCount() == 2 && !ligne.isEmpty()) {
                    ouvrirAppel();
                }
            });
            return ligne;
        });
        btnAppel.disableProperty().bind(tableSeances.getSelectionModel().selectedItemProperty().isNull());

        messageCompte.setVisible(false);
        messageCompte.setManaged(false);
    }

    private void charger() {
        if (shell == null) {
            return;
        }
        Integer coachId = dao.trouverCoachId(shell.getIdentifiant());
        if (coachId == null) {
            toutes.clear();
            messageCompte.setText("Votre compte n'est pas relié à une fiche coach. "
                    + "Demandez à l'administrateur de faire le lien.");
            messageCompte.setVisible(true);
            messageCompte.setManaged(true);
            majIndicateurs(-1);
            return;
        }
        messageCompte.setVisible(false);
        messageCompte.setManaged(false);
        toutes.setAll(dao.listerPlanningCoach(coachId));
        majIndicateurs(coachId);
    }

    private static boolean estAVenir(LigneSeance l) {
        String statut = l.getStatut();
        return statut.equals("À venir") || statut.equals("Complète") || statut.equals("En cours");
    }

    private void majIndicateurs(int coachId) {
        LocalDate aujourdhui = LocalDate.now();
        long duJour = toutes.stream()
                .filter(l -> !l.isAnnulee() && l.getDateSeance().equals(aujourdhui)).count();
        List<LigneSeance> aVenir = toutes.stream().filter(CoachSeancesController::estAVenir).toList();
        int inscrits = aVenir.stream().mapToInt(LigneSeance::getInscrits).sum();
        int suivis = coachId < 0 ? -1 : dao.compterAdherentsSuivis(coachId);

        kpiAujourdhui.setText(String.valueOf(duJour));
        kpiAVenir.setText(String.valueOf(aVenir.size()));
        kpiInscrits.setText(String.valueOf(inscrits));
        kpiAdherents.setText(suivis < 0 ? "–" : String.valueOf(suivis));
    }

    private void appliquerFiltre() {
        String choix = filtre.getValue() == null ? "" : filtre.getValue();
        visibles.setPredicate(l -> switch (choix) {
            case "Aujourd'hui" -> !l.isAnnulee() && l.getDateSeance().equals(LocalDate.now());
            case "Terminées" -> l.getStatut().equals("Terminée");
            case "Annulées" -> l.isAnnulee();
            case "Toutes" -> true;
            default -> estAVenir(l);
        });
    }

    @FXML
    private void onFaireAppel(ActionEvent event) {
        ouvrirAppel();
    }

    private void ouvrirAppel() {
        LigneSeance l = tableSeances.getSelectionModel().getSelectedItem();
        if (l == null) {
            return;
        }
        Window fenetre = tableSeances.getScene().getWindow();
        ParticipantsDialogue.afficherAppel(fenetre, l, dao);
        charger();
    }
}
