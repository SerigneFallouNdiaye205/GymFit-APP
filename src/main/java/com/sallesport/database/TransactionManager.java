package com.sallesport.database;

import com.sallesport.exception.AppException;
import com.sallesport.exception.DatabaseException;

import java.sql.Connection;
import java.sql.SQLException;

/**
 * Encapsule les transactions JDBC.
 *
 * <p>Toute operation metier qui repond a plus d'une ecriture doit passer par
 * ici. Le cas de reference est l'encaissement : un paiement confirme, un
 * abonnement active, unrecu emis et une trace d'audit ecrits doivent tous
 * reussir ou tous etre annules. Un rollback partiel laisserait un abonnement
 * actif sans paiement correspondant, c'est-a-dire un acces gratuit.</p>
 *
 * <p>Le DAO doit imperativement utiliser la connexion transmise par le
 * callback, et non en obtenir une nouvelle : une seconde connexion obtenue
 * par ailleurs n'appartiendrait pas a la transaction et ne serait donc pas
 * annulee en cas d'echec.</p>
 */
public final class TransactionManager {

    private TransactionManager() {
        // Classe utilitaire : aucune instanciation.
    }

    /**
     * Execute l'action dans une transaction et valide ses ecritures.
     *
     * @param action travail a realiser sur la connexion fournie
     * @return le resultat produit par l'action
     * @throws AppException si l'action echoue ; la transaction est alors
     *                     annulee et l'exception originale remontee
     */
    public static <T> T executer(ActionTransaction<T> action) {
        try (Connection cnx = ConnectionManager.obtenirConnexion()) {

            boolean etatInitial = cnx.getAutoCommit();
            cnx.setAutoCommit(false);

            try {
                T resultat = action.executer(cnx);
                cnx.commit();
                return resultat;

            } catch (Exception e) {
                try {
                    cnx.rollback();
                } catch (SQLException rollbackEnEchec) {
                    // Le rollback est la derniere ligne de defense : on ne masque
                    // jamais l'erreur metier derriere un echec de rollback.
                    rollbackEnEchec.addSuppressed(e);
                    throw new DatabaseException(
                            "L'operation a echoue et la base n'a pas pu etre retablie.",
                            rollbackEnEchec
                    );
                }

                if (e instanceof AppException applicative) {
                    throw applicative;
                }
                if (e instanceof SQLException sql) {
                    throw new DatabaseException(
                            "L'operation n'a pas pu etre enregistree.", sql
                    );
                }
                throw new DatabaseException("L'operation a echoue.", e);

            } finally {
                cnx.setAutoCommit(etatInitial);
            }

        } catch (AppException e) {
            throw e;
        } catch (SQLException e) {
            throw new DatabaseException(
                    "Base de donnees injoignable. Verifiez que le service MySQL est demarre.",
                    e
            );
        }
    }

    /** Corps d'une transaction. Reçoit la connexion a utiliser. */
    @FunctionalInterface
    public interface ActionTransaction<T> {
        T executer(Connection connexion) throws Exception;
    }
}
