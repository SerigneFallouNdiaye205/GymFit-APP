package com.sallesport.security;

import at.favre.lib.crypto.bcrypt.BCrypt;
import com.sallesport.exception.ValidationException;

public final class PasswordService {

    private static final int COUT_BCRYPT = 12;

    private static final int LONGUEUR_MINIMALE = 8;

    private static final String CONDENSAT_SANS_COMPTE = hacher(
            "mot-de-passe-sans-compte-associe"
    );

    private PasswordService() {}

    public static String hacher(String motDePasseClair) {
        if (motDePasseClair == null || motDePasseClair.isEmpty()) {
            throw new ValidationException("Le mot de passe est obligatoire.");
        }
        return BCrypt.withDefaults()
                .hashToString(COUT_BCRYPT, motDePasseClair.toCharArray());
    }

    public static boolean verifier(String motDePasseClair, String condensat) {
        if (motDePasseClair == null || condensat == null || condensat.isBlank()) {
            return false;
        }
        BCrypt.Result resultat = BCrypt.verifyer()
                .verify(motDePasseClair.toCharArray(), condensat);
        return resultat.verified;
    }

    public static void exigerRobustesse(String motDePasse) {
        if (motDePasse == null || motDePasse.isBlank()) {
            throw new ValidationException("Le mot de passe est obligatoire.");
        }
        if (motDePasse.length() < LONGUEUR_MINIMALE) {
            throw new ValidationException(
                    "Le mot de passe doit contenir au moins "
                            + LONGUEUR_MINIMALE + " caracteres."
            );
        }
        if (motDePasse.chars().noneMatch(Character::isDigit)) {
            throw new ValidationException(
                    "Le mot de passe doit contenir au moins un chiffre."
            );
        }
    }

    public static boolean verifierSansCompteAssocie(String motDePasseClair) {
        return verifier(
                motDePasseClair == null ? "" : motDePasseClair,
                CONDENSAT_SANS_COMPTE
        );
    }
}
