package com.sallesport.model;

import java.util.Locale;
import java.util.Optional;

public enum Metrique {

    CHARGE("Charge", "kg"),
    DISTANCE("Distance", "km"),
    REPETITIONS("Répétitions", "répétitions"),
    DUREE("Durée", "s"),
    POIDS("Poids", "kg"),
    TOURS("Tours", "tours");

    private final String libelle;
    private final String uniteParDefaut;

    Metrique(String libelle, String uniteParDefaut) {
        this.libelle = libelle;
        this.uniteParDefaut = uniteParDefaut;
    }

    public String libelle() {
        return libelle;
    }

    public String uniteParDefaut() {
        return uniteParDefaut;
    }

    /** @return la métrique connue, sinon vide */
    public static Optional<Metrique> depuis(String code) {
        if (code == null || code.isBlank()) {
            return Optional.empty();
        }
        try {
            return Optional.of(valueOf(code.trim().toUpperCase(Locale.ROOT)));
        } catch (IllegalArgumentException inconnu) {
            return Optional.empty();
        }
    }

    public static String libelleDe(String code) {
        Optional<Metrique> connue = depuis(code);
        if (connue.isPresent()) {
            return connue.get().libelle();
        }
        if (code == null || code.isBlank()) {
            return "Mesure";
        }
        String brut = code.trim().replace('_', ' ').toLowerCase(Locale.ROOT);
        return Character.toUpperCase(brut.charAt(0)) + brut.substring(1);
    }


    public static String uniteLisible(String code, String uniteEnregistree) {
        String unite = uniteEnregistree == null || uniteEnregistree.isBlank()
                ? depuis(code).map(Metrique::uniteParDefaut).orElse("")
                : uniteEnregistree.trim();
        return switch (unite.toLowerCase(Locale.ROOT)) {
            case "rep", "reps", "repetition", "repetitions",
                 "répétition", "répétitions" -> "répétitions";
            default -> unite;
        };
    }
}
