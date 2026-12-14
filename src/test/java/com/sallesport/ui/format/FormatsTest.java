package com.sallesport.ui.format;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

/** Formats d'affichage : identiques partout, jamais bruts. */
class FormatsTest {

    private static final char NBSP = Formats.ESPACE_INSECABLE;

    @Test
    void montantGroupeLesMilliersEtAjouteLaDevise() {
        assertEquals("25" + NBSP + "000" + NBSP + "FCFA", Formats.montant(25000));
        assertEquals("125" + NBSP + "000" + NBSP + "FCFA", Formats.montant(125000));
        assertEquals("5" + NBSP + "000" + NBSP + "FCFA", Formats.montant(5000));
        assertEquals("900" + NBSP + "FCFA", Formats.montant(900));
    }

    @Test
    void montantArronditCarLeFcfaNaPasDeCentimes() {
        assertEquals("1" + NBSP + "000" + NBSP + "FCFA", Formats.montant(999.6));
    }

    @Test
    void grouperGereLesLongueursLimites() {
        assertEquals("", Formats.grouper("", ' '));
        assertEquals("1", Formats.grouper("1", ' '));
        assertEquals("1 000 000", Formats.grouper("1000000", ' '));
        assertEquals("12 345", Formats.grouper("12345", ' '));
    }

    @Test
    void dateLongueEnFrancais() {
        assertEquals("29 sept. 2026", Formats.date(LocalDate.of(2026, 9, 29)));
        assertEquals(Formats.VIDE, Formats.date(null));
        assertEquals("29/09/2026", Formats.dateCourte(LocalDate.of(2026, 9, 29)));
    }

    @Test
    void dateRelativeAujourdHuiHierPuisDate() {
        LocalDateTime maintenant = LocalDateTime.of(2026, 9, 29, 20, 0);
        assertEquals("Aujourd'hui, 18:30", Formats.dateRelative(LocalDateTime.of(2026, 9, 29, 18, 30), maintenant));
        assertEquals("Hier, 09:12", Formats.dateRelative(LocalDateTime.of(2026, 9, 28, 9, 12), maintenant));
        assertEquals("25 sept. 2026", Formats.dateRelative(LocalDateTime.of(2026, 9, 25, 9, 42), maintenant));
    }

    @Test
    void echeanceFormuleeDunCoupDoeil() {
        LocalDate jour = LocalDate.of(2026, 9, 29);
        assertEquals("Expire aujourd'hui", Formats.echeance(jour, jour));
        assertEquals("Expire demain", Formats.echeance(jour.plusDays(1), jour));
        assertEquals("Expire dans 4 jours", Formats.echeance(jour.plusDays(4), jour));
        assertEquals("Expiré depuis 1 jour", Formats.echeance(jour.minusDays(1), jour));
        assertEquals("Expiré depuis 3 jours", Formats.echeance(jour.minusDays(3), jour));
        assertEquals("Jusqu'au 31 déc. 2026", Formats.echeance(LocalDate.of(2026, 12, 31), jour));
    }

    @Test
    void initialesDeriveesDuNom() {
        assertEquals("AN", Formats.initiales("Aïssatou Ndiaye"));
        assertEquals("MS", Formats.initiales("  moussa   sow  "));
        assertEquals("M", Formats.initiales("Moussa"));
        assertEquals("?", Formats.initiales(""));
        assertEquals("?", Formats.initiales(null));
    }

    @Test
    void rechercheInsensibleALaCasseEtAuxAccents() {
        assertTrue(Formats.correspond("Aïssatou Ndiaye", "aissatou"));
        assertTrue(Formats.correspond("Aïssatou Ndiaye", "NDIAYE ais"));
        assertTrue(Formats.correspond("Élodie Faye MB0004", "elodie mb0004"));
        assertTrue(Formats.correspond("Moussa Sow", ""));
        assertFalse(Formats.correspond("Moussa Sow", "moussa ba"));
    }

    @Test
    void modesDePaiementLisibles() {
        assertEquals("Orange Money", Formats.modePaiement("ORANGE_MONEY"));
        assertEquals("Espèces", Formats.modePaiement("especes"));
        assertEquals("Carte bancaire", Formats.modePaiement("CARTE_BANCAIRE"));
        assertEquals(Formats.VIDE, Formats.modePaiement(null));
    }

    @Test
    void nomCompletSansEspaceSuperflu() {
        assertEquals("Moussa Sow", Formats.nomComplet(" Moussa ", "Sow"));
        assertEquals("Sow", Formats.nomComplet(null, "Sow"));
    }
}
