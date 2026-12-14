package com.sallesport.dao;

import com.sallesport.database.ConnectionManager;
import com.sallesport.exception.DatabaseException;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Notifications personnelles du compte connecté (cloche de l'en-tête).
 *
 * <p>Les refus de pointage sont déposés dans {@code notifications} par le
 * DAO des présences. Cet accès les relit par nom d'utilisateur, sans exposer
 * la table aux contrôleurs.</p>
 */
public final class NotificationCompteService {

    /** Une notification non lue, prête à afficher dans la cloche. */
    public record Notification(int id, String titre, String message, LocalDateTime creeLe) {
    }

    public List<Notification> listerNonLues(String username, int limite) {
        if (username == null || username.isBlank()) {
            return List.of();
        }
        int maximum = Math.max(1, Math.min(limite, 50));
        String sql = """
                SELECT n.id, n.titre, n.message, n.cree_le
                FROM notifications n
                JOIN utilisateurs u ON u.id = n.utilisateur_id
                WHERE u.username = ? AND n.lue_le IS NULL
                ORDER BY n.cree_le DESC
                LIMIT ?
                """;
        List<Notification> notifications = new ArrayList<>();
        try (Connection cnx = ConnectionManager.obtenirConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setString(1, username);
            ps.setInt(2, maximum);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Timestamp cree = rs.getTimestamp("cree_le");
                    notifications.add(new Notification(
                            rs.getInt("id"),
                            rs.getString("titre"),
                            rs.getString("message"),
                            cree == null ? null : cree.toLocalDateTime()));
                }
            }
        } catch (SQLException e) {
            throw new DatabaseException("Lecture des notifications impossible.", e);
        }
        return notifications;
    }

    /** Marque comme lues les notifications du compte, après ouverture de la cloche. */
    public void marquerLues(String username) {
        if (username == null || username.isBlank()) {
            return;
        }
        String sql = """
                UPDATE notifications n
                JOIN utilisateurs u ON u.id = n.utilisateur_id
                SET n.lue_le = NOW()
                WHERE u.username = ? AND n.lue_le IS NULL
                """;
        try (Connection cnx = ConnectionManager.obtenirConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setString(1, username);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DatabaseException("Mise à jour des notifications impossible.", e);
        }
    }
}
