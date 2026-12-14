package com.sallesport.exception;

/**
 * Panne ou anomalie de la base de donnees : connexion impossible, table
 * absente, requete rejetee.
 *
 * <p>Le message utilisateur reste neutre et actionnable ("Reessayer"), la
 * cause SQLException est conservee pour le journal technique. Elle ne doit
 * jamais etre affichee dans l'interface : elle contient les details de
 * connexion, y compris le nom d'utilisateur de la base. L'ecran de connexion
 * delegue le choix du libelle a {@code DatabaseErrorMapper}, qui examine la
 * cause pour distinguer panne reseau, schema obsolete et erreur SQL diverse.</p>
 */
public class DatabaseException extends AppException {

    public DatabaseException(String message, Throwable cause) {
        super(message, cause);
    }

    public DatabaseException(String message) {
        super(message);
    }
}
