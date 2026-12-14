package com.sallesport.payment;

import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import com.sallesport.model.Abonnement;
import com.sallesport.model.Membre;
import com.sallesport.model.Paiement;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RecuPaiementPdfTest {

    @TempDir
    Path dossierTemporaire;

    @Test
    void genereUnPdfLisiblePourUnPaiementValide() throws Exception {
        Paiement paiement = new Paiement(0, 3, 5, 12500,
                LocalDateTime.of(2026, 11, 17, 12, 0), "ESPECES", "VALIDE", "PAY-TEST-001");
        Membre membre = new Membre();
        membre.setNumeroMembre("MB0003");
        membre.setPrenom("Aminata");
        membre.setNom("Diop");
        Abonnement abonnement = new Abonnement(5, 3, "MENSUEL", 12500,
                LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30), "ACTIF");

        Path fichier = RecuPaiementPdf.generer(paiement, membre, abonnement, dossierTemporaire);

        assertTrue(Files.exists(fichier));
        assertTrue(Files.size(fichier) > 0);
        try (PdfReader pdf = new PdfReader(Files.readAllBytes(fichier))) {
            assertEquals(1, pdf.getNumberOfPages());
            String contenu = new PdfTextExtractor(pdf).getTextFromPage(1);
            assertTrue(contenu.contains("PAY-TEST-001"));
            assertTrue(contenu.contains("Aminata Diop"));
            assertTrue(contenu.contains("MB0003"));
        }
    }

    @Test
    void refuseDeGenererUnRecuPourUnPaiementEnAttente() {
        Paiement paiement = new Paiement(0, 3, 5, 12500,
                LocalDateTime.now(), "ESPECES", "EN_ATTENTE", "PAY-TEST-002");

        assertThrows(IllegalArgumentException.class,
                () -> RecuPaiementPdf.generer(paiement, null, null, dossierTemporaire));
    }
}
