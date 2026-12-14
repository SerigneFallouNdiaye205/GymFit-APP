package com.sallesport.shared.enums;

public enum SourcePerformance {

    COACH("Coach"),
    MEMBRE("Membre");

    private final String libelle;

    SourcePerformance(String libelle) {
        this.libelle = libelle;
    }

    public String libelle() {
        return libelle;
    }
}
