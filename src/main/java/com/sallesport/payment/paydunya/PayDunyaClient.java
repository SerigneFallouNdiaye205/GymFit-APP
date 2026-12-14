package com.sallesport.payment.paydunya;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Locale;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sallesport.model.Membre;
import com.sallesport.model.Paiement;
import com.sallesport.payment.ModePaiement;
import com.sallesport.ui.format.Formats;

public final class PayDunyaClient {

    private final PayDunyaConfig config;
    private final HttpClient http;
    private final com.google.gson.Gson gson = new com.google.gson.Gson();

    public PayDunyaClient(PayDunyaConfig config) {
        this(config, HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build());
    }

    PayDunyaClient(PayDunyaConfig config, HttpClient http) {
        this.config = config;
        this.http = http;
    }

    public record Facture(String token, String url) { }

    public record Statut(String statut, String token, long montant, String reference,
                         String messageEchec, String recuUrl) {

        public boolean estPaye() {
            return "COMPLETED".equalsIgnoreCase(statut);
        }

        public boolean estEnAttente() {
            return "PENDING".equalsIgnoreCase(statut);
        }

        public boolean estAnnule() {
            return "CANCELLED".equalsIgnoreCase(statut)
                    || "CANCELED".equalsIgnoreCase(statut)
                    || "FAILED".equalsIgnoreCase(statut);
        }
    }

    public Facture creerFacture(Paiement paiement, Membre membre, ModePaiement mode)
            throws PayDunyaException {
        if (!config.estConfigure()) {
            throw new PayDunyaException(
                    "PayDunya n'est pas configuré. Renseignez les clés API dans paydunya.properties.");
        }
        if (paiement == null || paiement.getMontant() <= 0) {
            throw new PayDunyaException("Le montant du paiement doit être supérieur à zéro.");
        }

        JsonObject facture = new JsonObject();
        facture.addProperty("total_amount", Math.round(paiement.getMontant()));
        facture.addProperty("description", description(paiement, membre));

        if (membre != null) {
            JsonObject client = new JsonObject();
            String nom = Formats.nomComplet(membre.getPrenom(), membre.getNom());
            if (!nom.isBlank()) {
                client.addProperty("name", nom);
            }
            if (membre.getEmail() != null && !membre.getEmail().isBlank()) {
                client.addProperty("email", membre.getEmail().trim());
            }
            if (membre.getTelephone() != null && !membre.getTelephone().isBlank()) {
                client.addProperty("phone", membre.getTelephone().trim());
            }
            if (client.size() > 0) {
                facture.add("customer", client);
            }
        }

        String canal = mode == null ? null : mode.getCanalPayDunya();
        if (canal != null && !canal.isBlank()) {
            JsonArray canaux = new JsonArray();
            canaux.add(canal);
            facture.add("channels", canaux);
        }

        JsonObject magasin = new JsonObject();
        magasin.addProperty("name", config.storeName());

        JsonObject donnees = new JsonObject();
        String reference = paiement.getReference() == null ? "" : paiement.getReference().trim();
        donnees.addProperty("reference", reference.isBlank() ? "PAY-UNKNOWN" : reference);
        donnees.addProperty("membre_id", paiement.getMembreId());
        if (paiement.getAbonnementId() > 0) {
            donnees.addProperty("abonnement_id", paiement.getAbonnementId());
        }

        JsonObject actions = new JsonObject();
        ajouterAction(actions, "return_url", config.returnUrl());
        ajouterAction(actions, "cancel_url", config.cancelUrl());
        ajouterAction(actions, "callback_url", config.callbackUrl());

        JsonObject racine = new JsonObject();
        racine.add("invoice", facture);
        racine.add("store", magasin);
        racine.add("custom_data", donnees);
        if (actions.size() > 0) {
            racine.add("actions", actions);
        }

        HttpResponse<String> reponse = poster("/checkout-invoice/create", gson.toJson(racine));
        JsonObject json = lireJson(reponse);
        verifierCode(json);

        String token = texte(json, "token");
        String url = texte(json, "response_text");
        if (token.isBlank() || url.isBlank()) {
            throw new PayDunyaException("PayDunya a répondu sans lien de paiement exploitable.");
        }
        return new Facture(token, url);
    }

    public Statut confirmer(String token) throws PayDunyaException {
        if (!config.estConfigure()) {
            throw new PayDunyaException(
                    "PayDunya n'est pas configuré. Renseignez les clés API dans paydunya.properties.");
        }
        if (token == null || token.isBlank()) {
            throw new PayDunyaException("Le token de la facture est absent.");
        }

        String chemin = "/checkout-invoice/confirm/"
                + URLEncoder.encode(token.trim(), StandardCharsets.UTF_8);
        HttpResponse<String> reponse = get(chemin);
        JsonObject json = lireJson(reponse);
        verifierCode(json);

        String statut = texte(json, "status");
        if (statut.isBlank() || "COMPLETED".equalsIgnoreCase(statut)
                || !texte(json, "hash").isBlank()) {
            verifierHash(json);
        }
        if (statut.isBlank()) {
            throw new PayDunyaException("PayDunya n'a pas renvoyé le statut de la facture.");
        }

        JsonObject facture = json.has("invoice") && json.get("invoice").isJsonObject()
                ? json.getAsJsonObject("invoice") : new JsonObject();
        JsonObject donnees = json.has("custom_data") && json.get("custom_data").isJsonObject()
                ? json.getAsJsonObject("custom_data") : new JsonObject();

        return new Statut(
                statut.toUpperCase(Locale.ROOT),
                token,
                nombre(facture, "total_amount"),
                texte(donnees, "reference"),
                texte(json, "fail_reason"),
                texte(json, "receipt_url"));
    }

    public Statut confirmerPour(Paiement paiement) throws PayDunyaException {
        if (paiement == null) {
            throw new PayDunyaException("Le paiement à confirmer est absent.");
        }
        Statut statut = confirmer(paiement.getTokenPaydunya());
        if (statut.estPaye()) {
            if (statut.montant() != Math.round(paiement.getMontant())) {
                throw new PayDunyaException("Le montant confirmé par PayDunya ne correspond pas au paiement.");
            }
            String reference = paiement.getReference();
            if (reference != null && !reference.isBlank()
                    && !reference.trim().equals(statut.reference())) {
                throw new PayDunyaException("La référence confirmée par PayDunya ne correspond pas au paiement.");
            }
        }
        return statut;
    }

    private HttpResponse<String> poster(String chemin, String corps) throws PayDunyaException {
        HttpRequest requete = requete(chemin)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(corps, StandardCharsets.UTF_8))
                .build();
        return envoyer(requete);
    }

    private HttpResponse<String> get(String chemin) throws PayDunyaException {
        HttpRequest requete = requete(chemin).GET().build();
        HttpResponse<String> reponse = envoyer(requete);
        if (reponse.statusCode() >= 500) {
            reponse = envoyer(requete);
        }
        return reponse;
    }

    private HttpRequest.Builder requete(String chemin) {
        return HttpRequest.newBuilder()
                .uri(URI.create(config.baseUrl() + chemin))
                .timeout(Duration.ofSeconds(25))
                .header("Accept", "application/json")
                .header("PAYDUNYA-MASTER-KEY", config.masterKey())
                .header("PAYDUNYA-PRIVATE-KEY", config.privateKey())
                .header("PAYDUNYA-TOKEN", config.token());
    }

    private HttpResponse<String> envoyer(HttpRequest requete) throws PayDunyaException {
        try {
            return http.send(requete, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new PayDunyaException(
                    "Impossible de joindre PayDunya. Vérifiez la connexion Internet puis réessayez.", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new PayDunyaException("La vérification PayDunya a été interrompue.", e);
        }
    }

    private JsonObject lireJson(HttpResponse<String> reponse) throws PayDunyaException {
        String corps = reponse.body() == null ? "" : reponse.body().trim();
        if (reponse.statusCode() < 200 || reponse.statusCode() >= 300) {
            throw new PayDunyaException("PayDunya a répondu HTTP " + reponse.statusCode()
                    + (corps.isBlank() ? "." : " : " + extrait(corps)));
        }
        try {
            JsonElement element = JsonParser.parseString(corps);
            if (!element.isJsonObject()) {
                throw new PayDunyaException("La réponse PayDunya n'est pas un objet JSON.");
            }
            return element.getAsJsonObject();
        } catch (RuntimeException e) {
            throw new PayDunyaException("La réponse PayDunya est illisible.", e);
        }
    }

    private void verifierCode(JsonObject json) throws PayDunyaException {
        String code = texte(json, "response_code");
        if (!"00".equals(code)) {
            String message = texte(json, "response_text");
            if (message.isBlank()) {
                message = "PayDunya a refusé la requête (code " + code + ").";
            }
            throw new PayDunyaException(message);
        }
    }

    private void verifierHash(JsonObject json) throws PayDunyaException {
        String hash = texte(json, "hash");
        if (hash.isBlank()) {
            throw new PayDunyaException(
                    "La réponse PayDunya ne contient pas de hash (signature d'authentification).");
        }
        if (!sha512(config.masterKey()).equalsIgnoreCase(hash)) {
            throw new PayDunyaException(
                    "La réponse PayDunya n'a pas pu être authentifiée. Vérifiez la clé master.");
        }
    }

    private static void ajouterAction(JsonObject actions, String cle, String valeur) {
        if (valeur != null && !valeur.isBlank()) {
            actions.addProperty(cle, valeur.trim());
        }
    }

    private static String description(Paiement paiement, Membre membre) {
        StringBuilder texte = new StringBuilder("Abonnement GymFit");
        if (membre != null) {
            String nom = Formats.nomComplet(membre.getPrenom(), membre.getNom());
            if (!nom.isBlank()) {
                texte.append(" - ").append(nom);
            }
        }
        if (paiement.getReference() != null && !paiement.getReference().isBlank()) {
            texte.append(" - ").append(paiement.getReference().trim());
        }
        return texte.toString();
    }

    private static String texte(JsonObject objet, String cle) {
        if (objet == null || !objet.has(cle) || objet.get(cle).isJsonNull()) {
            return "";
        }
        try {
            return objet.get(cle).getAsString().trim();
        } catch (RuntimeException e) {
            return "";
        }
    }

    private static long nombre(JsonObject objet, String cle) {
        if (objet == null || !objet.has(cle) || objet.get(cle).isJsonNull()) {
            return 0;
        }
        try {
            return Math.round(objet.get(cle).getAsDouble());
        } catch (RuntimeException e) {
            return 0;
        }
    }

    private static String extrait(String corps) {
        String net = corps.replaceAll("\\s+", " ").trim();
        return net.length() <= 180 ? net : net.substring(0, 180) + "…";
    }

    private static String sha512(String valeur) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-512");
            return HexFormat.of().formatHex(digest.digest(valeur.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-512 indisponible sur cette JVM.", e);
        }
    }
}
