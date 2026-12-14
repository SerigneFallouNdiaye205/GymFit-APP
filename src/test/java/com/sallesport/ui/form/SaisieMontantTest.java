package com.sallesport.ui.form;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

/**
 * Reformatage pendant la frappe : le texte est groupe par milliers et le
 * curseur reste juste apres le chiffre que l'utilisateur vient de taper.
 */
class SaisieMontantTest {

    @Test
    void groupeLesMilliersEtGardeLeCurseurEnFin() {
        SaisieMontant.Resultat r = SaisieMontant.reformater("25000", 5);
        assertEquals("25 000", r.texte());
        assertEquals(6, r.curseur());
    }

    @Test
    void insertionAuMilieuGardeLeCurseurApresLeChiffreTape() {
        // "25 000" + "1" tape apres le "2" -> "215000" -> "215 000", curseur apres "21".
        SaisieMontant.Resultat r = SaisieMontant.reformater("215 000", 2);
        assertEquals("215 000", r.texte());
        assertEquals(2, r.curseur());
    }

    @Test
    void ignoreLesLettresEtLesSeparateursColles() {
        SaisieMontant.Resultat r = SaisieMontant.reformater("25 000 FCFA", 11);
        assertEquals("25 000", r.texte());
        assertEquals(6, r.curseur());
    }

    @Test
    void supprimeLesZerosDeTete() {
        SaisieMontant.Resultat r = SaisieMontant.reformater("0075", 4);
        assertEquals("75", r.texte());
        assertEquals(2, r.curseur());
        assertEquals("0", SaisieMontant.reformater("0", 1).texte());
    }

    @Test
    void refuseAuDelaDeDouzeChiffres() {
        assertNull(SaisieMontant.reformater("1234567890123", 13));
    }

    @Test
    void videResteVide() {
        SaisieMontant.Resultat r = SaisieMontant.reformater("", 0);
        assertEquals("", r.texte());
        assertEquals(0, r.curseur());
        assertNull(SaisieMontant.valeur(""));
    }

    @Test
    void valeurNumerique() {
        assertEquals(125000L, SaisieMontant.valeur("125 000"));
    }
}
