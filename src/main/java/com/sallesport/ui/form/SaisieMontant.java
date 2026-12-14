package com.sallesport.ui.form;

import com.sallesport.ui.format.Formats;


final class SaisieMontant {

    static final char SEPARATEUR = ' ';
    static final int CHIFFRES_MAX = 12;

    record Resultat(String texte, int curseur) { }

    private SaisieMontant() {}

    static Resultat reformater(String texte, int curseur) {
        String chiffres = texte.replaceAll("\\D", "");
        int chiffresAvantCurseur = compterChiffres(texte, Math.min(curseur, texte.length()));

        // Zeros de tete : "007" -> "7". Le curseur recule d'autant.
        int zeros = 0;
        while (zeros < chiffres.length() - 1 && chiffres.charAt(zeros) == '0') {
            zeros++;
        }
        chiffres = chiffres.substring(zeros);
        chiffresAvantCurseur = Math.max(0, chiffresAvantCurseur - zeros);

        if (chiffres.length() > CHIFFRES_MAX) {
            return null;
        }
        String formate = Formats.grouper(chiffres, SEPARATEUR);
        return new Resultat(formate, positionApres(formate, chiffresAvantCurseur));
    }

    static int positionApres(String formate, int chiffres) {
        if (chiffres <= 0) {
            return 0;
        }
        int vus = 0;
        for (int i = 0; i < formate.length(); i++) {
            if (Character.isDigit(formate.charAt(i)) && ++vus == chiffres) {
                return i + 1;
            }
        }
        return formate.length();
    }

    static Long valeur(String texte) {
        if (texte == null) {
            return null;
        }
        String chiffres = texte.replaceAll("\\D", "");
        return chiffres.isEmpty() ? null : Long.parseLong(chiffres);
    }

    private static int compterChiffres(String texte, int fin) {
        int n = 0;
        for (int i = 0; i < fin; i++) {
            if (Character.isDigit(texte.charAt(i))) {
                n++;
            }
        }
        return n;
    }
}
