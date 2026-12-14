package com.sallesport.model;

import java.util.Locale;

/** États possibles d'une facture. Seul le statut peut évoluer après émission. */
public enum StatutFacture {

    EN_ATTENTE("En attente"),
    PAYEE("Payé"),
    ANNULEE("Annulée");

    private final String libelle;

    StatutFacture(String libelle) {
        this.libelle = libelle;
    }

    public String getLibelle() {
        return libelle;
    }

    public boolean estPayee() {
        return this == PAYEE;
    }

    public boolean estAnnulee() {
        return this == ANNULEE;
    }

    public boolean estEnAttente() {
        return this == EN_ATTENTE;
    }

    public static StatutFacture depuis(String valeur) {
        if (valeur == null || valeur.isBlank()) {
            return EN_ATTENTE;
        }
        String normalise = valeur.trim().toUpperCase(Locale.ROOT);
        for (StatutFacture statut : values()) {
            if (statut.name().equals(normalise)) {
                return statut;
            }
        }
        return EN_ATTENTE;
    }
}
