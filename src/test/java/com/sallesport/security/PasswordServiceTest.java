package com.sallesport.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests du service de hachage.
 *
 * <p>Portent sur la propriete la plus importante du service : la saisie doit
 * etre verifiee face a un condensat, jamais contre une valeur stockee en
 * clair. Un retour arriere vers une comparaison directe passerait tous les
 * tests de verification mais rouvrirait la faille.</p>
 */
class PasswordServiceTest {

    @Test
    @DisplayName("Un mot de passe verifie contre son propre condensat")
    void unMotDePasseVerifieContreSonCondensat() {
        String condensat = PasswordService.hacher("admin123");

        assertTrue(PasswordService.verifier("admin123", condensat));
    }

    @Test
    @DisplayName("Un mot de passe errone est refuse")
    void unMotDePasseErroneEstRefuse() {
        String condensat = PasswordService.hacher("admin123");

        assertFalse(PasswordService.verifier("admin124", condensat));
        assertFalse(PasswordService.verifier("", condensat));
        assertFalse(PasswordService.verifier("ADMIN123", condensat));
    }

    @Test
    @DisplayName("Le mot de passe d'origine n'apparait pas dans le condensat")
    void leMotDePasseOrigineNApparaitPasDansLeCondensat() {
        String condensat = PasswordService.hacher("motDePasseSecret");

        assertFalse(condensat.contains("motDePasseSecret"));
    }

    @Test
    @DisplayName("Deux hachages du meme mot de passe diffèrent (sel distinct)")
    void deuxHachagesDuMemeMotDePasseDifferent() {
        String premier = PasswordService.hacher("memeMotDePasse");
        String second = PasswordService.hacher("memeMotDePasse");

        // Sans sel distinct, deux comptes ayant le même mot de passe
        // seraient reconnaissables à la simple comparaison de lignes.
        assertNotEquals(premier, second);

        // Les deux condensats restent néanmoins valides.
        assertTrue(PasswordService.verifier("memeMotDePasse", premier));
        assertTrue(PasswordService.verifier("memeMotDePasse", second));
    }

    @Test
    @DisplayName("Un condensat illisible est un echec, pas une erreur")
    void unCondensatIllisibleEstUnEchec() {
        // Un mot de passe en clair laissé en base par une ancienne version
        // ne doit ni être accepté, ni faire échouer l'application.
        assertFalse(PasswordService.verifier("admin123", "admin123"));
        assertFalse(PasswordService.verifier("admin123", "pas-un-condensat"));
        assertFalse(PasswordService.verifier("admin123", ""));
        assertFalse(PasswordService.verifier("admin123", null));
    }

    @Test
    @DisplayName("Le hachage refuse une saisie vide")
    void leHachageRefuseUneSaisieVide() {
        assertThrows(
                com.sallesport.exception.ValidationException.class,
                () -> PasswordService.hacher("")
        );
        assertThrows(
                com.sallesport.exception.ValidationException.class,
                () -> PasswordService.hacher(null)
        );
    }

    @Test
    @DisplayName("La robustesse exigée rejette les mots de passe faibles")
    void laRobustesseExigeeRejetteLesMotsDePasseFaibles() {
        assertThrows(
                com.sallesport.exception.ValidationException.class,
                () -> PasswordService.exigerRobustesse("court1")
        );
        assertThrows(
                com.sallesport.exception.ValidationException.class,
                () -> PasswordService.exigerRobustesse("unmotdepasse")
        );
        assertThrows(
                com.sallesport.exception.ValidationException.class,
                () -> PasswordService.exigerRobustesse("  ")
        );
    }

    @Test
    @DisplayName("La robustesse exigée accepte un mot de passe correct")
    void laRobustesseExigeeAccepteUnMotDePasseCorrect() {
        // Ne leve pas : le message d'échec est réservé aux cas invalides.
        PasswordService.exigerRobustesse("Gymfit2026");
    }

    @Test
    @DisplayName("La vérification à blanc est toujours fausse")
    void laVerificationABlancEstToujoursFausse() {
        // Elle sert à consommer du temps de calcul, pas à autoriser.
        assertFalse(PasswordService.verifierSansCompteAssocie("n'importe-quoi"));
        assertFalse(PasswordService.verifierSansCompteAssocie(""));
    }
}
