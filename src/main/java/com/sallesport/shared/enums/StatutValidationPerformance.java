package com.sallesport.shared.enums;

public enum StatutValidationPerformance {

    EN_ATTENTE("En attente de validation"),
    VALIDE("Validée"),
    REFUSEE("Refusée");

    private final String libelle;

    StatutValidationPerformance(String libelle) {
        this.libelle = libelle;
    }

    public String libelle() {
        return libelle;
    }

    public boolean estOfficielle() {
        return this == VALIDE;
    }
}
