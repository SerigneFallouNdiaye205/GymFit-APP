package com.sallesport.exception;

/**
 * Racine de toutes les erreurs applicatives.
 *
 * <p>Une exception heritant d'AppException signifie que l'incident est connu
 * du metier : le message destine a l'utilisateur peut donc etre affiche tel
 * quel. Toute autre exception doit etre mappee en AppException avant d'atteindre
 * l'interface, afin qu'aucune trace technique ne fuite a l'ecran.</p>
 */
public class AppException extends RuntimeException {

    public AppException(String message) {
        super(message);
    }

    public AppException(String message, Throwable cause) {
        super(message, cause);
    }
}
