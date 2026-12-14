package com.sallesport.ui.form;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

/**
 * Regles de saisie : un message doit dire COMMENT corriger, et une regle de
 * format ne juge pas une valeur vide (c'est le role de "requis").
 */
class ReglesTest {

    @Test
    void requisRefuseVideEtBlanc() {
        assertEquals("Obligatoire", Regles.requis("", "Obligatoire"));
        assertEquals("Obligatoire", Regles.requis("   ", "Obligatoire"));
        assertEquals("Obligatoire", Regles.requis((Object) null, "Obligatoire"));
        assertNull(Regles.requis("Sow", "Obligatoire"));
        assertNull(Regles.requis((Object) 12, "Obligatoire"));
    }

    @Test
    void telephoneSenegalaisAccepteLesFormesUsuelles() {
        assertNull(Regles.telephone("77 123 45 67"));
        assertNull(Regles.telephone("771234567"));
        assertNull(Regles.telephone("+221 77 123 45 67"));
        assertNull(Regles.telephone("00221771234567"));
        assertNull(Regles.telephone("33-812-34-56"));
        assertNull(Regles.telephone(""), "Une regle de format ne juge pas le vide.");
    }

    @Test
    void telephoneIncompletExpliqueCommentCorriger() {
        String message = Regles.telephone("77 123");
        assertNotNull(message);
        assertTrue(message.contains("9 chiffres"), message);
        assertTrue(message.contains("5 saisis"), message);
    }

    @Test
    void telephoneRefuseLettresEtMauvaisPrefixe() {
        assertNotNull(Regles.telephone("77 12a 45 67"));
        assertTrue(Regles.telephone("571234567").contains("7 (mobile) ou 3 (fixe)"));
    }

    @Test
    void telephoneNormalisePourLAffichage() {
        assertEquals("77 123 45 67", Regles.normaliserTelephone("+221771234567"));
        assertEquals("77 123 45 67", Regles.normaliserTelephone("77.123.45.67"));
        assertEquals("123", Regles.normaliserTelephone(" 123 "), "Un numero invalide est laisse tel quel.");
    }

    @Test
    void emailDonneUnExemple() {
        assertNull(Regles.email("moussa@example.com"));
        assertNull(Regles.email(""));
        assertTrue(Regles.email("moussa@example").contains("Exemple"));
        assertNotNull(Regles.email("moussa example.com"));
    }

    @Test
    void dateDeNaissanceVraisemblable() {
        LocalDate jour = LocalDate.of(2026, 9, 29);
        assertNull(Regles.dateNaissance(null, jour));
        assertNull(Regles.dateNaissance(LocalDate.of(2002, 6, 14), jour));
        assertTrue(Regles.dateNaissance(jour.plusDays(1), jour).contains("futur"));
        assertTrue(Regles.dateNaissance(LocalDate.of(1900, 1, 1), jour).contains("110 ans"));
        assertTrue(Regles.dateNaissance(LocalDate.of(2025, 1, 1), jour).contains("5 ans"));
    }

    @Test
    void montantBorne() {
        assertNull(Regles.montant(25000L, 100, 5_000_000));
        assertNull(Regles.montant(null, 100, 5_000_000));
        assertTrue(Regles.montant(50L, 100, 5_000_000).contains("au moins"));
        assertTrue(Regles.montant(9_000_000L, 100, 5_000_000).contains("dépasser"));
    }

    @Test
    void premiereRendLaPremiereErreur() {
        assertEquals("a", Regles.premiere(null, "a", "b"));
        assertNull(Regles.premiere(null, null));
    }

    @Test
    void longueurMaxDitOuOnEnEst() {
        assertNull(Regles.longueurMax("abc", 3));
        assertTrue(Regles.longueurMax("abcd", 3).contains("actuellement 4"));
    }
}
