package com.sallesport.config;

import java.util.LinkedHashMap;
import java.util.Map;

import com.sallesport.dao.ParametreDAO;

public final class ParametresPlateforme {

    // identite de la salle
    public static final String SALLE_NOM = "salle.nom";
    public static final String SALLE_ADRESSE = "salle.adresse";
    public static final String SALLE_TELEPHONE = "salle.telephone";
    public static final String SALLE_EMAIL = "salle.email";
    public static final String SALLE_DEVISE = "salle.devise";
    public static final String SALLE_SLOGAN = "salle.slogan";

    // securite
    public static final String SECURITE_SESSION_MINUTES = "securite.session_minutes";
    public static final String SECURITE_MDP_LONGUEUR_MIN = "securite.mdp_longueur_min";
    public static final String SECURITE_TENTATIVES_MAX = "securite.tentatives_max";
    public static final String SECURITE_SUSPENDRE_AUTO = "securite.suspendre_auto";

    // apparence
    public static final String APPARENCE_THEME = "apparence.theme";
    public static final String APPARENCE_DENSITE = "apparence.densite";

    // maintenance
    public static final String MAINTENANCE_ALERTES_JOURS = "maintenance.alertes_jours";

    // pointage
    public static final String PRESENCE_FENETRE_DOUBLON = "presences.fenetre_doublon_minutes";

    private static final Map<String, String> DEFAUTS = new LinkedHashMap<>();

    static {
        DEFAUTS.put(SALLE_NOM, "GymFit");
        DEFAUTS.put(SALLE_ADRESSE, "");
        DEFAUTS.put(SALLE_TELEPHONE, "");
        DEFAUTS.put(SALLE_EMAIL, "");
        DEFAUTS.put(SALLE_DEVISE, "FCFA");
        DEFAUTS.put(SALLE_SLOGAN, "PLUS FORT CHAQUE JOUR");
        DEFAUTS.put(SECURITE_SESSION_MINUTES, "30");
        DEFAUTS.put(SECURITE_MDP_LONGUEUR_MIN, "8");
        DEFAUTS.put(SECURITE_TENTATIVES_MAX, "5");
        DEFAUTS.put(SECURITE_SUSPENDRE_AUTO, "false");
        DEFAUTS.put(APPARENCE_THEME, "clair");
        DEFAUTS.put(APPARENCE_DENSITE, "confort");
        DEFAUTS.put(MAINTENANCE_ALERTES_JOURS, "7");
        DEFAUTS.put(PRESENCE_FENETRE_DOUBLON, "5");
    }

    private final ParametreDAO dao = new ParametreDAO();

    public ParametresPlateforme() {}

    public Map<String, String> toutes() {
        Map<String, String> effectives = new LinkedHashMap<>(DEFAUTS);
        effectives.putAll(dao.listerTout());
        return effectives;
    }

    public String lire(String cle) {
        String defaut = DEFAUTS.getOrDefault(cle, "");
        String valeur = dao.lire(cle, defaut);
        return valeur == null ? defaut : valeur;
    }

    public int lireEntier(String cle) {
        String brut = lire(cle);
        try {
            return Integer.parseInt(brut.trim());
        } catch (NumberFormatException e) {
            return Integer.parseInt(DEFAUTS.getOrDefault(cle, "0"));
        }
    }

    public boolean lireBooleen(String cle) {
        String brut = lire(cle).trim().toLowerCase(java.util.Locale.ROOT);
        return brut.equals("true") || brut.equals("oui") || brut.equals("1");
    }

    public String nomSalle() {
        return lire(SALLE_NOM);
    }

    public String devise() {
        return lire(SALLE_DEVISE);
    }

    public int seuilAlerteJours() {
        return lireEntier(MAINTENANCE_ALERTES_JOURS);
    }

    public void enregistrer(Map<String, String> valeurs) {
        Map<String, String> valides = new LinkedHashMap<>();
        for (Map.Entry<String, String> entree : valeurs.entrySet()) {
            if (DEFAUTS.containsKey(entree.getKey())) {
                valides.put(entree.getKey(), entree.getValue());
            }
        }
        dao.enregistrer(valides);
    }

    public static Map<String, String> defauts() {
        return new LinkedHashMap<>(DEFAUTS);
    }
}
