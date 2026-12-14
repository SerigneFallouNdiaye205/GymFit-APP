package com.sallesport.payment;

import java.util.Locale;

public enum ModePaiement {
    ESPECES("ESPECES", "Espèces", "", "#1f9d68", false, false),
    WAVE("WAVE", "Wave", "/images/payment/wave.png", "#41c5a0", true, true),
    ORANGE_MONEY("ORANGE_MONEY", "Orange Money", "/images/payment/orange-money.png", "#ff7b00", true, true),
    MTN_MOBILE_MONEY("MTN_MOBILE_MONEY", "MTN Mobile Money", "/images/payment/mtn.png", "#f5c542", true, true),
    CARTE_BANCAIRE("CARTE_BANCAIRE", "Carte bancaire", "/images/payment/carte-bancaire.png", "#0b5fff", true, true);

    private final String code;
    private final String libelle;
    private final String logo;
    private final String couleur;
    private final boolean supportQr;
    private final boolean supportRedirection;

    ModePaiement(String code, String libelle, String logo, String couleur,
                 boolean supportQr, boolean supportRedirection) {
        this.code = code;
        this.libelle = libelle;
        this.logo = logo;
        this.couleur = couleur;
        this.supportQr = supportQr;
        this.supportRedirection = supportRedirection;
    }

    public String getCode() {
        return code;
    }

    public String getLibelle() {
        return libelle;
    }

    public String getLogo() {
        return logo;
    }

    public String getCouleur() {
        return couleur;
    }

    public boolean isSupportQr() {
        return supportQr;
    }

    public boolean isSupportRedirection() {
        return supportRedirection;
    }

    public boolean isCash() {
        return this == ESPECES;
    }

    public String getCanalPayDunya() {
        return switch (this) {
            case WAVE -> "wave-senegal";
            case ORANGE_MONEY -> "orange-money-senegal";
            case CARTE_BANCAIRE -> "card";
            case MTN_MOBILE_MONEY, ESPECES -> null;
        };
    }

    public static ModePaiement fromCode(String code) {
        if (code == null || code.isBlank()) {
            return ESPECES;
        }
        String valeur = code.trim().toUpperCase(Locale.ROOT);
        for (ModePaiement mode : values()) {
            if (mode.code.equals(valeur)) {
                return mode;
            }
        }
        return switch (valeur) {
            case "CASH", "CASH_MONEY" -> ESPECES;
            case "MOBILE_MONEY", "MOMO", "MTN", "MTN_MONEY" -> MTN_MOBILE_MONEY;
            case "ORANGE", "ORANGE_MONEY" -> ORANGE_MONEY;
            case "WAVE_MONEY" -> WAVE;
            case "CARD", "CARTE", "CARTE_BANCAIRE" -> CARTE_BANCAIRE;
            default -> ESPECES;
        };
    }
}
