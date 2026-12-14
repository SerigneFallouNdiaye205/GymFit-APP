package com.sallesport.dao;

import java.time.LocalDateTime;

/**
 * Ligne de la table {@code utilisateurs} telle que l'ecran de gestion des
 * comptes en a besoin : le compte interne et son etat, SANS le condensat.
 *
 * <p>Separation volontaire de {@link CompteUtilisateur} : ce record circule
 * jusqu'a l'interface, l'autre ne quitte jamais la couche d'authentification.
 * Un condensat ne doit jamais pouvoir fuiter jusqu'a un ecran, ni pire,
 * jusqu'a un journal d'export.</p>
 *
 * @param id                  identifiant numerique du compte
 * @param username            identifiant de connexion, definitif
 * @param type                role metier : RECEPTIONNISTE, COACH, ADMINISTRATEUR...
 * @param statut              etat du compte : ACTIF ou INACTIF
 * @param photo               chemin de la photo de profil, ou null (initiales)
 * @param derniereConnexion   heure de la derniere connexion reussie, ou null
 */
public record CompteAgent(
        int id,
        String username,
        String type,
        String statut,
        String photo,
        LocalDateTime derniereConnexion
) {

    public boolean estActif() {
        return "ACTIF".equalsIgnoreCase(statut);
    }

    public boolean estReceptionniste() {
        return "RECEPTIONNISTE".equalsIgnoreCase(type);
    }
}
