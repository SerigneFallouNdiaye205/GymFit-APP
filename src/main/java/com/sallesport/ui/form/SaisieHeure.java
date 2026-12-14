package com.sallesport.ui.form;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class SaisieHeure {

    private static final Pattern SAISIE = Pattern.compile("^\\s*(\\d{1,2})\\s*[:hH.]?\\s*(\\d{2})?\\s*$");

    private SaisieHeure() {
    }

    static LocalTime lire(String texte) {
        if (texte == null || texte.isBlank()) {
            return null;
        }
        Matcher m = SAISIE.matcher(texte);
        if (!m.matches()) {
            return null;
        }
        return construire(m.group(1), m.group(2) == null ? "0" : m.group(2));
    }

    private static LocalTime construire(String heures, String minutes) {
        int h = Integer.parseInt(heures);
        int mn = Integer.parseInt(minutes);
        return h > 23 || mn > 59 ? null : LocalTime.of(h, mn);
    }

    static List<LocalTime> creneaux(LocalTime debut, LocalTime fin, int pasMinutes) {
        List<LocalTime> liste = new ArrayList<>();
        for (LocalTime t = debut; !t.isAfter(fin); t = t.plusMinutes(pasMinutes)) {
            liste.add(t);
            if (t.plusMinutes(pasMinutes).isBefore(t)) {
                break;
            }
        }
        return liste;
    }
}
