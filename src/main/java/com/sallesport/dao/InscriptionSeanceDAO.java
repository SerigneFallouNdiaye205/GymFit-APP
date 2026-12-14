package com.sallesport.dao;

import com.sallesport.model.InscriptionSeance;
import com.sallesport.util.ConnexionBD;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

public class InscriptionSeanceDAO {

    public List<InscriptionSeance> listerTout() {
        List<InscriptionSeance> inscriptions = new ArrayList<>();
        String sql = "SELECT * FROM inscriptions_seances";

        try (Connection cnx = ConnexionBD.getConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                inscriptions.add(mapper(rs));
            }

        } catch (SQLException e) {
            System.err.println("Erreur liste inscriptions séances : " + e.getMessage());
        }
        return inscriptions;
    }

    private InscriptionSeance mapper(ResultSet rs) throws SQLException {
        InscriptionSeance i = new InscriptionSeance();
        i.setId(rs.getInt("id"));
        i.setMembreId(rs.getInt("membre_id"));
        i.setSeanceId(rs.getInt("seance_id"));

        Timestamp ts = rs.getTimestamp("date_inscription");
        if (ts != null) {
            i.setDateInscription(ts.toLocalDateTime());
        }

        i.setStatut(rs.getString("statut"));
        return i;
    }
}
