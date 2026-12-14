package com.sallesport.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Le matricule affiche change, le matricule technique reste intact. */
class MatriculeAffichageTest {

    @Test
    void formatTechniqueDevientFormatMarque() {
        assertEquals("GYM-000001", MatriculeAffichage.deNumero("MB0001"));
        assertEquals("GYM-000012", MatriculeAffichage.deNumero("MB12"));
    }

    @Test
    void formatMarqueRedonneLeFormatTechnique() {
        assertEquals("MB0001", MatriculeAffichage.versNumero("GYM-000001"));
        assertEquals("MB0012", MatriculeAffichage.versNumero("gym-12"));
    }

    @Test
    void rechercheAccepteLesDeuxEcritures() {
        assertEquals("MB0001 GYM-000001", MatriculeAffichage.pourRecherche("MB0001"));
    }

    @Test
    void valeursInattenduesRestentLisibles() {
        assertEquals("", MatriculeAffichage.deNumero(null));
        assertEquals("MB-ancien", MatriculeAffichage.deNumero("MB-ancien"));
        assertEquals("", MatriculeAffichage.versNumero(null));
    }
}
