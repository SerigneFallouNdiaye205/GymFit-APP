package com.sallesport.config;


public final class DatabaseConfig {

    private static final String DEFAUT_URL =
            "jdbc:mysql://localhost:3307/gestion_salle_sport_2"
            + "?useSSL=false"
            + "&serverTimezone=UTC"
            + "&useUnicode=true"
            + "&characterEncoding=UTF-8";

    private static String url;
    private static String utilisateur;
    private static String motDePasse;

    private DatabaseConfig() {}

    public static void initialiser() {
        url = lire("SALLESPORT_DB_URL", DEFAUT_URL);
        utilisateur = lire("SALLESPORT_DB_USER", "root");
        motDePasse = lire("SALLESPORT_DB_PASSWORD", "");
    }

    private static String lire(String nom, String defaut) {
        String valeur = System.getenv(nom);
        return valeur == null || valeur.isBlank() ? defaut : valeur;
    }

    public static String getUrl() {
        if (url == null) {
            initialiser();
        }
        return url;
    }

    public static String getUtilisateur() {
        if (utilisateur == null) {
            initialiser();
        }
        return utilisateur;
    }

    public static String getMotDePasse() {
        if (motDePasse == null) {
            initialiser();
        }
        return motDePasse;
    }
}
