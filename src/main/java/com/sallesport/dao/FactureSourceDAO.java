package com.sallesport.dao;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.Optional;

/**
 * Charge les données métier nécessaires à la construction des lignes :
 * membre et abonnement.
 *
 * <p>Le schéma cible stocke le type de formule et le prix directement sur
 * l'abonnement : il n'existe pas de table {@code formules_abonnement}. Le
 * montant réellement encaissé reste toutefois la source de vérité pour la
 * facture ; ces valeurs ne servent qu'à décrire la ligne.</p>
 */
public class FactureSourceDAO {

    public record MembreFacture(int id, String matricule, String nomComplet, String telephone) {
    }

    public record AbonnementFacture(int id, int membreId, String typeFormule,
                                    LocalDate dateDebut, LocalDate dateFin, double prix) {
    }

    public Optional<MembreFacture> chargerMembre(Connection connexion, int membreId)
            throws SQLException {
        String sql = "SELECT id, numero_membre, nom, prenom, telephone FROM membres WHERE id = ?";
        try (PreparedStatement ps = connexion.prepareStatement(sql)) {
            ps.setInt(1, membreId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                String nomComplet = (valeur(rs.getString("prenom")) + " "
                        + valeur(rs.getString("nom"))).trim();
                return Optional.of(new MembreFacture(
                        rs.getInt("id"),
                        rs.getString("numero_membre"),
                        nomComplet,
                        rs.getString("telephone")));
            }
        }
    }

    public Optional<AbonnementFacture> chargerAbonnement(Connection connexion, int abonnementId)
            throws SQLException {
        String sql = "SELECT id, membre_id, type AS type_formule, "
                + "date_debut, date_fin, prix "
                + "FROM abonnements WHERE id = ?";
        try (PreparedStatement ps = connexion.prepareStatement(sql)) {
            ps.setInt(1, abonnementId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                return Optional.of(new AbonnementFacture(
                        rs.getInt("id"),
                        rs.getInt("membre_id"),
                        rs.getString("type_formule"),
                        lireDate(rs, "date_debut"),
                        lireDate(rs, "date_fin"),
                        rs.getDouble("prix")));
            }
        }
    }

    private static String valeur(String texte) {
        return texte == null ? "" : texte;
    }

    private static LocalDate lireDate(ResultSet rs, String colonne) throws SQLException {
        Date date = rs.getDate(colonne);
        return date == null ? null : date.toLocalDate();
    }
}
