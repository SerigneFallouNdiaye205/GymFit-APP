package com.sallesport.exception;

/**
 * Objet demande introuvable : membre, abonnement, seance ou utilisateur
 * inexistant, ou deja archive.
 */
public class NotFoundException extends AppException {

    public NotFoundException(String message) {
        super(message);
    }
}
