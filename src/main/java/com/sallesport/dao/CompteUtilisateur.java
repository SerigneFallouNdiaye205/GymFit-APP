package com.sallesport.dao;

/**
 * Ligne de la table {@code utilisateurs} telle que l'authentification en a
 * besoin : le compte et son condensat de mot de passe.
 *
 * <p>Deliberatement limitee a ces colonnes. Un DAO qui retourne la ligne
 * complète pourrait laisser un condensat circuler jusqu'a un ecran, ou pire,
 * jusqu'a un journal ; en fixer le contenu ici rend cette fuite visible a la
 * relecture du code.</p>
 *
 * @param id        identifiant numerique du compte
 * @param username  identifiant de connexion
 * @param condensat condensat BCrypt du mot de passe
 * @param type      role metier enregistre en base
 * @param statut    etat du compte : ACTIF, INACTIF ou VERROUILLE
 * @param numeroMembre numero de la fiche membre liee (compte MEMBRE), sinon null
 * @param changementMotDePasseRequis vrai si le mot de passe temporaire doit etre remplace
 */
public record CompteUtilisateur(
        int id,
        String username,
        String condensat,
        String type,
        String statut,
        String numeroMembre,
        boolean changementMotDePasseRequis
) {

    public boolean estActif() {
        return "ACTIF".equalsIgnoreCase(statut);
    }

    public boolean estVerrouille() {
        return "VERROUILLE".equalsIgnoreCase(statut);
    }
}
