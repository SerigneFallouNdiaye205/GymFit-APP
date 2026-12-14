package com.sallesport.exception;

/**
 * Echec d'authentification : identifiant inconnu, mot de passe incorrect,
 * compte desactive ou verrouille.
 *
 * <p>Le message volontairement generique ("Identifiant ou mot de passe incorrect.")
 * ne distingue jamais compte inexistant et mot de passe faux : indiquer lequel des
 * deux est errone revele a un tiers quels identifiants existent.</p>
 */
public class AuthenticationException extends AppException {

    public AuthenticationException(String message) {
        super(message);
    }
}
