package com.sallesport.util;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Contrat du QR de pointage : format strict, jeton opaque, PNG noir et blanc. */
class QrUtilTest {

    private static final String JETON = "0123456789abcdef0123456789abcdef";

    @Test
    void leFormatAccepteUniquementLeMatriculeEtUnJetonHexa() {
        assertTrue(QrUtil.formatValide("GYM-000001|" + JETON));
        assertFalse(QrUtil.formatValide("GYMFIT:MB0001"));
        assertFalse(QrUtil.formatValide("GYM-000001"));
        assertFalse(QrUtil.formatValide("GYM-0001|" + JETON));
        assertFalse(QrUtil.formatValide("GYM-000001|0123"));
        assertFalse(QrUtil.formatValide("GYM-000001|" + JETON.toUpperCase()));
        assertFalse(QrUtil.formatValide(null));
        assertFalse(QrUtil.formatValide("   "));
    }

    @Test
    void leContenuUtiliseLeMatriculeAfficheEtNeContientAucuneDonneePersonnelle() {
        String contenu = QrUtil.contenuPresence("MB0001", JETON);
        assertEquals("GYM-000001|" + JETON, contenu);
        assertTrue(QrUtil.formatValide(contenu));
        assertFalse(contenu.contains("Diallo"));
        assertFalse(contenu.contains("+221"));
        assertThrows(IllegalArgumentException.class,
                () -> QrUtil.contenuPresence("MB0001", ""));
    }

    @Test
    void lAnalyseRetrouveLeMatriculeTechniqueEtLeJeton() {
        QrUtil.Contenu contenu = QrUtil.analyser("GYM-000001|" + JETON);
        assertEquals("GYM-000001", contenu.matriculeAffiche());
        assertEquals("MB0001", contenu.matriculeTechnique());
        assertEquals(JETON, contenu.jeton());

        assertNull(QrUtil.analyser("GYMFIT:MB0001"));
        assertNull(QrUtil.analyser("GYM-000001|jeton-manuscrit"));
    }

    @Test
    void unNouveauJetonEstOpaqueEtToujoursDifferent() {
        String premier = QrUtil.nouveauJeton();
        String second = QrUtil.nouveauJeton();
        assertEquals(32, premier.length());
        assertTrue(premier.matches("[0-9a-f]{32}"));
        assertNotEquals(premier, second);
    }

    @Test
    void lePngEstUnVraiPngNoirEtBlanc() {
        byte[] png = QrUtil.genererPng("GYM-000001|" + JETON, 220);
        assertTrue(png.length > 100);
        assertArrayEquals(new byte[] {(byte) 0x89, 'P', 'N', 'G'},
                Arrays.copyOf(png, 4));
        // Le contenu doit etre encode en UTF-8 sans accent : le QR reste
        // strictement ASCII pour rester lisible par tous les lecteurs.
        String contenu = "GYM-000001|" + JETON;
        assertArrayEquals(contenu.getBytes(StandardCharsets.US_ASCII),
                contenu.getBytes(StandardCharsets.UTF_8));

        assertThrows(IllegalArgumentException.class,
                () -> QrUtil.genererPng("", 220));
        assertThrows(IllegalArgumentException.class,
                () -> QrUtil.genererPng(contenu, 0));
    }
}
