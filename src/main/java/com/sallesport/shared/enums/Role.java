package com.sallesport.shared.enums;

public enum Role {

    ADMINISTRATEUR("Administrateur"),
    RECEPTIONNISTE("Receptionniste"),
    COACH("Coach"),
    MEMBRE("Membre");

    private final String libelle;

    Role(String libelle) {
        this.libelle = libelle;
    }

    public String getLibelle() {
        return libelle;
    }

    public static Role depuisCode(String code) {
        if (code == null) {
            return null;
        }
        String normalise = code.trim().toUpperCase();
        if ("ADMIN".equals(normalise)) {
            return ADMINISTRATEUR;
        }
        for (Role role : values()) {
            if (role.name().equals(normalise)) {
                return role;
            }
        }
        return null;
    }
}
