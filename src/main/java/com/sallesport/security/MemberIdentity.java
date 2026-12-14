package com.sallesport.security;

import com.sallesport.exception.AuthorizationException;
import com.sallesport.shared.enums.Role;
import com.sallesport.util.MatriculeUtil;

public final class MemberIdentity {

    private MemberIdentity() {
    }

    public static String numeroMembre(CurrentUser utilisateur) {
        if (utilisateur == null || utilisateur.role() != Role.MEMBRE) {
            throw new AuthorizationException(
                    "Le dossier membre ne peut être résolu depuis cette session.");
        }
        // La base stocke désormais le matricule officiel GYM-000001, mais les
        // comptes anciens peuvent encore exposer MB0001 : les deux formes sont
        // acceptées et normalisées vers le format officiel.
        if (MatriculeUtil.formatValide(utilisateur.numeroMembre())) {
            return MatriculeUtil.versAffichage(utilisateur.numeroMembre());
        }
        if (MatriculeUtil.formatValide(utilisateur.username())) {
            return MatriculeUtil.versAffichage(utilisateur.username());
        }
        throw new AuthorizationException(
                "Le dossier membre ne peut être résolu depuis cette session.");
    }

    public static String numeroMembreCourant() {
        return numeroMembre(SessionManager.getUtilisateur());
    }
}
