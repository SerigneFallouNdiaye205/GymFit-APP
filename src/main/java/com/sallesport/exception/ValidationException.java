package com.sallesport.exception;

/**
 * Donnee saisie invalide : champ obligatoire manquant, format incorrect,
 * valeur hors bornes.
 *
 * <p>Elle est levee au plus pres du formulaire, jamais dans la couche JDBC,
 * afin que le message puisse etre affiche sous le champ concerne.</p>
 */
public class ValidationException extends AppException {

    public ValidationException(String message) {
        super(message);
    }

    public ValidationException(String message, Throwable cause) {
        super(message, cause);
    }
}
