package com.sallesport.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.sallesport.dao.DashboardDAO;
import com.sallesport.dao.DepotDashboard;
import com.sallesport.model.DashboardData;
import com.sallesport.ui.format.Formats;

/**
 * Tests des règles pures du tableau de bord administrateur.
 *
 * <p>Le dépôt est remplacé par un faux : aucun accès MySQL, aucun JavaFX.
 * On vérifie uniquement les calculs qui décident de ce que l'écran affiche.</p>
 */
class DashboardServiceTest {

    @Test
    void leNombreDadherentsVientDuMemeCompteurQueLaVueAdherents() {
        DepotFictif depot = new DepotFictif();
        depot.adherents = 18;

        DashboardData donnees = new DashboardService(depot).charger();

        assertEquals(18, donnees.adherents(),
                "La carte doit afficher exactement le compteur de v_adherents.");
        assertEquals(18, donnees.evolutionAdherents().get(5).adherents(),
                "Le dernier point de la courbe doit finir sur le total affiché.");
        assertTrue(DashboardDAO.REQUETE_ADHERENTS.contains("v_adherents"),
                "Le DAO doit compter la vue v_adherents, pas une liste locale.");
    }

    @Test
    void leRepliUtiliseMembresQuandLaVueNestPasDeployee() {
        assertTrue(DashboardDAO.REQUETE_ADHERENTS_REPLI.contains("FROM membres"));
    }

    @Test
    void lesRevenusDuTableauDeBordUtilisentLesPaiementsEncaisses() {
        assertTrue(DashboardDAO.REQUETE_REVENUS_PERIODE.contains("FROM paiements"));
        assertTrue(DashboardDAO.REQUETE_REVENUS_PERIODE.contains("'VALIDE', 'PAYE'"));
        assertTrue(DashboardDAO.REQUETE_REVENUS_PERIODE.contains("date_paiement"));
        assertFalse(DashboardDAO.REQUETE_REVENUS_PERIODE.contains("factures_paiement"));
    }

    @Test
    void laRepartitionParModeCompteLesMemesPaiementsEncaisses() {
        assertTrue(DashboardDAO.REQUETE_REVENUS_PAR_MODE.contains("'VALIDE', 'PAYE'"));
    }

    @Test
    void laVariationAfficheNouveauQuandLeMoisPrecedentEstAZero() {
        DashboardService.Variation variation = DashboardService.variation(12, 0);

        assertEquals("Nouveau", variation.texte());
        assertEquals("fa-arrow-up", variation.icone());
    }

    @Test
    void laVariationResteNeutreQuandLesDeuxMoisSontAZero() {
        DashboardService.Variation variation = DashboardService.variation(0, 0);

        assertEquals("Aucune évolution", variation.texte());
        assertEquals("fa-minus", variation.icone());
    }

    @Test
    void laVariationCalculeLePourcentageDansLesDeuxSens() {
        DashboardService.Variation hausse = DashboardService.variation(15, 10);
        assertEquals("+50 % vs mois dernier", hausse.texte());
        assertEquals("fa-arrow-up", hausse.icone());

        DashboardService.Variation baisse = DashboardService.variation(10, 15);
        assertEquals("-33 % vs mois dernier", baisse.texte());
        assertEquals("fa-arrow-down", baisse.icone());
    }

    @Test
    void laVariationMonetaireSuitLaMemeRegle() {
        assertEquals("Nouveau", DashboardService.variationMonetaire(15000, 0).texte());
    }

    @Test
    void lesRevenusSontFormatesAvecEspaceInsecable() {
        String attendu = "15" + Formats.ESPACE_INSECABLE
                + "000" + Formats.ESPACE_INSECABLE + "FCFA";

        assertEquals(attendu, DashboardService.formaterRevenus(15000));
        assertEquals(attendu, Formats.montant(15000));
    }

    @Test
    void leRevenuNetSoustraitLesAvoirsDesFacturesPayees() {
        assertEquals(12500d, DashboardService.revenuNet(15000, 2500), 0.001);
        assertEquals(0d, DashboardService.revenuNet(15000, 15000), 0.001);
    }

    @Test
    void laBorneDesOrdonneesEstToujoursUnMultipleDeCinq() {
        assertEquals(5, DashboardService.borneMaxAxeY(0));
        assertEquals(5, DashboardService.borneMaxAxeY(1));
        assertEquals(20, DashboardService.borneMaxAxeY(18));
        assertEquals(20, DashboardService.borneMaxAxeY(20));
        assertEquals(25, DashboardService.borneMaxAxeY(21));
        assertEquals(55, DashboardService.borneMaxAxeY(52));

        for (int maximum : new int[] {1, 4, 6, 17, 18, 23, 47, 98}) {
            int borne = DashboardService.borneMaxAxeY(maximum);
            assertEquals(0, borne % 5, "La borne doit être un multiple de 5.");
            assertTrue(borne >= maximum, "La borne doit couvrir le maximum.");
        }
    }

    /** Dépôt en mémoire : agrégats fixes, aucune connexion SQL. */
    private static final class DepotFictif implements DepotDashboard {

        private int adherents = 18;

        @Override
        public int compterAdherents() {
            return adherents;
        }

        @Override
        public int compterInscriptions(LocalDate debut, LocalDate finExclue) {
            return 1;
        }

        @Override
        public int compterSeances(LocalDate jour) {
            return 3;
        }

        @Override
        public List<DashboardData.SeanceJour> listerSeances(LocalDate jour) {
            List<DashboardData.SeanceJour> seances = new ArrayList<>();
            seances.add(new DashboardData.SeanceJour(
                    1, LocalTime.of(9, 0), "Cardio", "Awa Diallo", "Salle 1", 8, 12));
            return seances;
        }

        @Override
        public DashboardData.ProchaineSeance prochaineSeance(LocalDateTime maintenant) {
            return new DashboardData.ProchaineSeance(
                    maintenant.toLocalDate().plusDays(1), LocalTime.of(9, 0), "Cardio");
        }

        @Override
        public int compterCoachs() {
            return 5;
        }

        @Override
        public int compterCoachsDisponibles() {
            return 3;
        }

        @Override
        public double revenusPeriode(LocalDate debut, LocalDate finExclue) {
            return 15000;
        }
    }
}
