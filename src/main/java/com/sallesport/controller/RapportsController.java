package com.sallesport.controller;

import java.net.URL;
import java.util.ResourceBundle;

import com.sallesport.dao.RapportDAO;
import com.sallesport.model.AbonnementExpirant;
import com.sallesport.model.RevenuParModePaiement;
import com.sallesport.shell.ShellController;
import com.sallesport.shell.VueGymFit;
import com.sallesport.ui.data.BoutonRetour;

import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;

public class RapportsController implements Initializable, VueGymFit {

    @FXML private TableView<AbonnementExpirant> tableAbonnementsExpirants;
    @FXML private TableColumn<AbonnementExpirant, String> colonneNumeroMembre;
    @FXML private TableColumn<AbonnementExpirant, String> colonneNomMembre;
    @FXML private TableColumn<AbonnementExpirant, String> colonnePrenomMembre;
    @FXML private TableColumn<AbonnementExpirant, String> colonneTypeAbonnement;
    @FXML private TableColumn<AbonnementExpirant, String> colonneDateFin;
    @FXML private TableColumn<AbonnementExpirant, String> colonneJoursRestants;

    @FXML private TableView<RevenuParModePaiement> tableRevenusParMode;
    @FXML private TableColumn<RevenuParModePaiement, String> colonneModePaiement;
    @FXML private TableColumn<RevenuParModePaiement, String> colonneNombrePaiements;
    @FXML private TableColumn<RevenuParModePaiement, String> colonneTotalMontant;

    private final RapportDAO rapportDAO = new RapportDAO();

    @FXML
    private BoutonRetour boutonRetour;

    @Override
    public void setShell(ShellController shell) {
        if (boutonRetour != null) {
            boutonRetour.setShell(shell);
        }
    }

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        tableAbonnementsExpirants.setFixedCellSize(56);
        tableRevenusParMode.setFixedCellSize(56);

        colonneNumeroMembre.setCellValueFactory(d ->
                new SimpleStringProperty(d.getValue().getNumeroMembre()));
        colonneNomMembre.setCellValueFactory(d ->
                new SimpleStringProperty(d.getValue().getNom()));
        colonnePrenomMembre.setCellValueFactory(d ->
                new SimpleStringProperty(d.getValue().getPrenom()));
        colonneTypeAbonnement.setCellValueFactory(d ->
                new SimpleStringProperty(d.getValue().getType()));
        colonneDateFin.setCellValueFactory(d ->
                new SimpleStringProperty(d.getValue().getDateFin()
                        .format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"))));
        colonneJoursRestants.setCellValueFactory(d ->
                new SimpleStringProperty(d.getValue().getJoursRestants() + " j."));

        tableAbonnementsExpirants.setPlaceholder(
                new Label("Aucun abonnement n'expire dans les 7 prochains jours"));

        colonneModePaiement.setCellValueFactory(d ->
                new SimpleStringProperty(joliModePaiement(d.getValue().getModePaiement())));
        colonneNombrePaiements.setCellValueFactory(d ->
                new SimpleStringProperty(String.valueOf(d.getValue().getNombrePaiements())));
        colonneTotalMontant.setCellValueFactory(d ->
                new SimpleStringProperty(String.format("%,.0f", d.getValue().getTotalMontant())
                        .replace(',', ' ')));

        tableRevenusParMode.setPlaceholder(
                new Label("Aucun paiement validé pour le moment"));

        chargerRapports();
    }

    private static String joliModePaiement(String mode) {
        if (mode == null || mode.isBlank()) {
            return "—";
        }
        String[] mots = mode.toLowerCase(java.util.Locale.ROOT).split("_");
        StringBuilder joli = new StringBuilder();
        for (String mot : mots) {
            if (mot.isEmpty()) {
                continue;
            }
            if (joli.length() > 0) {
                joli.append(' ');
            }
            joli.append(Character.toUpperCase(mot.charAt(0))).append(mot.substring(1));
        }
        return joli.toString();
    }

    private void chargerRapports() {
        tableAbonnementsExpirants.setItems(
                FXCollections.observableArrayList(rapportDAO.listerAbonnementsExpirantBientot()));

        tableRevenusParMode.setItems(
                FXCollections.observableArrayList(rapportDAO.listerRevenusParModePaiement()));
    }
}
