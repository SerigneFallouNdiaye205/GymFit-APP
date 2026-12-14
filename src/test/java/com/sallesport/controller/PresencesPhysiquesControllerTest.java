package com.sallesport.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class PresencesPhysiquesControllerTest {

    @Test
    void afficheLesNouvellesSourcesToutEnGardantLesAnciennes() {
        assertEquals("Saisie manuelle", PresencesPhysiquesController.libelleSource("MANUEL"));
        assertEquals("Scanner QR", PresencesPhysiquesController.libelleSource("CAMERA"));
        assertEquals("QR code", PresencesPhysiquesController.libelleSource("USB"));
    }
}
