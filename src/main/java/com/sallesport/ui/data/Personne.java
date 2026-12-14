package com.sallesport.ui.data;


public record Personne(int id, String nom, String role, String identifiant, String photo) {

    public Personne(String nom, String role) {
        this(0, nom, role, null, null);
    }

    public static String resume(java.util.List<Personne> personnes) {
        if (personnes == null || personnes.isEmpty()) {
            return "Aucune personne";
        }
        if (personnes.size() == 1) {
            return personnes.get(0).nom();
        }
        if (personnes.size() == 2) {
            return personnes.get(0).nom() + " et " + personnes.get(1).nom();
        }
        int autres = personnes.size() - 2;
        return personnes.get(0).nom() + ", " + personnes.get(1).nom() + " et "
                + autres + (autres > 1 ? " autres" : " autre");
    }

    public String legende() {
        boolean avecId = identifiant != null && !identifiant.isBlank();
        boolean avecRole = role != null && !role.isBlank();
        if (avecRole && avecId) {
            return role + " · " + identifiant;
        }
        return avecId ? identifiant : (avecRole ? role : "");
    }
}
