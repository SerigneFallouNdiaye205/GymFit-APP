package com.sallesport.database;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sallesport.database.DatabaseErrorMapper.Message;
import com.sallesport.exception.DatabaseException;

import java.sql.SQLInvalidAuthorizationSpecException;
import java.sql.SQLSyntaxErrorException;
import java.sql.SQLTransientConnectionException;

import org.junit.jupiter.api.Test;

/**
 * Regles de traduction des erreurs de base sur l'ecran de connexion.
 *
 * <p>Ces tests sont purs : aucune connexion a MySQL n'est necessaire. Ils
 * fixent le contrat qui avait fait defaut : une colonne manquante ne doit plus
 * etre annoncee comme une panne du service MySQL.</p>
 */
class DatabaseErrorMapperTest {

    private static DatabaseException echecBase(Throwable cause) {
        return new DatabaseException("Impossible de verifier les identifiants.", cause);
    }

    @Test
    void colonneManquanteEstUnSchemaObsoletePasUnePanneReseau() {
        Message message = DatabaseErrorMapper.traduire(echecBase(
                new SQLSyntaxErrorException(
                        "Unknown column 'changement_mot_de_passe_requis' in 'field list'"
                )
        ));

        assertEquals("Schema de base obsolete", message.titre());
        assertTrue(message.detail().contains("changement_mot_de_passe_requis"));
        assertTrue(message.detail().contains("migrations SQL"));
        assertFalse(message.detail().contains("field list"));
        assertFalse(message.titre().contains("injoignable"));
    }

    @Test
    void tableManquanteEstEgalementUnSchemaObsolete() {
        Message message = DatabaseErrorMapper.traduire(echecBase(
                new SQLSyntaxErrorException(
                        "Table 'gestion_salle_sport.utilisateurs' doesn't exist"
                )
        ));

        assertEquals("Schema de base obsolete", message.titre());
        assertTrue(message.detail().contains("migrations SQL"));
    }

    @Test
    void etatSql42S22SansTexteEstUnSchemaObsolete() {
        Message message = DatabaseErrorMapper.traduire(echecBase(
                new SQLSyntaxErrorException("Erreur de requete", "42S22", 1054)
        ));

        assertEquals("Schema de base obsolete", message.titre());
    }

    @Test
    void panneReseauGardeLeMessageBaseInjoignable() {
        Message message = DatabaseErrorMapper.traduire(echecBase(
                new SQLTransientConnectionException("Connection refused: connect")
        ));

        assertEquals("Base de donnees injoignable", message.titre());
        assertTrue(message.detail().contains("MySQL est demarre"));
    }

    @Test
    void timeoutDuPoolHikariEstUnePanneReseau() {
        Message message = DatabaseErrorMapper.traduire(echecBase(
                new SQLTransientConnectionException(
                        "Connection is not available, request timed out after 10000ms."
                )
        ));

        assertEquals("Base de donnees injoignable", message.titre());
    }

    @Test
    void identifiantsDeBaseInvalidesSontDistincts() {
        Message message = DatabaseErrorMapper.traduire(echecBase(
                new SQLInvalidAuthorizationSpecException(
                        "Access denied for user 'root'@'localhost'", "28000", 1045
                )
        ));

        assertEquals("Configuration de la base invalide", message.titre());
        assertFalse(message.detail().contains("root"));
    }

    @Test
    void causeSqlProfondementImbriqueeEstRetrouvee() {
        Message message = DatabaseErrorMapper.traduire(echecBase(
                new IllegalStateException("enveloppe",
                        new SQLSyntaxErrorException("Unknown column 'statut_validation'"))
        ));

        assertEquals("Schema de base obsolete", message.titre());
        assertTrue(message.detail().contains("statut_validation"));
    }

    @Test
    void erreurSqlNonIdentifieeResteNeutreSansDivulguerLeSql() {
        Message message = DatabaseErrorMapper.traduire(echecBase(
                new SQLSyntaxErrorException("You have an error in your SQL syntax")
        ));

        assertEquals("Erreur de base de données", message.titre());
        assertFalse(message.detail().contains("SQL syntax"));
    }

    @Test
    void baseInconnueIndiqueDeVerifierLUrlDeConnexion() {
        Message message = DatabaseErrorMapper.traduire(echecBase(
                new SQLSyntaxErrorException("Unknown database 'gestion_salle_sport_2'")
        ));

        assertEquals("Base de données introuvable", message.titre());
        assertTrue(message.detail().contains("SALLESPORT_DB_URL"));
        assertFalse(message.detail().contains("gestion_salle_sport_2"));
    }

    @Test
    void erreurNonDatabaseResteConnexionImpossible() {
        Message message = DatabaseErrorMapper.traduire(
                new IllegalStateException("panne inattendue")
        );

        assertEquals("Connexion impossible", message.titre());
        assertFalse(message.detail().contains("panne inattendue"));
    }
}
