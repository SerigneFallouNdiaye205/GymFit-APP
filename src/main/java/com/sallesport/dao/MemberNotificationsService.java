package com.sallesport.dao;

import com.sallesport.database.ConnectionManager;
import com.sallesport.database.TransactionManager;
import com.sallesport.exception.AppException;
import com.sallesport.exception.DatabaseException;
import com.sallesport.exception.NotFoundException;
import com.sallesport.model.ParcoursMembre;
import com.sallesport.security.AuthorizationService;
import com.sallesport.security.MemberIdentity;
import com.sallesport.shared.enums.Permission;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Lecture et acquittement des seules notifications réelles du membre courant. */
public class MemberNotificationsService {

    public List<ParcoursMembre.Notification> listerMesNotifications() {
        AuthorizationService.exiger(Permission.PROGRAM_READ);
        String numeroMembre = MemberIdentity.numeroMembreCourant();
        String sql = "SELECT n.id,n.titre,n.message,n.cree_le,n.lue_le FROM notifications n "
                + "JOIN membres m ON m.id=n.membre_id "
                + "JOIN utilisateurs u ON u.id=n.utilisateur_id "
                + "AND BINARY u.numero_membre=BINARY m.numero_membre "
                + "WHERE BINARY m.numero_membre=BINARY ? ORDER BY n.cree_le DESC";
        try (Connection cnx = ConnectionManager.obtenirConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setString(1, numeroMembre);
            try (ResultSet rs = ps.executeQuery()) {
                List<ParcoursMembre.Notification> notifications = new ArrayList<>();
                while (rs.next()) {
                    notifications.add(new ParcoursMembre.Notification(rs.getInt("id"),
                            rs.getString("titre"), rs.getString("message"),
                            toLocalDateTime(rs.getTimestamp("cree_le")),
                            rs.getTimestamp("lue_le") != null));
                }
                return List.copyOf(notifications);
            }
        } catch (AppException e) {
            throw e;
        } catch (SQLException e) {
            throw new DatabaseException("La lecture de vos notifications a échoué.", e);
        }
    }

    public void marquerCommeLue(int notificationId) {
        AuthorizationService.exiger(Permission.PROGRAM_READ);
        String numeroMembre = MemberIdentity.numeroMembreCourant();
        TransactionManager.executer(cnx -> {
            String sql = "UPDATE notifications n "
                    + "JOIN membres m ON m.id=n.membre_id "
                    + "JOIN utilisateurs u ON u.id=n.utilisateur_id "
                    + "AND BINARY u.numero_membre=BINARY m.numero_membre "
                    + "SET n.lue_le=CURRENT_TIMESTAMP "
                    + "WHERE n.id=? AND BINARY m.numero_membre=BINARY ? AND n.lue_le IS NULL";
            try (PreparedStatement ps = cnx.prepareStatement(sql)) {
                ps.setInt(1, notificationId);
                ps.setString(2, numeroMembre);
                if (ps.executeUpdate() != 1) {
                    throw new NotFoundException(
                            "Notification non lue introuvable dans votre dossier.");
                }
            }
            return null;
        });
    }

    /**
     * Acquitte en une seule passe toutes les notifications non lues du membre.
     *
     * @return le nombre de notifications acquittees
     */
    public int marquerToutesCommeLues() {
        AuthorizationService.exiger(Permission.PROGRAM_READ);
        String numeroMembre = MemberIdentity.numeroMembreCourant();
        return TransactionManager.executer(cnx -> {
            String sql = "UPDATE notifications n "
                    + "JOIN membres m ON m.id=n.membre_id "
                    + "JOIN utilisateurs u ON u.id=n.utilisateur_id "
                    + "AND BINARY u.numero_membre=BINARY m.numero_membre "
                    + "SET n.lue_le=CURRENT_TIMESTAMP "
                    + "WHERE BINARY m.numero_membre=BINARY ? AND n.lue_le IS NULL";
            try (PreparedStatement ps = cnx.prepareStatement(sql)) {
                ps.setString(1, numeroMembre);
                return ps.executeUpdate();
            }
        });
    }

    private static LocalDateTime toLocalDateTime(java.sql.Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toLocalDateTime();
    }
}
