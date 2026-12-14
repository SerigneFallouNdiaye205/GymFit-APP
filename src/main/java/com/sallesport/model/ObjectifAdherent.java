package com.sallesport.model;

/**
 * Objectif principal déclaré par l'adhérent (profil), distinct des objectifs
 * de suivi sportif stockés dans la table {@code objectifs}.
 */
public enum ObjectifAdherent {

    PRISE_DE_MASSE("Prise de masse"),
    PERTE_DE_POIDS("Perte de poids"),
    REMISE_EN_FORME("Remise en forme"),
    ENDURANCE("Endurance"),
    TONIFICATION("Tonification");

    private final String libelle;

    ObjectifAdherent(String libelle) {
        this.libelle = libelle;
    }

    public String getLibelle() {
        return libelle;
    }

    /** Parse tolérant : accepte le nom enum ou le libellé affiché. */
    public static ObjectifAdherent depuis(String valeur) {
        if (valeur == null || valeur.isBlank()) {
            return null;
        }
        String v = valeur.trim();
        for (ObjectifAdherent o : values()) {
            if (o.name().equalsIgnoreCase(v) || o.libelle.equalsIgnoreCase(v)) {
                return o;
            }
        }
        return null;
    }

    public static String libelle(String valeur) {
        ObjectifAdherent o = depuis(valeur);
        return o == null ? "" : o.getLibelle();
    }
}
