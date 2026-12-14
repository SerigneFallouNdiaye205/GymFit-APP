package com.sallesport.security;

import com.sallesport.dao.CompteUtilisateur;
import com.sallesport.dao.MembreDAO;
import com.sallesport.dao.UtilisateurDAO;
import com.sallesport.exception.AuthenticationException;

public class PasswordResetService {

    private final MembreDAO membreDAO = new MembreDAO();
    private final UtilisateurDAO utilisateurDAO = new UtilisateurDAO();

    public boolean compteRattache(String email) {
        return resoudre(email) != null;
    }

    public void reinitialiser(String email, String nouveauMotDePasse) {
        CompteUtilisateur compte = resoudre(email);
        if (compte == null) {
            throw new AuthenticationException(
                    "Aucun compte ne correspond a cet email.");
        }
        PasswordService.exigerRobustesse(nouveauMotDePasse);
        utilisateurDAO.modifierMotDePasse(
                compte.id(), PasswordService.hacher(nouveauMotDePasse));
    }

    private CompteUtilisateur resoudre(String email) {
        if (email == null || email.isBlank()) {
            return null;
        }
        var membre = membreDAO.chercherParEmail(email.trim());
        if (membre == null) {
            return null;
        }
        return utilisateurDAO.chercherParNumeroMembre(membre.getNumeroMembre());
    }
}
