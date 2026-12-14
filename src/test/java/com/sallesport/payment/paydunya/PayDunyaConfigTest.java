package com.sallesport.payment.paydunya;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.sallesport.payment.ModePaiement;

class PayDunyaConfigTest {

    @AfterEach
    void nettoyer() {
        System.clearProperty("paydunya.masterKey");
        System.clearProperty("paydunya.privateKey");
        System.clearProperty("paydunya.token");
        System.clearProperty("paydunya.mode");
        System.clearProperty("paydunya.baseUrl");
    }

    @Test
    void shouldBeDisabledWithoutKeys() {
        PayDunyaConfig config = PayDunyaConfig.personnalisee(
                "", "private", "token", false, "GymFit", "", "", "", "");
        assertFalse(config.estConfigure());
    }

    @Test
    void shouldBeEnabledWithTheThreeKeys() {
        PayDunyaConfig config = PayDunyaConfig.personnalisee(
                "master", "private", "token", false, "GymFit", "", "", "", "");
        assertTrue(config.estConfigure());
    }

    @Test
    void shouldChooseSandboxByDefaultAndProductionWhenRequested() {
        PayDunyaConfig test = PayDunyaConfig.personnalisee(
                "master", "private", "token", false, "GymFit", "", "", "", "");
        assertEquals(PayDunyaConfig.URL_SANDBOX, test.baseUrl());
        assertEquals("test", test.mode());

        PayDunyaConfig live = PayDunyaConfig.personnalisee(
                "master", "private", "token", true, "GymFit", "", "", "", "");
        assertEquals(PayDunyaConfig.URL_PRODUCTION, live.baseUrl());
        assertEquals("live", live.mode());
    }

    @Test
    void shouldStripTrailingSlashFromOverride() {
        PayDunyaConfig config = PayDunyaConfig.personnalisee(
                "master", "private", "token", false, "GymFit", "", "", "", "http://localhost:9999/");
        assertEquals("http://localhost:9999", config.baseUrl());
    }

    @Test
    void shouldReadSystemPropertiesBeforeDefaults() {
        System.setProperty("paydunya.masterKey", "master");
        System.setProperty("paydunya.privateKey", "private");
        System.setProperty("paydunya.token", "token");
        System.setProperty("paydunya.mode", "live");

        PayDunyaConfig config = PayDunyaConfig.depuisEnvironnement();
        assertTrue(config.estConfigure());
        assertTrue(config.production());
        assertEquals("live", config.mode());
    }

    @Test
    void shouldNeverExposeKeysInToString() {
        PayDunyaConfig config = PayDunyaConfig.personnalisee(
                "master-secret", "private-secret", "token-secret", false, "GymFit", "", "", "", "");
        String texte = config.toString();
        assertFalse(texte.contains("master-secret"));
        assertFalse(texte.contains("private-secret"));
        assertFalse(texte.contains("token-secret"));
    }

    @Test
    void shouldMapPaymentModesToPayDunyaChannels() {
        assertEquals("wave-senegal", ModePaiement.WAVE.getCanalPayDunya());
        assertEquals("orange-money-senegal", ModePaiement.ORANGE_MONEY.getCanalPayDunya());
        assertEquals("card", ModePaiement.CARTE_BANCAIRE.getCanalPayDunya());
        assertNull(ModePaiement.MTN_MOBILE_MONEY.getCanalPayDunya());
        assertNull(ModePaiement.ESPECES.getCanalPayDunya());
    }
}
