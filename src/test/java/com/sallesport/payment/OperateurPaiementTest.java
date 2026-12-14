package com.sallesport.payment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class OperateurPaiementTest {

    @Test
    void shouldResolveCashAndMobileOperatorCodes() {
        assertEquals(ModePaiement.ESPECES, ModePaiement.fromCode("ESPECES"));
        assertEquals(ModePaiement.WAVE, ModePaiement.fromCode("WAVE"));
        assertEquals(ModePaiement.ORANGE_MONEY, ModePaiement.fromCode("ORANGE_MONEY"));
        assertEquals(ModePaiement.MTN_MOBILE_MONEY, ModePaiement.fromCode("MTN_MOBILE_MONEY"));
    }

    @Test
    void shouldGenerateLocalPaymentUrl() {
        OperateurPaiement operateur = OperateurPaiement.forMode(ModePaiement.WAVE);
        String url = operateur.buildPaymentUrl(
                "http://192.168.1.10:8080/paiement", 15000, "PAY-42-20261001", "Jean Dupont");

        assertTrue(url.startsWith("http://192.168.1.10:8080/paiement?"));
        assertTrue(url.contains("provider=WAVE"));
        assertTrue(url.contains("amount=15000"));
        assertTrue(url.contains("reference=PAY-42-20261001"));
        assertTrue(url.contains("member=Jean+Dupont"));
    }

    @Test
    void shouldReturnEmptyUrlWithoutBase() {
        OperateurPaiement operateur = OperateurPaiement.forMode(ModePaiement.WAVE);
        assertEquals("", operateur.buildPaymentUrl("", 15000, "PAY-42", "Jean Dupont"));
    }
}
