package com.sallesport.security;

import com.sallesport.dao.CompteUtilisateur;
import com.sallesport.dao.UtilisateurDAO;
import com.sallesport.exception.AuthenticationException;
import com.sallesport.exception.ValidationException;
import com.sallesport.shared.enums.Permission;

public class PasswordChangeService {

    private final UtilisateurDAO utilisateurDAO = new UtilisateurDAO();

    public void changer(String motDePasseActuel, String nouveauMotDePasse, String confirmation) {
        AuthorizationService.exiger(Permission.PROFILE_UPDATE);
        CurrentUser utilisateur = SessionManager.getUtilisateur();
        CompteUtilisateur compte = utilisateurDAO.chercherParUsername(utilisateur.username());

        if (compte == null || !PasswordService.verifier(motDePasseActuel, compte.condensat())) {
            throw new AuthenticationException("Le mot de passe actuel est incorrect.");
        }
        if (nouveauMotDePasse == null || !nouveauMotDePasse.equals(confirmation)) {
            throw new ValidationException("Les deux nouveaux mots de passe ne sont pas identiques.");
        }
        PasswordService.exigerRobustesse(nouveauMotDePasse);

        utilisateurDAO.changerMotDePasse(
                utilisateur.id(),
                PasswordService.hacher(nouveauMotDePasse)
        );
    }
}
