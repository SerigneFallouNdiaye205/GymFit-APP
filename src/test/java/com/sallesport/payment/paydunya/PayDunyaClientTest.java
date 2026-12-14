package com.sallesport.payment.paydunya;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sallesport.model.Membre;
import com.sallesport.model.Paiement;
import com.sallesport.payment.ModePaiement;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

class PayDunyaClientTest {

    private static final String MASTER = "master_test";

    private HttpServer serveur;
    private String baseUrl;
    private final AtomicReference<String> chemin = new AtomicReference<>();
    private final AtomicReference<String> corps = new AtomicReference<>();
    private final AtomicReference<String> masterRecu = new AtomicReference<>();
    private final AtomicReference<String> priveRecu = new AtomicReference<>();
    private final AtomicReference<String> tokenRecu = new AtomicReference<>();
    private final AtomicReference<String> reponseCreation = new AtomicReference<>();
    private final AtomicReference<String> reponseConfirmation = new AtomicReference<>();
    private final java.util.concurrent.atomic.AtomicInteger appelsConfirm = new java.util.concurrent.atomic.AtomicInteger();
    private final java.util.concurrent.atomic.AtomicInteger echecsConfirm = new java.util.concurrent.atomic.AtomicInteger();
    private final java.util.concurrent.atomic.AtomicInteger appelsCreation = new java.util.concurrent.atomic.AtomicInteger();
    private final java.util.concurrent.atomic.AtomicInteger echecsCreation = new java.util.concurrent.atomic.AtomicInteger();

    @BeforeEach
    void demarrer() throws IOException {
        appelsConfirm.set(0);
        echecsConfirm.set(0);
        appelsCreation.set(0);
        echecsCreation.set(0);
        reponseCreation.set("{\"response_code\":\"00\","
                + "\"response_text\":\"https://paydunya.test/checkout\","
                + "\"token\":\"test_123\"}");
        reponseConfirmation.set("{\"response_code\":\"00\","
                + "\"response_text\":\"Transaction Found\","
                + "\"hash\":\"" + sha512(MASTER) + "\","
                + "\"status\":\"completed\","
                + "\"invoice\":{\"token\":\"test_123\",\"total_amount\":15000},"
                + "\"custom_data\":{\"reference\":\"PAY-42\"},"
                + "\"receipt_url\":\"https://paydunya.test/recu.pdf\"}");

        serveur = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        serveur.createContext("/checkout-invoice/create", echange -> {
            enregistrer(echange);
            int appel = appelsCreation.incrementAndGet();
            if (appel <= echecsCreation.get()) {
                repondreCode(echange, 500, "{\"response_code\":\"99\",\"response_text\":\"temp\"}");
                return;
            }
            repondre(echange, reponseCreation.get());
        });
        serveur.createContext("/checkout-invoice/confirm/test_123", echange -> {
            enregistrer(echange);
            int appel = appelsConfirm.incrementAndGet();
            if (appel <= echecsConfirm.get()) {
                repondreCode(echange, 500, "{\"response_code\":\"99\",\"response_text\":\"temp\"}");
                return;
            }
            repondre(echange, reponseConfirmation.get());
        });
        serveur.start();
        baseUrl = "http://127.0.0.1:" + serveur.getAddress().getPort();
    }

    @AfterEach
    void arreter() {
        if (serveur != null) {
            serveur.stop(0);
        }
    }

    @Test
    void shouldCreateInvoiceWithHeadersCustomerAndChannel() throws Exception {
        PayDunyaClient client = client();
        PayDunyaClient.Facture facture = client.creerFacture(paiement(), membre(), ModePaiement.WAVE);

        assertEquals("test_123", facture.token());
        assertEquals("https://paydunya.test/checkout", facture.url());
        assertEquals("/checkout-invoice/create", chemin.get());
        assertEquals(MASTER, masterRecu.get());
        assertEquals("private_test", priveRecu.get());
        assertEquals("token_test", tokenRecu.get());

        JsonObject envoye = JsonParser.parseString(corps.get()).getAsJsonObject();
        JsonObject invoice = envoye.getAsJsonObject("invoice");
        assertEquals(15000, invoice.get("total_amount").getAsLong());
        assertEquals("wave-senegal", invoice.getAsJsonArray("channels").get(0).getAsString());
        assertEquals("Awa Diop", invoice.getAsJsonObject("customer").get("name").getAsString());
        assertEquals("awa@example.com", invoice.getAsJsonObject("customer").get("email").getAsString());
        assertEquals("GymFit", envoye.getAsJsonObject("store").get("name").getAsString());
        assertEquals("PAY-42", envoye.getAsJsonObject("custom_data").get("reference").getAsString());
    }

    @Test
    void shouldIncludeConfiguredReturnCancelAndCallbackUrls() throws Exception {
        PayDunyaConfig config = PayDunyaConfig.personnalisee(
                MASTER, "private_test", "token_test", false, "GymFit",
                "https://gymfit.test/retour", "https://gymfit.test/annulation",
                "https://gymfit.test/callback", baseUrl);

        new PayDunyaClient(config).creerFacture(paiement(), membre(), ModePaiement.WAVE);

        JsonObject actions = JsonParser.parseString(corps.get()).getAsJsonObject()
                .getAsJsonObject("actions");
        assertEquals("https://gymfit.test/retour", actions.get("return_url").getAsString());
        assertEquals("https://gymfit.test/annulation", actions.get("cancel_url").getAsString());
        assertEquals("https://gymfit.test/callback", actions.get("callback_url").getAsString());
    }

    @Test
    void shouldNotRestrictChannelsForMtn() throws Exception {
        PayDunyaClient client = client();
        client.creerFacture(paiement(), membre(), ModePaiement.MTN_MOBILE_MONEY);

        JsonObject envoye = JsonParser.parseString(corps.get()).getAsJsonObject();
        assertFalse(envoye.getAsJsonObject("invoice").has("channels"));
    }

    @Test
    void shouldConfirmInvoiceAndVerifyHash() throws Exception {
        PayDunyaClient client = client();
        PayDunyaClient.Statut statut = client.confirmer("test_123");

        assertTrue(statut.estPaye());
        assertEquals(15000, statut.montant());
        assertEquals("PAY-42", statut.reference());
        assertEquals("https://paydunya.test/recu.pdf", statut.recuUrl());
        assertEquals("/checkout-invoice/confirm/test_123", chemin.get());
    }

    @Test
    void shouldRejectResponseWithBadHash() {
        reponseConfirmation.set("{\"response_code\":\"00\",\"status\":\"completed\","
                + "\"hash\":\"deadbeef\",\"invoice\":{\"total_amount\":15000}}");

        PayDunyaClient client = client();
        PayDunyaException erreur = assertThrows(PayDunyaException.class,
                () -> client.confirmer("test_123"));
        assertTrue(erreur.getMessage().contains("authentifiée"));
    }

    @Test
    void shouldRejectResponseWithoutHash() {
        reponseConfirmation.set("{\"response_code\":\"00\",\"status\":\"completed\","
                + "\"invoice\":{\"total_amount\":15000}}");

        PayDunyaClient client = client();
        PayDunyaException erreur = assertThrows(PayDunyaException.class,
                () -> client.confirmer("test_123"));
        assertTrue(erreur.getMessage().contains("signature d'authentification"));
    }

    @Test
    void shouldSurfaceApiError() {
        reponseCreation.set("{\"response_code\":\"100\",\"response_text\":\"Clé invalide\"}");

        PayDunyaClient client = client();
        PayDunyaException erreur = assertThrows(PayDunyaException.class,
                () -> client.creerFacture(paiement(), membre(), ModePaiement.WAVE));
        assertEquals("Clé invalide", erreur.getMessage());
    }

    @Test
    void shouldRefuseInvoiceWithoutConfiguration() {
        PayDunyaConfig config = PayDunyaConfig.personnalisee(
                "", "", "", false, "GymFit", "", "", "", baseUrl);
        PayDunyaClient client = new PayDunyaClient(config);

        assertThrows(PayDunyaException.class,
                () -> client.creerFacture(paiement(), membre(), ModePaiement.WAVE));
    }

    @Test
    void shouldRejectCompletedResponseWithoutHash() {
        reponseConfirmation.set("{\"response_code\":\"00\",\"status\":\"completed\","
                + "\"invoice\":{\"total_amount\":15000},"
                + "\"custom_data\":{\"reference\":\"PAY-42\"}}");

        PayDunyaClient client = client();
        PayDunyaException erreur = assertThrows(PayDunyaException.class,
                () -> client.confirmer("test_123"));
        assertTrue(erreur.getMessage().toLowerCase().contains("hash"));
    }

    @Test
    void shouldAcceptPendingResponseWithoutHash() throws Exception {
        reponseConfirmation.set("{\"response_code\":\"00\",\"status\":\"pending\","
                + "\"invoice\":{\"total_amount\":15000},"
                + "\"custom_data\":{\"reference\":\"PAY-42\"}}");

        PayDunyaClient.Statut statut = client().confirmer("test_123");
        assertTrue(statut.estEnAttente());
        assertFalse(statut.estPaye());
    }

    @Test
    void shouldConfirmForPaymentAndRejectAmountMismatch() {
        Paiement p = paiement();
        p.setTokenPaydunya("test_123");
        p.setMontant(9999);

        PayDunyaException erreur = assertThrows(PayDunyaException.class,
                () -> client().confirmerPour(p));
        assertTrue(erreur.getMessage().contains("montant"));
    }

    @Test
    void shouldConfirmForPaymentAndRejectReferenceMismatch() {
        reponseConfirmation.set("{\"response_code\":\"00\","
                + "\"response_text\":\"Transaction Found\","
                + "\"hash\":\"" + sha512(MASTER) + "\","
                + "\"status\":\"completed\","
                + "\"invoice\":{\"token\":\"test_123\",\"total_amount\":15000},"
                + "\"custom_data\":{\"reference\":\"AUTRE\"},"
                + "\"receipt_url\":\"https://paydunya.test/recu.pdf\"}");
        Paiement p = paiement();
        p.setTokenPaydunya("test_123");

        PayDunyaException erreur = assertThrows(PayDunyaException.class,
                () -> client().confirmerPour(p));
        assertTrue(erreur.getMessage().toLowerCase().contains("référence".toLowerCase()));
    }

    @Test
    void shouldReportCancelledOrFailedAsAnnule() {
        PayDunyaClient.Statut cancelled = new PayDunyaClient.Statut("CANCELLED", "t", 0, "", "", "");
        PayDunyaClient.Statut failed = new PayDunyaClient.Statut("FAILED", "t", 0, "", "", "");
        PayDunyaClient.Statut pending = new PayDunyaClient.Statut("PENDING", "t", 0, "", "", "");

        assertTrue(cancelled.estAnnule());
        assertTrue(failed.estAnnule());
        assertFalse(pending.estAnnule());
    }

    @Test
    void shouldRetryGetConfirmationOnServerError() throws Exception {
        echecsConfirm.set(1);
        PayDunyaClient.Statut statut = client().confirmer("test_123");

        assertTrue(statut.estPaye());
        assertEquals(2, appelsConfirm.get());
    }

    @Test
    void shouldNotRetryPostOnCreation() {
        echecsCreation.set(1);
        PayDunyaClient client = client();

        assertThrows(PayDunyaException.class,
                () -> client.creerFacture(paiement(), membre(), ModePaiement.WAVE));
        assertEquals(1, appelsCreation.get());
    }

    private PayDunyaClient client() {
        PayDunyaConfig config = PayDunyaConfig.personnalisee(
                MASTER, "private_test", "token_test", false, "GymFit", "", "", "", baseUrl);
        return new PayDunyaClient(config);
    }

    private static Paiement paiement() {
        Paiement paiement = new Paiement();
        paiement.setMembreId(7);
        paiement.setAbonnementId(3);
        paiement.setMontant(15000);
        paiement.setReference("PAY-42");
        return paiement;
    }

    private static Membre membre() {
        Membre membre = new Membre();
        membre.setPrenom("Awa");
        membre.setNom("Diop");
        membre.setEmail("awa@example.com");
        membre.setTelephone("771234567");
        return membre;
    }

    private void enregistrer(HttpExchange echange) throws IOException {
        chemin.set(echange.getRequestURI().getPath());
        masterRecu.set(echange.getRequestHeaders().getFirst("PAYDUNYA-MASTER-KEY"));
        priveRecu.set(echange.getRequestHeaders().getFirst("PAYDUNYA-PRIVATE-KEY"));
        tokenRecu.set(echange.getRequestHeaders().getFirst("PAYDUNYA-TOKEN"));
        corps.set(new String(echange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
    }

    private static void repondre(HttpExchange echange, String json) throws IOException {
        repondreCode(echange, 200, json);
    }

    private static void repondreCode(HttpExchange echange, int code, String json) throws IOException {
        byte[] octets = json.getBytes(StandardCharsets.UTF_8);
        echange.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
        echange.sendResponseHeaders(code, octets.length);
        try (OutputStream sortie = echange.getResponseBody()) {
            sortie.write(octets);
        }
    }

    private static String sha512(String valeur) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-512")
                    .digest(valeur.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
