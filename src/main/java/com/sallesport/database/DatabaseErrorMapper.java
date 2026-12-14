package com.sallesport.database;

import com.sallesport.exception.DatabaseException;

import java.sql.SQLException;
import java.sql.SQLInvalidAuthorizationSpecException;
import java.sql.SQLNonTransientConnectionException;
import java.sql.SQLSyntaxErrorException;
import java.sql.SQLTimeoutException;
import java.sql.SQLTransientConnectionException;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Traduit une {@link DatabaseException} en message utilisateur actionnable.
 *
 * <p>Une meme {@code DatabaseException} couvre deux realites diferentes : une
 * panne de connexion (service MySQL arrete) et une requete rejetee par un
 * schema obsolete (colonne ou table absente). L'ecran de connexion ne peut pas
 * les distinguer seul : ce classifieur remonte la chaine de causes SQL et
 * choisit le libelle adapte.</p>
 *
 * <p>Le texte brut de la {@code SQLException} n'est jamais renvoye : il peut
 * contenir le nom d'utilisateur de la base. Seul le nom de la colonne manquante
 * est extrait, car c'est l'information qui permet d'agir.</p>
 */
public final class DatabaseErrorMapper {

    private static final Pattern COLONNE_MANQUANTE =
            Pattern.compile("Unknown column\\s+'([^']+)'", Pattern.CASE_INSENSITIVE);

    private static final Pattern TABLE_MANQUANTE =
            Pattern.compile("Unknown table\\s+'[^']+'|Table\\s+'[^']+'\\s+doesn't exist",
                    Pattern.CASE_INSENSITIVE);

    private static final Pattern BASE_MANQUANTE =
            Pattern.compile("Unknown database\\s+'([^']+)'", Pattern.CASE_INSENSITIVE);

    private DatabaseErrorMapper() {
        // Classe utilitaire.
    }

    /** Couple titre / detail pret a etre affiche par l'ecran. */
    public record Message(String titre, String detail) {
    }

    /**
     * Choisit le message a afficher pour une erreur survenue pendant la connexion.
     *
     * @param erreur l'exception recue par le controleur
     * @return un message toujours non nul, sans detail technique brut
     */
    public static Message traduire(Throwable erreur) {
        if (!(erreur instanceof DatabaseException)) {
            return new Message(
                    "Connexion impossible",
                    "Une erreur inattendue est survenue. Reessayez."
            );
        }

        for (Throwable cause = erreur.getCause(); cause != null; cause = cause.getCause()) {
            Message message = classifier(cause);
            if (message != null) {
                return message;
            }
        }

        return new Message(
                "Erreur de base de données",
                "La requête de connexion a échoué. Vérifiez le schéma de la base et consultez le journal technique."
        );
    }

    /** Premier message reconnu pour cette cause, ou {@code null} si aucun. */
    private static Message classifier(Throwable cause) {
        String texte = cause.getMessage();

        if (texte != null) {
            Matcher base = BASE_MANQUANTE.matcher(texte);
            if (base.find()) {
                return new Message(
                        "Base de données introuvable",
                        "La base configurée n'existe pas. Vérifiez le nom dans SALLESPORT_DB_URL."
                );
            }
            Matcher colonne = COLONNE_MANQUANTE.matcher(texte);
            if (colonne.find()) {
                return new Message(
                        "Schema de base obsolete",
                        "Colonne manquante : " + colonne.group(1)
                                + ". Appliquez les migrations SQL, puis reessayez."
                );
            }
            if (TABLE_MANQUANTE.matcher(texte).find()) {
                return new Message(
                        "Schema de base obsolete",
                        "Une table attendue est absente. Appliquez les migrations SQL, puis reessayez."
                );
            }
        }

        // 42S22 (colonne inconnue) et 42S02 (table inconnue) : memes cas,
        // mais avec un message de pilote different selon le serveur.
        if (cause instanceof SQLSyntaxErrorException && estObjetAbsent(cause)) {
            return new Message(
                    "Schema de base obsolete",
                    "Une table ou une colonne attendue est absente. Appliquez les migrations SQL, puis reessayez."
            );
        }

        if (cause instanceof SQLInvalidAuthorizationSpecException || estRefusBase(cause)) {
            return new Message(
                    "Configuration de la base invalide",
                    "Verifiez les parametres de connexion de l'application a la base."
            );
        }

        if (estPanneConnexion(cause)) {
            return new Message(
                    "Base de donnees injoignable",
                    "Verifiez que le service MySQL est demarre, puis reessayez."
            );
        }

        return null;
    }

    private static boolean estObjetAbsent(Throwable cause) {
        if (!(cause instanceof SQLException sql)) {
            return false;
        }
        String etat = sql.getSQLState();
        return etat != null && etat.startsWith("42S");
    }

    private static boolean estRefusBase(Throwable cause) {
        if (cause instanceof SQLException sql && "28000".equals(sql.getSQLState())) {
            return true;
        }
        String texte = cause.getMessage();
        return texte != null
                && texte.toLowerCase(Locale.ROOT).contains("access denied for user");
    }

    private static boolean estPanneConnexion(Throwable cause) {
        if (cause instanceof SQLTransientConnectionException
                || cause instanceof SQLNonTransientConnectionException
                || cause instanceof SQLTimeoutException) {
            return true;
        }
        if (cause instanceof SQLException sql) {
            String etat = sql.getSQLState();
            if (etat != null && etat.startsWith("08")) {
                return true;
            }
        }
        String texte = cause.getMessage();
        if (texte == null) {
            return false;
        }
        String bas = texte.toLowerCase(Locale.ROOT);
        return bas.contains("connection refused")
                || bas.contains("communications link failure")
                || bas.contains("connection is not available")
                || bas.contains("hikaripool")
                || bas.contains("unable to acquire")
                || bas.contains("could not create connection")
                || bas.contains("timed out");
    }
}
