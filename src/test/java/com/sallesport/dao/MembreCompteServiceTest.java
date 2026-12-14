package com.sallesport.dao;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;

import com.sallesport.security.PasswordService;

class MembreCompteServiceTest {

    @Test
    void motDePasseTemporaireRespecteLesReglesDeRobustesse() {
        String motDePasse = MembreCompteService.genererMotDePasseTemporaire();

        assertTrue(motDePasse.length() >= 8);
        assertDoesNotThrow(() -> PasswordService.exigerRobustesse(motDePasse));
    }

    @Test
    void inscriptionExposeUneFicheCompleteEtUnIdentifiantAutomatique() throws Exception {
        String fxml = Files.readString(
                Path.of("src/main/resources/fxml/inscription.fxml"),
                StandardCharsets.UTF_8);

        assertTrue(fxml.contains("fx:id=\"choixSexe\""));
        assertTrue(fxml.contains("fx:id=\"saisieNaissance\""));
        assertTrue(fxml.contains("fx:id=\"saisieAdresse\""));
        assertTrue(fxml.contains("fx:id=\"comboObjectif\""));
        assertTrue(fxml.contains("Généré automatiquement"));
        assertTrue(fxml.contains("editable=\"false\""));
    }
}
