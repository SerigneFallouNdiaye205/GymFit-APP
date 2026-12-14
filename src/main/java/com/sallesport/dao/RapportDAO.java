package com.sallesport.dao;

import com.sallesport.model.AbonnementExpirant;
import com.sallesport.model.RevenuParModePaiement;
import com.sallesport.util.ConnexionBD;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * DAO pour les vues de rapports. Contrairement aux autres DAO,
 * il ne fait pas de ajouter/modifier/supprimer : les vues SQL
 * v_abonnements_expirant_bientot et v_revenus_par_mode_paiement
 * sont en lecture seule.
 */
public class RapportDAO {

    public List<AbonnementExpirant> listerAbonnementsExpirantBientot() {
        List<AbonnementExpirant> resultats = new ArrayList<>();
        String sql = "SELECT numero_membre, nom, prenom, type, date_fin, jours_restants "
                + "FROM v_abonnements_expirant_bientot "
                + "ORDER BY jours_restants";

        try (Connection cnx = ConnexionBD.getConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                resultats.add(new AbonnementExpirant(
                        rs.getString("numero_membre"),
                        rs.getString("nom"),
                        rs.getString("prenom"),
                        rs.getString("type"),
                        rs.getDate("date_fin").toLocalDate(),
                        rs.getInt("jours_restants")
                ));
            }

        } catch (SQLException e) {
            System.err.println("Erreur liste abonnements expirants : " + e.getMessage());
        }
        return resultats;
    }

    public List<RevenuParModePaiement> listerRevenusParModePaiement() {
        List<RevenuParModePaiement> resultats = new ArrayList<>();
        String sql = "SELECT mode_paiement, nombre_paiements, total_montant "
                + "FROM v_revenus_par_mode_paiement "
                + "ORDER BY total_montant DESC";

        try (Connection cnx = ConnexionBD.getConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                resultats.add(new RevenuParModePaiement(
                        rs.getString("mode_paiement"),
                        rs.getInt("nombre_paiements"),
                        rs.getBigDecimal("total_montant")
                ));
            }

        } catch (SQLException e) {
            System.err.println("Erreur liste revenus par mode de paiement : " + e.getMessage());
        }
        return resultats;
    }
}
