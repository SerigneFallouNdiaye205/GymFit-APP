package com.sallesport.controller;

import java.time.LocalDate;
import java.util.List;

import com.sallesport.dao.CoachDAO;
import com.sallesport.dao.SeanceDAO;
import com.sallesport.model.Coach;
import com.sallesport.model.LigneSeance;
import com.sallesport.shell.ShellController;
import com.sallesport.shell.VueGymFit;
import com.sallesport.ui.format.Formats;

import javafx.fxml.FXML;
import javafx.scene.control.Label;

public class HonorairesCoachController implements VueGymFit {

    @FXML private Label messageCompte;
    @FXML private Label resumeCoach;
    @FXML private Label kpiMensuel;
    @FXML private Label kpiSeancesMois;
    @FXML private Label kpiAdherents;
    @FXML private Label kpiDisponibilite;
    @FXML private Label listeSeancesMois;

    private final SeanceDAO seanceDAO = new SeanceDAO();
    private final CoachDAO coachDAO = new CoachDAO();

    private ShellController shell;

    @Override
    public void setShell(ShellController shell) {
        this.shell = shell;
        charger();
    }

    private void charger() {
        if (shell == null) {
            return;
        }
        Integer coachId = seanceDAO.trouverCoachId(shell.getIdentifiant());
        if (coachId == null) {
            resumeCoach.setText("");
            kpiMensuel.setText("–");
            kpiSeancesMois.setText("0");
            kpiAdherents.setText("0");
            kpiDisponibilite.setText("–");
            listeSeancesMois.setText("");
            messageCompte.setText("Votre compte n'est pas relié à une fiche coach. "
                    + "Demandez à l'administrateur de faire le lien.");
            messageCompte.setVisible(true);
            messageCompte.setManaged(true);
            return;
        }
        messageCompte.setVisible(false);
        messageCompte.setManaged(false);

        Coach coach = coachDAO.trouverParId(coachId);
        if (coach == null) {
            resumeCoach.setText("Fiche coach introuvable.");
            return;
        }

        resumeCoach.setText(Formats.nomComplet(coach.getPrenom(), coach.getNom())
                + " · " + (coach.getSpecialite() == null ? "Sans spécialité" : coach.getSpecialite()));

        // Honoraires : montant inscrit sur la fiche coach, jamais recalculé.
        kpiMensuel.setText(Formats.montant(coach.getSalaire()));
        kpiDisponibilite.setText(coach.getDisponibilite() == null
                ? Formats.VIDE : Formats.capitaliser(coach.getDisponibilite()));

        kpiAdherents.setText(String.valueOf(seanceDAO.compterAdherentsSuivis(coachId)));

        afficherSeancesDuMois(coachId);
    }

    private void afficherSeancesDuMois(int coachId) {
        LocalDate debut = LocalDate.now().withDayOfMonth(1);
        LocalDate fin = debut.plusMonths(1);

        List<LigneSeance> duMois = seanceDAO.listerPlanningCoach(coachId).stream()
                .filter(l -> !l.isAnnulee())
                .filter(l -> !l.getDateSeance().isBefore(debut) && l.getDateSeance().isBefore(fin))
                .toList();

        kpiSeancesMois.setText(String.valueOf(duMois.size()));

        if (duMois.isEmpty()) {
            listeSeancesMois.setText("Aucune séance programmée ce mois-ci.");
            return;
        }
        int inscrits = duMois.stream().mapToInt(LigneSeance::getInscrits).sum();
        StringBuilder detail = new StringBuilder();
        for (LigneSeance l : duMois) {
            if (detail.length() > 0) {
                detail.append('\n');
            }
            detail.append("· ").append(l.getDateSeance().format(Formats.DATE_COURTE))
                    .append(' ').append(l.getHoraire())
                    .append(" — ").append(l.getNom())
                    .append(" (").append(l.getPlaces()).append(')');
        }
        detail.append("\nTotal : ").append(duMois.size())
                .append(" séance(s), ").append(inscrits).append(" inscription(s).");
        listeSeancesMois.setText(detail.toString());
    }
}
