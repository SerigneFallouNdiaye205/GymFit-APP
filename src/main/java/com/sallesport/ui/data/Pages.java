package com.sallesport.ui.data;

import java.util.ArrayList;
import java.util.List;

public final class Pages {

    public static final int ELLIPSE = -1;

    private Pages() {}

    public static int nombreDePages(int total, int taillePage) {
        if (total <= 0 || taillePage <= 0) {
            return 1;
        }
        return (total + taillePage - 1) / taillePage;
    }

    public static List<Integer> visibles(int courante, int nombre) {
        List<Integer> pages = new ArrayList<>();
        if (nombre <= 7) {
            for (int i = 0; i < nombre; i++) {
                pages.add(i);
            }
            return pages;
        }
        int derniere = nombre - 1;
        if (courante <= 3) {
            for (int i = 0; i <= 4; i++) {
                pages.add(i);
            }
            pages.add(ELLIPSE);
            pages.add(derniere);
        } else if (courante >= derniere - 3) {
            pages.add(0);
            pages.add(ELLIPSE);
            for (int i = derniere - 4; i <= derniere; i++) {
                pages.add(i);
            }
        } else {
            pages.add(0);
            pages.add(ELLIPSE);
            pages.add(courante - 1);
            pages.add(courante);
            pages.add(courante + 1);
            pages.add(ELLIPSE);
            pages.add(derniere);
        }
        return pages;
    }

    public static String resume(int courante, int taillePage, int total) {
        if (total <= 0) {
            return "0 résultat";
        }
        int debut = courante * taillePage + 1;
        int fin = Math.min(total, debut + taillePage - 1);
        return debut + "–" + fin + " sur " + total;
    }
}
