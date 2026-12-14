package com.sallesport.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;

import com.sallesport.database.ConnectionManager;
import com.sallesport.exception.AuthorizationException;
import com.sallesport.exception.DatabaseException;
import com.sallesport.shared.enums.Permission;
import com.sallesport.security.AuthorizationService;

/**
 * Lecture et ecriture des parametres de la plateforme.
 *
 * <p>Le magasin est une table cle/valeur ({@code parametres}) : une cle
 * absente retombe sur la valeur par defaut fournie par l'appelant, ce qui
 * evite de semer la base avec toutes les cles des la premiere migration.</p>
 *
 * <p>La lecture est ouverte a {@link Permission#SETTINGS_READ} (les ecrans
 * peuvent afficher la configuration) ; toute ecriture exige
 * {@link Permission#SETTINGS_UPDATE}, reservee a l'administrateur.</p>
 */
public class ParametreDAO {

    /** Lecture de tous les parametres, dans l'ordre d'insertion. */
    public Map<String, String> listerTout() {
        AuthorizationService.exiger(Permission.SETTINGS_READ);
        String sql = "SELECT cle, valeur FROM parametres ORDER BY cle";
        Map<String, String> valeurs = new LinkedHashMap<>();
        try (Connection cnx = ConnectionManager.obtenirConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                valeurs.put(rs.getString("cle"), rs.getString("valeur"));
            }
        } catch (SQLException e) {
            throw new DatabaseException("Impossible de lire les paramètres de la plateforme.", e);
        }
        return valeurs;
    }

    /**
     * Lit un parametre unique.
     *
     * @param cle        cle technique (ex. {@code salle.nom})
     * @param defaut     valeur de repli si la cle n'existe pas en base
     * @return la valeur enregistree, ou {@code defaut}
     */
    public String lire(String cle, String defaut) {
        AuthorizationService.exiger(Permission.SETTINGS_READ);
        String sql = "SELECT valeur FROM parametres WHERE cle = ?";
        try (Connection cnx = ConnectionManager.obtenirConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setString(1, cle);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getString("valeur") : defaut;
            }
        } catch (SQLException e) {
            throw new DatabaseException("Impossible de lire le paramètre " + cle + ".", e);
        }
    }

    /**
     * Enregistre plusieurs parametres dans une seule transaction logique :
     * tout passe ou rien ne passe, pour ne jamais laisser une configuration
     * a moitie appliquee.
     *
     * @param valeurs couples cle/valeur a ecrire
     */
    public void enregistrer(Map<String, String> valeurs) {
        AuthorizationService.exiger(Permission.SETTINGS_UPDATE);
        if (valeurs == null || valeurs.isEmpty()) {
            return;
        }
        String sql = "INSERT INTO parametres (cle, valeur) VALUES (?, ?) "
                + "ON DUPLICATE KEY UPDATE valeur = VALUES(valeur)";
        try (Connection cnx = ConnectionManager.obtenirConnexion()) {
            boolean autoCommit = cnx.getAutoCommit();
            cnx.setAutoCommit(false);
            try (PreparedStatement ps = cnx.prepareStatement(sql)) {
                for (Map.Entry<String, String> entree : valeurs.entrySet()) {
                    ps.setString(1, entree.getKey());
                    ps.setString(2, entree.getValue() == null ? "" : entree.getValue());
                    ps.addBatch();
                }
                ps.executeBatch();
                cnx.commit();
            } catch (SQLException e) {
                cnx.rollback();
                throw e;
            } finally {
                cnx.setAutoCommit(autoCommit);
            }
        } catch (AuthorizationException e) {
            throw e;
        } catch (SQLException e) {
            throw new DatabaseException("Les paramètres n'ont pas pu être enregistrés.", e);
        }
    }

    /** Raccourci d'ecriture pour une cle unique. */
    public void enregistrer(String cle, String valeur) {
        Map<String, String> seul = new LinkedHashMap<>();
        seul.put(cle, valeur);
        enregistrer(seul);
    }
}
