package com.sallesport.exception;

/**
 * Regle metier heuritee par l'etat courant de la base : numero de membre deja
 * attribue, membre suspendu, coach possedant deja une affectation active.
 *
 * <p>Correspond a une violation de contrainte applicative, la ou
 * {@link ValidationException} correspond a une saisie fautive. Les deux se
 * traduisent par la meme contrainte SQL, mais la cause et le message diffèrent.</p>
 */
public class ConflictException extends AppException {

    public ConflictException(String message) {
        super(message);
    }
}
