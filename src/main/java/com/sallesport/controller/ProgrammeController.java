package com.sallesport.controller;

import java.net.URL;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.ResourceBundle;
import java.util.Set;
import java.util.stream.Collectors;

import com.sallesport.dao.InscriptionSeanceDAO;
import com.sallesport.dao.SeanceDAO;
import com.sallesport.model.InscriptionSeance;
import com.sallesport.model.Seance;
import com.sallesport.security.SessionManager;
import com.sallesport.shell.ShellController;
import com.sallesport.shell.VueGymFit;
import com.sallesport.shared.enums.Role;
import com.sallesport.ui.form.Selects;
import com.sallesport.ui.format.Formats;

import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;

public class ProgrammeController implements Initializable, VueGymFit {

    @FXML private DatePicker filtreDate;
    @FXML private ComboBox<String> filtreCoach;
    @FXML private Label labelCompte;

    @FXML private TableView<Seance> tableProgramme;
    @FXML private TableColumn<Seance, String> colonneDate;
    @FXML private TableColumn<Seance, String> colonneHeureDebut;
    @FXML private TableColumn<Seance, String> colonneHeureFin;
    @FXML private TableColumn<Seance, String> colonneNomSeance;
    @FXML private TableColumn<Seance, String> colonneCoach;
    @FXML private TableColumn<Seance, String> colonneSalle;
    @FXML private TableColumn<Seance, String> colonneCapacite;
    @FXML private TableColumn<Seance, String> colonneInscrits;

    private final SeanceDAO seanceDAO = new SeanceDAO();
    private final InscriptionSeanceDAO inscriptionSeanceDAO = new InscriptionSeanceDAO();

    private final ObservableList<Seance> toutesLesSeances = FXCollections.observableArrayList();
    private final ObservableList<Seance> seancesAffichees = FXCollections.observableArrayList();

    private ShellController shell;
    private boolean coachConnecte;
    private Integer coachId;

    @FXML
    private com.sallesport.ui.data.BoutonRetour boutonRetour;

    @Override
    public void setShell(ShellController shell) {
        this.shell = shell;
        if (boutonRetour != null) {
            boutonRetour.setShell(shell);
        }
    }

    private Map<Integer, Long> inscritsParSeance = new HashMap<>();

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        coachConnecte = SessionManager.estConnecte() && SessionManager.getRole() == Role.COACH;
        if (coachConnecte) {
            coachId = seanceDAO.trouverCoachId(SessionManager.getUtilisateur().username());
            filtreCoach.setVisible(false);
            filtreCoach.setManaged(false);
        }

        Selects.configurer(filtreDate);
        Selects.configurer(filtreCoach, java.util.function.Function.identity());

        colonneDate.setCellValueFactory(d ->
                new SimpleStringProperty(Formats.DATE_COURTE.format(d.getValue().getDateSeance())));

        colonneHeureDebut.setCellValueFactory(d ->
                new SimpleStringProperty(d.getValue().getHeureDebut().toString().substring(0, 5)));

        colonneHeureFin.setCellValueFactory(d ->
                new SimpleStringProperty(d.getValue().getHeureFin().toString().substring(0, 5)));

        colonneNomSeance.setCellValueFactory(d ->
                new SimpleStringProperty(d.getValue().getNom()));

        colonneCoach.setCellValueFactory(d ->
                new SimpleStringProperty(d.getValue().getPrenomCoach() + " " + d.getValue().getNomCoach()));

        colonneSalle.setCellValueFactory(d ->
                new SimpleStringProperty(d.getValue().getSalle()));

        colonneCapacite.setCellValueFactory(d ->
                new SimpleStringProperty(String.valueOf(d.getValue().getCapacite())));

        colonneInscrits.setCellValueFactory(d -> {
            long nb = inscritsParSeance.getOrDefault(d.getValue().getId(), 0L);
            return new SimpleStringProperty(String.valueOf(nb));
        });

        tableProgramme.setItems(seancesAffichees);
        tableProgramme.setFixedCellSize(56);
        tableProgramme.setPlaceholder(new Label("Aucune séance sur cette période"));

        chargerSeances();

        filtreDate.valueProperty().addListener((obs, ancien, nouveau) -> appliquerFiltres());
        filtreCoach.valueProperty().addListener((obs, ancien, nouveau) -> appliquerFiltres());
    }

    private void chargerSeances() {
        if (coachConnecte && coachId == null) {
            toutesLesSeances.clear();
            inscritsParSeance.clear();
            tableProgramme.setPlaceholder(new Label(
                    "Votre compte n'est pas relié à une fiche coach. Contactez l'administrateur."));
            appliquerFiltres();
            return;
        }

        toutesLesSeances.setAll(coachConnecte
                ? seanceDAO.listerPourCoach(coachId)
                : seanceDAO.listerTout());

        inscritsParSeance = new HashMap<>();
        Set<Integer> idsSeancesVisibles = toutesLesSeances.stream()
                .map(Seance::getId)
                .collect(Collectors.toSet());
        for (InscriptionSeance inscription : inscriptionSeanceDAO.listerTout()) {
            if (idsSeancesVisibles.contains(inscription.getSeanceId())
                    && "CONFIRMEE".equals(inscription.getStatut())) {
                inscritsParSeance.merge(inscription.getSeanceId(), 1L, Long::sum);
            }
        }

        if (!coachConnecte) {
            Set<String> nomsCoachs = new LinkedHashSet<>();
            for (Seance s : toutesLesSeances) {
                nomsCoachs.add(s.getPrenomCoach() + " " + s.getNomCoach());
            }
            var choixCoachs = FXCollections.observableArrayList(nomsCoachs);
            choixCoachs.add(0, "Tous les coachs");
            filtreCoach.setItems(choixCoachs);
            filtreCoach.setValue("Tous les coachs");
        }

        appliquerFiltres();
    }

    private void appliquerFiltres() {
        LocalDate date = filtreDate.getValue();
        String coach = filtreCoach.getValue();

        seancesAffichees.clear();

        for (Seance s : toutesLesSeances) {
            boolean correspondDate = (date == null) || s.getDateSeance().isEqual(date);
            boolean correspondCoach = (coach == null || coach.isBlank() || "Tous les coachs".equals(coach))
                    || (s.getPrenomCoach() + " " + s.getNomCoach()).equals(coach);

            if (correspondDate && correspondCoach) {
                seancesAffichees.add(s);
            }
        }

        labelCompte.setText(seancesAffichees.size()
                + (seancesAffichees.size() == 1 ? " séance" : " séances"));
        tableProgramme.refresh();
    }

    @FXML
    private void onGererSeances(ActionEvent event) {
        if (shell != null) {
            shell.ouvrir("seances");
        }
    }

}
