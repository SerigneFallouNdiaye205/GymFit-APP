package com.sallesport.dao;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CoachCompteServiceTest {

    @Test
    @DisplayName("L'identifiant de connexion normalise les accents et séparateurs")
    void identifiantBaseNormaliseLesNoms() {
        assertEquals("coach.eva.marie.o.neil",
                CoachCompteService.identifiantBase("Éva-Marie", "O'Neil"));
    }

    @Test
    @DisplayName("L'identifiant de connexion respecte la longueur maximale")
    void identifiantBaseRespecteLaLongueurMaximale() {
        String identifiant = CoachCompteService.identifiantBase("Prénom".repeat(12), "Nom".repeat(12));

        assertTrue(identifiant.length() <= 45);
        assertTrue(identifiant.matches("[a-z0-9.]+"));
    }
}
