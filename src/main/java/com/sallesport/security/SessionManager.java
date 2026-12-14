package com.sallesport.security;

import com.sallesport.exception.AuthorizationException;
import com.sallesport.shared.enums.Role;

public final class SessionManager {

    private static CurrentUser utilisateurCourant;

    private SessionManager() {}

    public static void ouvrirSession(CurrentUser utilisateur) {
        utilisateurCourant = utilisateur;
    }

    public static void fermerSession() {
        utilisateurCourant = null;
    }

    public static boolean estConnecte() {
        return utilisateurCourant != null;
    }

    public static CurrentUser getUtilisateur() {
        if (utilisateurCourant == null) {
            throw new AuthorizationException(
                    "Aucune session ouverte. Veuillez vous reconnecter."
            );
        }
        return utilisateurCourant;
    }

    public static Role getRole() {
        return getUtilisateur().role();
    }
}
