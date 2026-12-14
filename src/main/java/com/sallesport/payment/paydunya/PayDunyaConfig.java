package com.sallesport.payment.paydunya;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Properties;

public final class PayDunyaConfig {

    public static final String URL_SANDBOX = "https://app.paydunya.com/sandbox-api/v1";
    public static final String URL_PRODUCTION = "https://app.paydunya.com/api/v1";

    private static final String FICHIER = "/paydunya.properties";
    private static final Properties FICHIER_PROPRIETES = chargerFichier();

    private final String masterKey;
    private final String privateKey;
    private final String token;
    private final boolean production;
    private final String storeName;
    private final String returnUrl;
    private final String cancelUrl;
    private final String callbackUrl;
    private final String baseUrl;
    private final boolean demo;
    private final String waveChannel;
    private final String orangeMoneyChannel;

    private PayDunyaConfig(String masterKey, String privateKey, String token,
                           boolean production, String storeName, String returnUrl,
                           String cancelUrl, String callbackUrl, String baseUrl,
                           boolean demo, String waveChannel, String orangeMoneyChannel) {
        this.masterKey = nettoyer(masterKey);
        this.privateKey = nettoyer(privateKey);
        this.token = nettoyer(token);
        this.production = production;
        this.storeName = valeurOuDefaut(storeName, "GymFit");
        this.returnUrl = nettoyer(returnUrl);
        this.cancelUrl = nettoyer(cancelUrl);
        this.callbackUrl = nettoyer(callbackUrl);
        this.baseUrl = nettoyer(baseUrl);
        this.demo = demo;
        this.waveChannel = valeurOuDefaut(waveChannel, "wave-senegal");
        this.orangeMoneyChannel = nettoyer(orangeMoneyChannel);
    }

    public static PayDunyaConfig depuisEnvironnement() {
        String mode = lire("mode", "PAYDUNYA_MODE", "test");
        boolean production = "live".equalsIgnoreCase(mode)
                || estVrai(lire("production", "PAYDUNYA_PRODUCTION", "false"));
        return new PayDunyaConfig(
                lire("masterKey", "PAYDUNYA_MASTER_KEY", ""),
                lire("privateKey", "PAYDUNYA_PRIVATE_KEY", ""),
                lire("token", "PAYDUNYA_TOKEN", ""),
                production,
                lire("storeName", "PAYDUNYA_STORE_NAME", "GymFit"),
                lire("returnUrl", "PAYDUNYA_RETURN_URL", ""),
                lire("cancelUrl", "PAYDUNYA_CANCEL_URL", ""),
                lire("callbackUrl", "PAYDUNYA_CALLBACK_URL", ""),
                lire("baseUrl", "PAYDUNYA_BASE_URL", ""),
                estVrai(lire("demo", "PAYDUNYA_DEMO", "false")),
                lire("waveChannel", "PAYDUNYA_WAVE_CHANNEL", "wave-senegal"),
                lire("orangeMoneyChannel", "PAYDUNYA_ORANGE_MONEY_CHANNEL", "orange-money-senegal"));
    }

    public static PayDunyaConfig personnalisee(String masterKey, String privateKey, String token,
                                               boolean production, String storeName,
                                               String returnUrl, String cancelUrl,
                                               String callbackUrl, String baseUrl) {
        return personnalisee(masterKey, privateKey, token, production, storeName,
                returnUrl, cancelUrl, callbackUrl, baseUrl, false);
    }

    public static PayDunyaConfig personnalisee(String masterKey, String privateKey, String token,
                                               boolean production, String storeName,
                                               String returnUrl, String cancelUrl,
                                               String callbackUrl, String baseUrl,
                                               boolean demo) {
        return new PayDunyaConfig(masterKey, privateKey, token, production, storeName,
                returnUrl, cancelUrl, callbackUrl, baseUrl, demo, "wave-senegal", "orange-money-senegal");
    }

    public static PayDunyaConfig personnalisee(String masterKey, String privateKey, String token,
                                               boolean production, String storeName,
                                               String returnUrl, String cancelUrl,
                                               String callbackUrl, String baseUrl,
                                               boolean demo, String waveChannel, String orangeMoneyChannel) {
        return new PayDunyaConfig(masterKey, privateKey, token, production, storeName,
                returnUrl, cancelUrl, callbackUrl, baseUrl, demo, waveChannel, orangeMoneyChannel);
    }

    public boolean estConfigure() {
        return !masterKey.isBlank() && !privateKey.isBlank() && !token.isBlank();
    }

    public String baseUrl() {
        if (!baseUrl.isBlank()) {
            String surcharge = sansSlashFinal(baseUrl);
            if (!surcharge.isBlank()) {
                return surcharge;
            }
        }
        return production ? URL_PRODUCTION : URL_SANDBOX;
    }

    public String mode() {
        return production ? "live" : "test";
    }

    public String masterKey() {
        return masterKey;
    }

    public String privateKey() {
        return privateKey;
    }

    public String token() {
        return token;
    }

    public boolean production() {
        return production;
    }

    public String storeName() {
        return storeName;
    }

    public String returnUrl() {
        return returnUrl;
    }

    public String cancelUrl() {
        return cancelUrl;
    }

    public String callbackUrl() {
        return callbackUrl;
    }

    public boolean demo() {
        return demo;
    }

    public String waveChannel() {
        return waveChannel;
    }

    public String orangeMoneyChannel() {
        return orangeMoneyChannel;
    }

    @Override
    public String toString() {
        return "PayDunyaConfig[mode=" + mode() + ", configure=" + estConfigure()
                + ", demo=" + demo + ", magasin=" + storeName + "]";
    }

    private static String lire(String cle, String variableEnvironnement, String defaut) {
        String propriete = System.getProperty("paydunya." + cle);
        if (!estVide(propriete)) {
            return propriete.trim();
        }
        String environnement = System.getenv(variableEnvironnement);
        if (!estVide(environnement)) {
            return environnement.trim();
        }
        String fichier = FICHIER_PROPRIETES.getProperty("paydunya." + cle);
        if (!estVide(fichier)) {
            return fichier.trim();
        }
        return defaut;
    }

    private static Properties chargerFichier() {
        Properties proprietes = new Properties();
        try (InputStream ressource = PayDunyaConfig.class.getResourceAsStream(FICHIER)) {
            if (ressource != null) {
                proprietes.load(new InputStreamReader(ressource, StandardCharsets.UTF_8));
            }
        } catch (IOException ignore) {
            // Un fichier absent ou illisible laisse simplement l'integration
            // desactivee : ce n'est pas une erreur de demarrage.
        }
        Path externe = Path.of("paydunya.properties");
        if (Files.isRegularFile(externe)) {
            try (InputStream fichier = Files.newInputStream(externe)) {
                proprietes.load(new InputStreamReader(fichier, StandardCharsets.UTF_8));
            } catch (IOException ignore) {
                // Meme raison : les valeurs deja lues restent valables.
            }
        }
        return proprietes;
    }

    private static boolean estVrai(String valeur) {
        String brut = valeur == null ? "" : valeur.trim().toLowerCase(Locale.ROOT);
        return brut.equals("true") || brut.equals("oui") || brut.equals("1") || brut.equals("live");
    }

    private static boolean estVide(String valeur) {
        return valeur == null || valeur.isBlank();
    }

    private static String nettoyer(String valeur) {
        return valeur == null ? "" : valeur.trim();
    }

    private static String valeurOuDefaut(String valeur, String defaut) {
        return estVide(valeur) ? defaut : valeur.trim();
    }

    private static String sansSlashFinal(String url) {
        String net = url.trim();
        while (net.endsWith("/")) {
            net = net.substring(0, net.length() - 1);
        }
        return net;
    }
}
