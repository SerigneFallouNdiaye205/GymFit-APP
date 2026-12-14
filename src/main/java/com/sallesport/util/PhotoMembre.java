package com.sallesport.util;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Set;

public final class PhotoMembre {

    public static final long TAILLE_MAX_OCTETS = 5L * 1024 * 1024;
    private static final Set<String> EXTENSIONS = Set.of("jpg", "jpeg", "png");
    private static final String DOSSIER = "photos";

    private PhotoMembre() {
    }

    public static String refus(File fichier) {
        if (fichier == null || !fichier.isFile()) {
            return "Ce fichier est introuvable. Choisissez une autre image.";
        }
        String extension = extension(fichier);
        if (!EXTENSIONS.contains(extension)) {
            return "Ce format n'est pas pris en charge. Convertissez l'image en JPG ou PNG.";
        }
        long poids = fichier.length();
        if (poids > TAILLE_MAX_OCTETS) {
            return "Cette image pèse " + poids(poids) + ". Le maximum est de 5 Mo : "
                    + "réduisez sa taille puis réessayez.";
        }
        return null;
    }

    public static String enregistrer(File source) throws IOException {
        Path dossier = Path.of(DOSSIER);
        // Hors de portee si le programme n'est pas lance depuis la racine :
        // on le dit plutot que d'ecrire un fichier que personne ne lira.
        if (!Files.isDirectory(dossier) && !dossier.toFile().mkdirs()) {
            throw new IOException("Dossier « " + DOSSIER + " » introuvable et impossible à créer.");
        }
        String nom = nomUnique(extension(source));
        Files.copy(source.toPath(), dossier.resolve(nom), StandardCopyOption.REPLACE_EXISTING);
        return DOSSIER + "/" + nom;
    }

    public static void retirer(String chemin) {
        if (chemin == null || chemin.isBlank() || !chemin.startsWith(DOSSIER + "/")) {
            return;
        }
        try {
            Files.deleteIfExists(Path.of(chemin));
        } catch (IOException e) {
            System.err.println("Photo orpheline non supprimee (" + chemin + ") : " + e.getMessage());
        }
    }

    private static String nomUnique(String extension) {
        return "IMG-" + System.currentTimeMillis() + "-" + java.util.UUID.randomUUID().toString().substring(0, 8)
                + "." + extension;
    }

    private static String extension(File fichier) {
        String nom = fichier.getName().toLowerCase(Locale.ROOT);
        int point = nom.lastIndexOf('.');
        return point < 0 ? "" : nom.substring(point + 1);
    }

    private static String poids(long octets) {

        double mo = Math.ceil(octets * 10.0 / (1024.0 * 1024.0)) / 10.0;
        String texte = String.format(Locale.FRANCE, "%.1f", mo);

        if (texte.endsWith(",0")) {
            texte = texte.substring(0, texte.length() - 2);
        }
        return texte + " Mo";
    }
}
