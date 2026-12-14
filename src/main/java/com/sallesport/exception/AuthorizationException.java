package com.sallesport.exception;

/**
 * Action refusee au role connecte.
 *
 * <p>Cacher un bouton dans l'interface n'est pas une securite. Cette exception
 * est levee par la couche service, donc meme en appelant la methode
 * directement, un coach ne peut pas rembourser un paiement ni consulter les
 * comptes d'un membre qui ne lui est pas affecte.</p>
 */
public class AuthorizationException extends AppException {

    public AuthorizationException(String message) {
        super(message);
    }
}
