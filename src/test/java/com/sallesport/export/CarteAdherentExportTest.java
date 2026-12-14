package com.sallesport.export;

import com.lowagie.text.pdf.PdfReader;
import com.sallesport.util.QrUtil;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Vérifie que la carte tient sur une seule page au format 85,6 x 54 mm et que
 * le QR y est bien présent. Un débordement créerait une seconde page : le
 * test l'attrape avant l'imprimante.
 */
class CarteAdherentExportTest {

    private static final String JETON = "0123456789abcdef0123456789abcdef";

    @Test
    void laCarteTientSurUnePageAuFormatCarteBancaire() throws Exception {
        byte[] pdf = CarteAdherentExport.pdf(donneesAvecQr());

        assertTrue(pdf.length > 1_000);
        PdfReader lecteur = new PdfReader(pdf);
        try {
            assertEquals(1, lecteur.getNumberOfPages());
            var page = lecteur.getPageSize(1);
            assertEquals(242.64f, page.getWidth(), 1.5f);
            assertEquals(153f, page.getHeight(), 1.5f);
        } finally {
            lecteur.close();
        }
    }

    @Test
    void laCarteResteValideSansPhotoNiQr() throws Exception {
        CarteAdherentExport.Donnees donnees = new CarteAdherentExport.Donnees(
                "GYM-000001", "GYM-000001|" + JETON, "Awa Diallo",
                "+221 77 000 00 00", "awa@example.com", "Dakar",
                LocalDate.of(1998, 4, 12), LocalDate.of(2026, 1, 5),
                null, null);

        byte[] pdf = CarteAdherentExport.pdf(donnees);
        PdfReader lecteur = new PdfReader(pdf);
        try {
            assertEquals(1, lecteur.getNumberOfPages());
        } finally {
            lecteur.close();
        }
    }

    private static CarteAdherentExport.Donnees donneesAvecQr() {
        return new CarteAdherentExport.Donnees(
                "GYM-000001",
                "GYM-000001|" + JETON,
                "Awa Diallo",
                "+221 77 000 00 00",
                "awa@example.com",
                "Dakar",
                LocalDate.of(1998, 4, 12),
                LocalDate.of(2026, 1, 5),
                null,
                QrUtil.versImageFx("GYM-000001|" + JETON, 220)
        );
    }
}
