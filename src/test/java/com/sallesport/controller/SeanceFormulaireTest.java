package com.sallesport.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class SeanceFormulaireTest {

    @Test
    void repetitionRefuseUnNombreDeSemainesAbsentOuHorsLimites() {
        assertEquals("Choisissez un nombre de semaines entre 2 et 12.",
                SeanceFormulaire.erreurRepetition(true, null));
        assertEquals("Choisissez un nombre de semaines entre 2 et 12.",
                SeanceFormulaire.erreurRepetition(true, 1));
        assertEquals("Choisissez un nombre de semaines entre 2 et 12.",
                SeanceFormulaire.erreurRepetition(true, 13));
    }

    @Test
    void repetitionAccepteLesLimitesEtIgnoreLesSemainesSiElleEstDesactivee() {
        assertNull(SeanceFormulaire.erreurRepetition(true, 2));
        assertNull(SeanceFormulaire.erreurRepetition(true, 12));
        assertNull(SeanceFormulaire.erreurRepetition(false, null));
    }
}
