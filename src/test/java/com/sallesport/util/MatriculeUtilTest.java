package com.sallesport.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Format centralisé : les deux écritures et les saisies approximatives. */
class MatriculeUtilTest {

    @Test
    void normaliseMajusculesEtEspaces() {
        assertEquals("GYM-000001", MatriculeUtil.normaliser("  gym-000001  "));
        assertEquals("GYM000001", MatriculeUtil.normaliser("gym 000001"));
        assertEquals("", MatriculeUtil.normaliser(null));
    }

    @Test
    void accepteLesDeuxFormats() {
        assertTrue(MatriculeUtil.formatValide("MB0001"));
        assertTrue(MatriculeUtil.formatValide("GYM-000001"));
        assertTrue(MatriculeUtil.formatValide("gym 1"));
        assertTrue(MatriculeUtil.formatValide("mb 1"));
        assertFalse(MatriculeUtil.formatValide("MB-ancien"));
        assertFalse(MatriculeUtil.formatValide("ABC"));
        assertFalse(MatriculeUtil.formatValide(null));
    }

    @Test
    void conversionTechniqueEtAffichage() {
        assertEquals("MB0001", MatriculeUtil.versTechnique("GYM-000001"));
        assertEquals("MB0001", MatriculeUtil.versTechnique("mb 1"));
        assertEquals("MB0012", MatriculeUtil.versTechnique("gym-12"));
        assertEquals("GYM-000001", MatriculeUtil.versAffichage("MB0001"));
        assertEquals("GYM-000012", MatriculeUtil.versAffichage("mb12"));
    }

    @Test
    void rechercheTolereLesDeuxEcritures() {
        assertEquals("MB0001 GYM-000001", MatriculeUtil.pourRecherche("GYM-000001"));
        assertEquals("MB0001 GYM-000001", MatriculeUtil.pourRecherche("mb0001"));
        assertEquals("MB-ANCIEN", MatriculeUtil.pourRecherche("MB-ancien"));
    }
}
