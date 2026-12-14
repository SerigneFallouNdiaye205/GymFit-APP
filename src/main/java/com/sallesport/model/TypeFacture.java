package com.sallesport.model;

import java.util.Locale;

/** Nature du document émis. */
public enum TypeFacture {

    FACTURE_ABONNEMENT,
    FACTURE_SEANCE,
    AVOIR;

    public boolean estAvoir() {
        return this == AVOIR;
    }

    public static TypeFacture depuis(String valeur) {
        if (valeur == null || valeur.isBlank()) {
            return FACTURE_ABONNEMENT;
        }
        String normalise = valeur.trim().toUpperCase(Locale.ROOT);
        for (TypeFacture type : values()) {
            if (type.name().equals(normalise)) {
                return type;
            }
        }
        return FACTURE_ABONNEMENT;
    }
}
