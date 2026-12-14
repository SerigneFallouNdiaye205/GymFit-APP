package com.sallesport.export;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Verifie les formats PDF et CSV sans demarrer JavaFX. */
class ListeAdherentsExportTest {

    private static final ListeAdherentsExport.Ligne AWA =
            new ListeAdherentsExport.Ligne("GYM-000001", "Awa Ndiaye", "+221 77 123 45 67",
                    "Perte de poids", "Actif");
    private static final ListeAdherentsExport.Ligne AMADOU =
            new ListeAdherentsExport.Ligne("GYM-000002", "Amadou; Diallo", "",
                    "Aucun", "Expiré");

    @Test
    void csvAvecBomEtEchappementDesPointsVirgules() {
        String csv = ListeAdherentsExport.csv(List.of(AWA, AMADOU));
        assertTrue(csv.startsWith("\uFEFFMatricule;Adherent;Telephone;Objectif;Statut\n"));
        assertTrue(csv.contains("GYM-000001;Awa Ndiaye"));
        assertTrue(csv.contains("\"Amadou; Diallo\""));
        assertTrue(csv.contains(";Expiré\n"));
    }

    @Test
    void libellesDeStatutCoherentsAvecLeTableau() {
        assertEquals("Actif", ListeAdherentsExport.libelleStatut("ACTIF"));
        assertEquals("Expiré", ListeAdherentsExport.libelleStatut("EXPIRE"));
    }

    @Test
    void pdfEstUnVraiDocument() throws Exception {
        byte[] pdf = ListeAdherentsExport.pdf("Liste des adhérents", List.of(AWA));
        assertTrue(pdf.length > 500);
        String debut = new String(pdf, 0, 8, StandardCharsets.ISO_8859_1);
        assertEquals("%PDF-1.5", debut);
    }
}
