package com.sallesport.model;

import com.sallesport.exception.ValidationException;
import com.sallesport.shared.enums.SourcePerformance;
import com.sallesport.shared.enums.StatutValidationPerformance;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Règles pures de l'auto-saisie et de la valeur probante d'une mesure.
 *
 * <p>Ces tests ne touchent ni à la base ni à JavaFX : ils verrouillent les
 * invariants qui empêchent une mesure déclarée par le membre de compter avant
 * la décision du coach.</p>
 */
class AutoSaisiePerformanceTest {

    private static final LocalDateTime MAINTENANT =
            LocalDateTime.of(2026, 11, 19, 10, 0);

    @Test
    @DisplayName("Une mesure numérique positive et datée dans le passée est valide")
    void mesureNumeriqueValide() {
        ParcoursMembre.AutoSaisiePerformance.verifier(12, "charge",
                new BigDecimal("12.5"), null, "kg",
                LocalDateTime.of(2026, 11, 18, 18, 30), MAINTENANT);
    }

    @Test
    @DisplayName("Une mesure est normalisée avant stockage")
    void mesureNormalisee() {
        ParcoursMembre.AutoSaisiePerformance mesure =
                new ParcoursMembre.AutoSaisiePerformance(12, " charge ",
                        new BigDecimal("12.5"), null, " kg ",
                        LocalDateTime.of(2026, 11, 18, 18, 30).withNano(123_000_000));

        assertEquals("CHARGE", mesure.codeMetrique());
        assertEquals("kg", mesure.unite());
        assertEquals(0, mesure.mesureLe().getNano());
    }

    @Test
    @DisplayName("Une mesure ne peut pas être datée dans le futur")
    void mesureFutureRefusee() {
        assertThrows(ValidationException.class, () ->
                ParcoursMembre.AutoSaisiePerformance.verifier(12, "charge",
                        BigDecimal.ONE, null, "kg",
                        MAINTENANT.plusMinutes(1), MAINTENANT));
    }

    @Test
    @DisplayName("Une seule valeur, numérique ou binaire, est acceptée")
    void valeurUniqueObligatoire() {
        assertThrows(ValidationException.class, () ->
                ParcoursMembre.AutoSaisiePerformance.verifier(12, "charge",
                        null, null, "kg", MAINTENANT.minusDays(1), MAINTENANT));
        assertThrows(ValidationException.class, () ->
                ParcoursMembre.AutoSaisiePerformance.verifier(12, "repetitions",
                        BigDecimal.ONE, true, "répétitions",
                        MAINTENANT.minusDays(1), MAINTENANT));
    }

    @Test
    @DisplayName("Une mesure négative ou sans exercice est refusée")
    void mesureNegativeOuSansExerciceRefusee() {
        assertThrows(ValidationException.class, () ->
                ParcoursMembre.AutoSaisiePerformance.verifier(12, "charge",
                        BigDecimal.ONE.negate(), null, "kg",
                        MAINTENANT.minusDays(1), MAINTENANT));
        assertThrows(ValidationException.class, () ->
                ParcoursMembre.AutoSaisiePerformance.verifier(0, "charge",
                        BigDecimal.ONE, null, "kg",
                        MAINTENANT.minusDays(1), MAINTENANT));
        assertThrows(ValidationException.class, () ->
                ParcoursMembre.AutoSaisiePerformance.verifier(12, " ",
                        BigDecimal.ONE, null, "kg",
                        MAINTENANT.minusDays(1), MAINTENANT));
        assertThrows(ValidationException.class, () ->
                ParcoursMembre.AutoSaisiePerformance.verifier(12, "charge",
                        BigDecimal.ONE, null, "kg", null, MAINTENANT));
    }

    @Test
    @DisplayName("Seules les mesures validées sont officielles")
    void seulesLesMesuresValideesSontOfficielles() {
        assertTrue(StatutValidationPerformance.VALIDE.estOfficielle());
        assertFalse(StatutValidationPerformance.EN_ATTENTE.estOfficielle());
        assertFalse(StatutValidationPerformance.REFUSEE.estOfficielle());

        ParcoursMembre.Performance historique = new ParcoursMembre.Performance(
                1, "Développé couché", "CHARGE", new BigDecimal("60"),
                null, "kg", MAINTENANT, "Awa Fall");
        assertEquals(SourcePerformance.COACH, historique.source());
        assertTrue(historique.estOfficielle());
    }
}
