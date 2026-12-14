package com.sallesport.ui.format;

import java.text.Normalizer;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Locale;

public final class Formats {

    public static final Locale FR = Locale.FRANCE;
    public static final char ESPACE_INSECABLE = ' ';
    public static final String DEVISE = "FCFA";

    public static final DateTimeFormatter DATE_COURTE = DateTimeFormatter.ofPattern("dd/MM/yyyy", FR);
    public static final DateTimeFormatter DATE_LONGUE = DateTimeFormatter.ofPattern("d MMM yyyy", FR);
    public static final DateTimeFormatter JOUR_MOIS = DateTimeFormatter.ofPattern("d MMM", FR);
    public static final DateTimeFormatter HEURE = DateTimeFormatter.ofPattern("HH:mm", FR);

    public static final String VIDE = "—";

    private Formats() {}

    public static String grouper(String chiffres, char separateur) {
        if (chiffres == null || chiffres.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder(chiffres.length() + chiffres.length() / 3);
        int tete = chiffres.length() % 3;
        for (int i = 0; i < chiffres.length(); i++) {
            if (i > 0 && (i - tete) % 3 == 0) {
                sb.append(separateur);
            }
            sb.append(chiffres.charAt(i));
        }
        return sb.toString();
    }


    public static String nombre(long valeur) {
        String signe = valeur < 0 ? "-" : "";
        return signe + grouper(Long.toString(Math.abs(valeur)), ESPACE_INSECABLE);
    }

    public static String montant(double valeur) {
        return nombre(Math.round(valeur)) + ESPACE_INSECABLE + DEVISE;
    }

    public static String date(LocalDate date) {
        return date == null ? VIDE : DATE_LONGUE.format(date);
    }

    public static String dateCourte(LocalDate date) {
        return date == null ? VIDE : DATE_COURTE.format(date);
    }

    public static String dateRelative(LocalDateTime quand, LocalDateTime maintenant) {
        if (quand == null) {
            return VIDE;
        }
        long jours = ChronoUnit.DAYS.between(quand.toLocalDate(), maintenant.toLocalDate());
        String heure = HEURE.format(quand);
        if (jours == 0) {
            return "Aujourd'hui, " + heure;
        }
        if (jours == 1) {
            return "Hier, " + heure;
        }
        return DATE_LONGUE.format(quand.toLocalDate());
    }

    public static String echeance(LocalDate fin, LocalDate aujourdHui) {
        if (fin == null) {
            return VIDE;
        }
        long jours = ChronoUnit.DAYS.between(aujourdHui, fin);
        if (jours < 0) {
            long retard = -jours;
            return "Expiré depuis " + retard + (retard > 1 ? " jours" : " jour");
        }
        if (jours == 0) {
            return "Expire aujourd'hui";
        }
        if (jours == 1) {
            return "Expire demain";
        }
        if (jours <= 30) {
            return "Expire dans " + jours + " jours";
        }
        return "Jusqu'au " + DATE_LONGUE.format(fin);
    }

    public static String initiales(String nomComplet) {
        if (nomComplet == null || nomComplet.isBlank()) {
            return "?";
        }
        StringBuilder lettres = new StringBuilder(2);
        for (String mot : nomComplet.trim().split("\\s+")) {
            if (!mot.isEmpty() && lettres.length() < 2) {
                lettres.appendCodePoint(Character.toUpperCase(mot.codePointAt(0)));
            }
        }
        return lettres.toString();
    }

    public static String nomComplet(String prenom, String nom) {
        String p = prenom == null ? "" : prenom.trim();
        String n = nom == null ? "" : nom.trim();
        return (p + " " + n).trim();
    }

    public static String modePaiement(String code) {
        if (code == null || code.isBlank()) {
            return VIDE;
        }
        return switch (code.trim().toUpperCase(Locale.ROOT)) {
            case "ESPECES", "CASH", "CASH_MONEY" -> "Espèces";
            case "WAVE", "WAVE_MONEY" -> "Wave";
            case "ORANGE_MONEY", "ORANGE" -> "Orange Money";
            case "MTN_MOBILE_MONEY", "MTN", "MTN_MONEY" -> "MTN Mobile Money";
            case "CARTE_BANCAIRE", "CARTE", "CARD" -> "Carte bancaire";
            case "VIREMENT" -> "Virement";
            default -> capitaliser(code.replace('_', ' '));
        };
    }

    public static String capitaliser(String texte) {
        if (texte == null || texte.isBlank()) {
            return VIDE;
        }
        String t = texte.trim().toLowerCase(FR);
        return Character.toUpperCase(t.charAt(0)) + t.substring(1);
    }

    public static String pourRecherche(String texte) {
        if (texte == null) {
            return "";
        }
        String decompose = Normalizer.normalize(texte, Normalizer.Form.NFD);
        return decompose.replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT).trim();
    }

    public static boolean correspond(String texte, String requete) {
        String cible = pourRecherche(texte);
        for (String mot : pourRecherche(requete).split("\\s+")) {
            if (!mot.isEmpty() && !cible.contains(mot)) {
                return false;
            }
        }
        return true;
    }
}
