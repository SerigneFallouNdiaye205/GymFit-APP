package com.sallesport.dao;

import com.sallesport.model.Coach;
import com.sallesport.util.ConnexionBD;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class CoachDAO {

    public List<Coach> listerTout() {
        List<Coach> coachs = new ArrayList<>();
        String sql = "SELECT * FROM coachs ORDER BY nom";

        try (Connection cnx = ConnexionBD.getConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                coachs.add(mapper(rs));
            }

        } catch (SQLException e) {
            System.err.println("Erreur liste coachs : " + e.getMessage());
        }
        return coachs;
    }

    /**
     * Fiche coach par son identifiant.
     *
     * @return le coach, ou null s'il n'existe pas
     */
    public Coach trouverParId(int id) {
        String sql = "SELECT * FROM coachs WHERE id = ?";

        try (Connection cnx = ConnexionBD.getConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql)) {

            ps.setInt(1, id);

            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapper(rs) : null;
            }

        } catch (SQLException e) {
            System.err.println("Erreur recherche coach : " + e.getMessage());
        }
        return null;
    }

    /**
     * Creation d'un coach. Le compte n'est pas cree ici : il est provisionne
     * a part (voir coach_utilisateurs), conformement au schema.
     *
     * @return true si la ligne est inseree
     */
    public boolean ajouter(Coach c) {
        String sql = "INSERT INTO coachs (nom, prenom, telephone, email, specialite, salaire, disponibilite) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)";

        try (Connection cnx = ConnexionBD.getConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql)) {

            ps.setString(1, c.getNom());
            ps.setString(2, c.getPrenom());
            ps.setString(3, c.getTelephone());
            ps.setString(4, c.getEmail());
            ps.setString(5, c.getSpecialite());
            ps.setDouble(6, c.getSalaire());
            ps.setString(7, c.getDisponibilite());
            return ps.executeUpdate() == 1;

        } catch (SQLException e) {
            System.err.println("Erreur creation coach : " + e.getMessage());
            return false;
        }
    }

    /**
     * Modification d'une fiche coach existante.
     *
     * @return true si la ligne est mise a jour
     */
    public boolean modifier(Coach c) {
        String sql = "UPDATE coachs SET nom = ?, prenom = ?, telephone = ?, email = ?, "
                + "specialite = ?, salaire = ?, disponibilite = ? WHERE id = ?";

        try (Connection cnx = ConnexionBD.getConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql)) {

            ps.setString(1, c.getNom());
            ps.setString(2, c.getPrenom());
            ps.setString(3, c.getTelephone());
            ps.setString(4, c.getEmail());
            ps.setString(5, c.getSpecialite());
            ps.setDouble(6, c.getSalaire());
            ps.setString(7, c.getDisponibilite());
            ps.setInt(8, c.getId());
            return ps.executeUpdate() == 1;

        } catch (SQLException e) {
            System.err.println("Erreur modification coach : " + e.getMessage());
            return false;
        }
    }

    /**
     * Mise a jour ponctuelle de la disponibilite, sans reprise du reste
     * de la fiche : l'action depuis la liste ne doit pas passer par la saisie.
     *
     * @return true si le statut est change
     */
    public boolean changerDisponibilite(int id, String nouvelle) {
        String sql = "UPDATE coachs SET disponibilite = ? WHERE id = ?";

        try (Connection cnx = ConnexionBD.getConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql)) {

            ps.setString(1, nouvelle);
            ps.setInt(2, id);
            return ps.executeUpdate() == 1;

        } catch (SQLException e) {
            System.err.println("Erreur disponibilite coach : " + e.getMessage());
            return false;
        }
    }

    /**
     * Suppression d'un coach. Le schema porte des cles etrangeres sans
     * suppression en cascade : on refuse proprement plutot que de laisser
     * un SQL fatal remonter a l'utilisateur.
     *
     * @return true si la ligne est supprimee
     */
    public boolean supprimer(int id) {
        String sql = "DELETE FROM coachs WHERE id = ?";

        try (Connection cnx = ConnexionBD.getConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql)) {

            ps.setInt(1, id);
            return ps.executeUpdate() == 1;

        } catch (SQLException e) {
            System.err.println("Erreur suppression coach : " + e.getMessage());
            return false;
        }
    }

    /**
     * Raison pour laquelle la suppression d'un coach est bloquee, ou null
     * si elle est permise.
     *
     * <p>On dit toujours <b>pourquoi</b> et on propose ce qu'il faut faire,
     * jamais un "operation impossible" sans suite.
     *
     * @return la raison bloquante, ou null
     */
    public String suppressionBloquee(int id) {
        int seances = compter("SELECT COUNT(*) FROM seances WHERE coach_id = ?", id);
        if (seances > 0) {
            return seances + (seances > 1 ? " séances sont rattachées" : " séance est rattachée")
                    + " à ce coach. Replanifiez-les ou annulez-les d'abord.";
        }

        int programmes = compter("SELECT COUNT(*) FROM programmes WHERE coach_id = ?", id);
        if (programmes > 0) {
            return programmes + (programmes > 1 ? " programmes sont rattachés" : " programme est rattaché")
                    + " à ce coach. Dissociez-les d'abord.";
        }

        int suivis = compter("SELECT COUNT(*) FROM coach_membres WHERE coach_id = ?", id);
        if (suivis > 0) {
            return suivis + (suivis > 1 ? " adhérents suivis" : " adhérent suivi")
                    + " sont encore à ce coach. Transférez leur suivi d'abord.";
        }

        int comptes = compter("SELECT COUNT(*) FROM coach_utilisateurs WHERE coach_id = ?", id);
        if (comptes > 0) {
            return "Un compte de connexion est rattaché à ce coach. Retirez le compte d'abord.";
        }
        return null;
    }

    /** Specialites deja presentes en base, pour l'autocompletion sans doublon. */
    public List<String> listerSpecialites() {
        List<String> specialites = new ArrayList<>();
        String sql = "SELECT DISTINCT specialite FROM coachs "
                + "WHERE specialite IS NOT NULL AND TRIM(specialite) <> '' ORDER BY specialite";

        try (Connection cnx = ConnexionBD.getConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                specialites.add(rs.getString(1));
            }

        } catch (SQLException e) {
            System.err.println("Erreur specialites coachs : " + e.getMessage());
        }
        return specialites;
    }

    private int compter(String sql, int id) {
        try (Connection cnx = ConnexionBD.getConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql)) {

            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }

        } catch (SQLException e) {
            System.err.println("Erreur comptage coach : " + e.getMessage());
            return 0;
        }
    }

    private Coach mapper(ResultSet rs) throws SQLException {
        Coach c = new Coach();
        c.setId(rs.getInt("id"));
        c.setNom(rs.getString("nom"));
        c.setPrenom(rs.getString("prenom"));
        c.setTelephone(rs.getString("telephone"));
        c.setEmail(rs.getString("email"));
        c.setSpecialite(rs.getString("specialite"));
        c.setSalaire(rs.getDouble("salaire"));
        c.setDisponibilite(rs.getString("disponibilite"));
        return c;
    }
}