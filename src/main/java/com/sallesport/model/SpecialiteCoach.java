package com.sallesport.model;

public enum SpecialiteCoach {

    MUSCULATION("Musculation"),
    CARDIO("Cardio"),
    FITNESS("Fitness"),
    YOGA("Yoga");

    private final String libelle;

    SpecialiteCoach(String libelle) {
        this.libelle = libelle;
    }

    public String libelle() {
        return libelle;
    }
}
