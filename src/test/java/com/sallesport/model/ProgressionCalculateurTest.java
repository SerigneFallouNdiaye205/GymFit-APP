package com.sallesport.model;

import com.sallesport.shared.enums.DirectionObjectif;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProgressionCalculateurTest {

    @Test
    void utiliseLaDernierePerformanceEtCompareSansArrondi() {
        ProgressionCalculateur.Resultat resultat = ProgressionCalculateur.evaluer(
                true, DirectionObjectif.INCREASE, new BigDecimal("100"), null,
                List.of(new BigDecimal("75"), new BigDecimal("100.00")), List.of());

        assertEquals(new BigDecimal("100.00"), resultat.valeurActuelle());
        assertTrue(resultat.atteint());
    }

    @Test
    void respecteLesDirectionsEtNeFabriquePasDePourcentage() {
        assertTrue(evaluer(DirectionObjectif.DECREASE, "9", "10").atteint());
        assertTrue(evaluer(DirectionObjectif.MAINTAIN, "10.0", "10").atteint());
        assertFalse(evaluer(DirectionObjectif.MAINTAIN, "10.01", "10").atteint());
        assertNull(ProgressionCalculateur.evaluer(false, DirectionObjectif.INCREASE,
                BigDecimal.TEN, null, List.of(BigDecimal.ONE), List.of()).valeurActuelle());
    }

    @Test
    void objectifBinaireCompareLaValeurBooleenne() {
        var resultat = ProgressionCalculateur.evaluer(true, DirectionObjectif.BINARY,
                null, Boolean.TRUE, List.of(), List.of(Boolean.TRUE));

        assertTrue(resultat.atteint());
        assertNull(resultat.valeurActuelle());
    }

    @Test
    void sansPerformanceUnObjectifMesurableNEstPasAtteint() {
        assertFalse(ProgressionCalculateur.evaluer(true, DirectionObjectif.INCREASE,
                BigDecimal.TEN, null, List.of(), List.of()).atteint());
    }

    @Test
    void pourcentageNeFabriqueRienSansMesureDeDepartOuSansCible() {
        assertNull(ProgressionCalculateur.pourcentage(
                DirectionObjectif.INCREASE, null, new BigDecimal("75"), new BigDecimal("80")));
        assertNull(ProgressionCalculateur.pourcentage(
                DirectionObjectif.INCREASE, new BigDecimal("60"), null, new BigDecimal("80")));
        assertNull(ProgressionCalculateur.pourcentage(
                DirectionObjectif.INCREASE, new BigDecimal("60"), new BigDecimal("75"), null));
        assertNull(ProgressionCalculateur.pourcentage(
                DirectionObjectif.BINARY, new BigDecimal("1"), new BigDecimal("1"), BigDecimal.ONE));
        assertNull(ProgressionCalculateur.pourcentage(
                        DirectionObjectif.INCREASE, new BigDecimal("80"), new BigDecimal("80"),
                        new BigDecimal("80")),
                "départ = cible : aucun pourcentage honnête");
    }

    @Test
    void pourcentageSuitLaDirectionEtConserveLesDepassements() {
        assertEquals(0, new BigDecimal("75.0").compareTo(ProgressionCalculateur.pourcentage(
                DirectionObjectif.INCREASE, new BigDecimal("60"), new BigDecimal("75"),
                new BigDecimal("80"))));
        assertEquals(0, new BigDecimal("50.0").compareTo(ProgressionCalculateur.pourcentage(
                DirectionObjectif.DECREASE, new BigDecimal("90"), new BigDecimal("80"),
                new BigDecimal("70"))));
        assertEquals(0, new BigDecimal("80.0").compareTo(ProgressionCalculateur.pourcentage(
                DirectionObjectif.MAINTAIN, new BigDecimal("80"), new BigDecimal("76"),
                new BigDecimal("75"))));
        assertEquals(0, new BigDecimal("200.0").compareTo(ProgressionCalculateur.pourcentage(
                DirectionObjectif.INCREASE, new BigDecimal("60"), new BigDecimal("100"),
                new BigDecimal("80"))), "un dépassement reste visible, la jauge le borne");
    }

    @Test
    void assiduiteEstProrateeParSemaineEtBorneAcentPourcent() {
        LocalDate debut = LocalDate.of(2026, 1, 1);
        assertEquals(4, ProgressionCalculateur.ciblePresences(debut, debut.plusDays(6)));
        assertEquals(8, ProgressionCalculateur.ciblePresences(debut, debut.plusDays(7)));
        assertEquals(0, ProgressionCalculateur.ciblePresences(debut, debut.minusDays(1)));
        assertEquals(0, new BigDecimal("50.0").compareTo(
                ProgressionCalculateur.pourcentagePresences(2, 4)));
        assertEquals(0, new BigDecimal("100.0").compareTo(
                ProgressionCalculateur.pourcentagePresences(6, 4)));
    }

    @Test
    void scoreGlobalPondereLaMesureEtLassiduiteEtTraiteUneMesureAbsenteCommeZero() {
        assertEquals(0, new BigDecimal("70.0").compareTo(
                ProgressionCalculateur.scoreCombine(
                        new BigDecimal("100"), BigDecimal.ZERO)));
        assertEquals(0, new BigDecimal("50.0").compareTo(
                ProgressionCalculateur.scoreCombine(
                        new BigDecimal("50"), new BigDecimal("50"))));
        assertEquals(0, new BigDecimal("30.0").compareTo(
                ProgressionCalculateur.scoreCombine(null, new BigDecimal("100"))));
    }

    private ProgressionCalculateur.Resultat evaluer(DirectionObjectif direction, String valeur, String cible) {
        return ProgressionCalculateur.evaluer(true, direction, new BigDecimal(cible), null,
                List.of(new BigDecimal(valeur)), List.of());
    }
}
