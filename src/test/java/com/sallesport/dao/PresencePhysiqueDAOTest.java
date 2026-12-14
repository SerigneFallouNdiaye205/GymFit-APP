package com.sallesport.dao;

import com.sallesport.dao.PresencePhysiqueDAO.PointageJour;
import com.sallesport.dao.PresencePhysiqueDAO.ResumeJour;
import com.sallesport.service.DepotPresence.CompteursPresence;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Vérifie que les trois compteurs et la liste « derniers pointages » sont
 * calculés à partir du même jeu de lignes du jour.
 */
class PresencePhysiqueDAOTest {

    private static final LocalDate AUJOURDHUI = LocalDate.of(2026, 12, 5);
    private static final LocalDate HIER = AUJOURDHUI.minusDays(1);
    private static final LocalDate DEMAIN = AUJOURDHUI.plusDays(1);

    @Test
    void lesCompteursEtLaListeRestentCoherentsPourLaJournee() {
        List<PointageJour> pointages = List.of(
                pointage(1, 1, AUJOURDHUI, "08:00", "ACCEPTE"),
                pointage(2, 2, AUJOURDHUI, "09:00", "ACCEPTE"),
                pointage(3, 1, AUJOURDHUI, "09:30", "DOUBLON"),
                pointage(4, 3, AUJOURDHUI, "10:00", "REFUSE"),
                pointage(5, 2, AUJOURDHUI, "10:30", "REFUSE"),
                // Jours voisins : ils ne doivent jamais entrer dans le résumé.
                pointage(6, 4, HIER, "08:00", "ACCEPTE"),
                pointage(7, 5, HIER, "09:00", "REFUSE"),
                pointage(8, 1, DEMAIN, "08:00", "ACCEPTE"));

        ResumeJour resume = PresencePhysiqueDAO.resumer(
                pointages, AUJOURDHUI, 7, 10);

        CompteursPresence compteurs = resume.compteurs();
        // Adhérents 1 et 2 : un seul ACCEPTE chacun malgré le DOUBLON.
        assertEquals(2, compteurs.presents());
        // Deux lignes REFUSE aujourd'hui.
        assertEquals(2, compteurs.refuses());
        // ACCEPTE + REFUSE + DOUBLON = 5 lignes du jour.
        assertEquals(5, compteurs.passages());
        assertEquals(7, compteurs.abonnementsActifs());

        assertEquals(5, resume.derniers().size());
        assertTrue(resume.derniers().stream()
                        .allMatch(p -> p.presentLe().toLocalDate().equals(AUJOURDHUI)),
                "La liste ne doit contenir que les pointages du jour");
        // Le plus récent d'abord, et pas de ligne de la veille ni du lendemain.
        assertEquals(LocalTime.of(10, 30), resume.derniers().get(0).presentLe().toLocalTime());
        assertEquals(LocalTime.of(8, 0),
                resume.derniers().get(resume.derniers().size() - 1).presentLe().toLocalTime());
        assertFalse(resume.derniers().stream()
                .anyMatch(p -> p.presentLe().toLocalDate().equals(HIER)
                        || p.presentLe().toLocalDate().equals(DEMAIN)));
    }

    @Test
    void unDoublonNeCompteNiDansLesPresentsNiDansLesRefuses() {
        List<PointageJour> pointages = List.of(
                pointage(1, 1, AUJOURDHUI, "08:00", "ACCEPTE"),
                pointage(2, 1, AUJOURDHUI, "08:05", "DOUBLON"),
                pointage(3, 1, AUJOURDHUI, "08:10", "DOUBLON"));

        ResumeJour resume = PresencePhysiqueDAO.resumer(
                pointages, AUJOURDHUI, 0, 10);

        assertEquals(1, resume.compteurs().presents());
        assertEquals(0, resume.compteurs().refuses());
        assertEquals(3, resume.compteurs().passages());
        assertEquals(3, resume.derniers().size());
    }

    @Test
    void laLimiteNeChangePasLesCompteursDeLaJournee() {
        List<PointageJour> pointages = List.of(
                pointage(1, 1, AUJOURDHUI, "08:00", "ACCEPTE"),
                pointage(2, 2, AUJOURDHUI, "09:00", "ACCEPTE"),
                pointage(3, 3, AUJOURDHUI, "10:00", "REFUSE"),
                pointage(4, 1, AUJOURDHUI, "10:05", "DOUBLON"));

        ResumeJour resume = PresencePhysiqueDAO.resumer(
                pointages, AUJOURDHUI, 0, 2);

        assertEquals(2, resume.compteurs().presents());
        assertEquals(1, resume.compteurs().refuses());
        assertEquals(4, resume.compteurs().passages());
        assertEquals(2, resume.derniers().size());
        assertEquals(LocalTime.of(10, 5), resume.derniers().get(0).presentLe().toLocalTime());
    }

    private static PointageJour pointage(int presenceId, int membreId,
                                         LocalDate jour, String heure, String resultat) {
        return new PointageJour(
                presenceId,
                membreId,
                "Adhérent " + membreId,
                "MB%04d".formatted(membreId),
                LocalDateTime.of(jour, LocalTime.parse(heure)),
                "USB",
                resultat,
                null);
    }
}
