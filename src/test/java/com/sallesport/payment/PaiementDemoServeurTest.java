package com.sallesport.payment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import com.sallesport.ui.format.Formats;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class PaiementDemoServeurTest {

    @AfterEach
    void arreterServeur() {
        PaiementDemoServeur.arreter();
        System.clearProperty("gymfit.paiement.demo.hote");
    }

    @Test
    void shouldServeDemoPageWithPaymentDetails() throws Exception {
        System.setProperty("gymfit.paiement.demo.hote", "127.0.0.1");

        String url = PaiementDemoServeur.urlPaiement(
                ModePaiement.WAVE, 15000, "PAY-42-20261001", "Jean Dupont");

        HttpRequest requete = HttpRequest.newBuilder(URI.create(url)).GET().build();
        HttpResponse<String> reponse = HttpClient.newHttpClient()
                .send(requete, HttpResponse.BodyHandlers.ofString());

        assertEquals(200, reponse.statusCode());
        assertTrue(reponse.body().contains("Wave"));
        assertTrue(reponse.body().contains(Formats.montant(15000)));
        assertTrue(reponse.body().contains("PAY-42-20261001"));
        assertTrue(reponse.body().contains("Jean Dupont"));
        assertTrue(reponse.body().contains("aucun paiement réel"));
    }
}
