package com.sallesport.database;

import com.sallesport.config.DatabaseConfig;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import com.sallesport.exception.DatabaseException;

import java.sql.Connection;
import java.sql.SQLException;

public final class ConnectionManager {

    private static final int TAILLE_MAX = 10;
    private static final int CONNEXIONS_MINIMALES = 2;
    private static final long DELAI_ATTENTE_MS = 10_000L;

    private static volatile HikariDataSource pool;

    private ConnectionManager() {}

    private static HikariDataSource getPool() {
        HikariDataSource local = pool;
        if (local == null) {
            synchronized (ConnectionManager.class) {
                local = pool;
                if (local == null) {
                    local = creerPool();
                    pool = local;
                }
            }
        }
        return local;
    }

    private static HikariDataSource creerPool() {
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(DatabaseConfig.getUrl());
        config.setUsername(DatabaseConfig.getUtilisateur());
        config.setPassword(DatabaseConfig.getMotDePasse());
        config.setDriverClassName("com.mysql.cj.jdbc.Driver");

        config.setMaximumPoolSize(TAILLE_MAX);
        config.setMinimumIdle(CONNEXIONS_MINIMALES);
        config.setConnectionTimeout(DELAI_ATTENTE_MS);
        config.setIdleTimeout(60_000L);
        config.setMaxLifetime(1_800_000L);
        config.setPoolName("SalleSportPool");

        return new HikariDataSource(config);
    }

    /**
     * Emprunte une connexion au pool. L'appelant doit la fermer, de preference
     * dans un try-with-resources.
     *
     * @throws DatabaseException si la base est injoignable
     */
    public static Connection obtenirConnexion() {
        try {
            return getPool().getConnection();
        } catch (SQLException e) {
            throw new DatabaseException(
                    "Base de donnees injoignable. Verifiez que le service MySQL est demarre.",
                    e
            );
        }
    }

    /** La base repond-elle ? Distincte de "identifiants invalides". */
    public static boolean baseJoignable() {
        try (Connection cnx = getPool().getConnection()) {
            return cnx.isValid(2);
        } catch (SQLException e) {
            return false;
        }
    }

    /** Ferme le pool. Appele a l'arret de l'application. */
    public static void fermer() {
        HikariDataSource local = pool;
        pool = null;
        if (local != null && !local.isClosed()) {
            local.close();
        }
    }
}
