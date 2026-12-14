package com.sallesport.ui.form;

import java.time.LocalDate;
import java.time.Period;
import java.util.regex.Pattern;

import com.sallesport.ui.format.Formats;

public final class Regles {

    private static final Pattern EMAIL =
            Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]{2,}$");

    private Regles() {
    }

    public static String premiere(String... erreurs) {
        for (String erreur : erreurs) {
            if (erreur != null) {
                return erreur;
            }
        }
        return null;
    }

    public static String requis(String valeur, String message) {
        return valeur == null || valeur.isBlank() ? message : null;
    }

    public static String requis(Object valeur, String message) {
        if (valeur instanceof String s) {
            return requis(s, message);
        }
        return valeur == null ? message : null;
    }

    public static String longueurMax(String valeur, int max) {
        if (valeur == null || valeur.length() <= max) {
            return null;
        }
        return max + " caractères maximum (actuellement " + valeur.length() + ").";
    }

    public static String email(String valeur) {
        if (valeur == null || valeur.isBlank()) {
            return null;
        }
        return EMAIL.matcher(valeur.trim()).matches()
                ? null
                : "Adresse e-mail incomplète. Exemple : nom@domaine.sn";
    }

    public static String telephone(String valeur) {
        if (valeur == null || valeur.isBlank()) {
            return null;
        }
        String chiffres = chiffresTelephone(valeur);
        if (chiffres == null) {
            return "Utilisez uniquement des chiffres, par exemple 77 123 45 67.";
        }
        if (chiffres.length() != 9) {
            return "Le numéro doit contenir 9 chiffres (" + chiffres.length()
                    + " saisi" + (chiffres.length() > 1 ? "s" : "") + "), par exemple 77 123 45 67.";
        }
        if (chiffres.charAt(0) != '7' && chiffres.charAt(0) != '3') {
            return "Un numéro sénégalais commence par 7 (mobile) ou 3 (fixe).";
        }
        return null;
    }

    public static String chiffresTelephone(String valeur) {
        String brut = valeur.trim();
        if (!brut.matches("[+0-9 .\\-()]+")) {
            return null;
        }
        String chiffres = brut.replaceAll("\\D", "");
        if (brut.startsWith("+221") || chiffres.startsWith("00221")) {
            chiffres = chiffres.substring(chiffres.indexOf("221") + 3);
        }
        return chiffres;
    }

    public static String normaliserTelephone(String valeur) {
        if (valeur == null || valeur.isBlank()) {
            return valeur;
        }
        String chiffres = chiffresTelephone(valeur);
        if (chiffres == null || chiffres.length() != 9) {
            return valeur.trim();
        }
        return chiffres.substring(0, 2) + " " + chiffres.substring(2, 5) + " "
                + chiffres.substring(5, 7) + " " + chiffres.substring(7);
    }

    public static String dateNaissance(LocalDate date, LocalDate aujourdHui) {
        if (date == null) {
            return null;
        }
        if (date.isAfter(aujourdHui)) {
            return "La date de naissance ne peut pas être dans le futur.";
        }
        int age = Period.between(date, aujourdHui).getYears();
        if (age > 110) {
            return "Vérifiez l'année : cette date indique plus de 110 ans.";
        }
        if (age < 5) {
            return "Vérifiez l'année : cette date indique moins de 5 ans.";
        }
        return null;
    }

    public static String montant(Long valeur, long minimum, long maximum) {
        if (valeur == null) {
            return null;
        }
        if (valeur < minimum) {
            return "Le montant doit être d'au moins " + Formats.montant(minimum) + ".";
        }
        if (valeur > maximum) {
            return "Le montant ne peut pas dépasser " + Formats.montant(maximum) + ".";
        }
        return null;
    }

    public static String entreBornes(Integer valeur, int min, int max) {
        if (valeur == null) {
            return null;
        }
        if (valeur < min || valeur > max) {
            return "Saisissez une valeur entre " + min + " et " + max + ".";
        }
        return null;
    }
}
