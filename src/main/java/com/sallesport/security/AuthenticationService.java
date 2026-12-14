package com.sallesport.security;

import com.sallesport.dao.CompteUtilisateur;
import com.sallesport.dao.MembreDAO;
import com.sallesport.dao.UtilisateurDAO;
import com.sallesport.exception.AuthenticationException;
import com.sallesport.shared.enums.Role;

public class AuthenticationService {

    private static final String ECHEC_GENERIQUE = "Identifiant ou mot de passe incorrect.";

    private final UtilisateurDAO utilisateurDAO = new UtilisateurDAO();
    private final MembreDAO membreDAO = new MembreDAO();

    public CurrentUser authentifier(String username, String motDePasse) {

        if (username == null || username.isBlank() || motDePasse == null) {
            throw new AuthenticationException(ECHEC_GENERIQUE);
        }

        CompteUtilisateur compte = utilisateurDAO.chercherParUsername(username.trim());

        if (compte == null) {
            PasswordService.verifierSansCompteAssocie(motDePasse);
            throw new AuthenticationException(ECHEC_GENERIQUE);
        }

        if (!PasswordService.verifier(motDePasse, compte.condensat())) {
            throw new AuthenticationException(ECHEC_GENERIQUE);
        }

        if (compte.estVerrouille()) {
            throw new AuthenticationException(
                    "Ce compte est verrouille. Contactez l'administrateur."
            );
        }
        if (!compte.estActif()) {
            throw new AuthenticationException("Ce compte est desactive.");
        }

        Role role = Role.depuisCode(compte.type());
        if (role == null) {
            throw new AuthenticationException(
                    "Ce compte n'a aucun role attribue. Contactez l'administrateur."
            );
        }

        CurrentUser utilisateur = new CurrentUser(
                compte.id(),
                compte.username(),
                role,
                resoudreNomAffiche(role, compte.numeroMembre(), compte.username()),
                compte.numeroMembre(),
                compte.changementMotDePasseRequis()
        );

        utilisateurDAO.enregistrerConnexion(compte.id());
        SessionManager.ouvrirSession(utilisateur);

        return utilisateur;
    }

    private String resoudreNomAffiche(Role role, String numeroMembre, String username) {
        if (role != Role.MEMBRE) {
            return username;
        }
        String numero = numeroMembre == null ? username : numeroMembre;
        return membreDAO.listerTout().stream()
                .filter(m -> numero.equalsIgnoreCase(m.getNumeroMembre()))
                .map(m -> m.getPrenom() + " " + m.getNom())
                .findFirst()
                .orElse(username);
    }
}
