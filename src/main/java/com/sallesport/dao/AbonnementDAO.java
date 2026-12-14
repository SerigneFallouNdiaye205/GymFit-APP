package com.sallesport.dao;

import com.sallesport.model.Abonnement;
import com.sallesport.security.AuthorizationService;
import com.sallesport.shared.enums.Permission;
import com.sallesport.util.ConnexionBD;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class AbonnementDAO {

    /** Les trois compteurs de l'ecran Abonnements. */
    public record Statistiques(int total, int actifs, int aRenouveler) { }

    public List<Abonnement> listerTout() {
        // Synchronise les statuts EXPIRE si la date de fin est passée.
        mettreAJourStatutsExpirés();

        List<Abonnement> abonnements = new ArrayList<>();
        String sql = "SELECT a.id, a.membre_id, a.type, a.prix, a.date_debut, a.date_fin, a.statut, "
                + "COALESCE(m.nom, '') as nom, COALESCE(m.prenom, '') as prenom "
                + "FROM abonnements a "
                + "LEFT JOIN membres m ON m.id = a.membre_id "
                + "ORDER BY CASE WHEN UPPER(a.statut) = 'ACTIF' "
                + "AND a.date_debut <= CURDATE() AND a.date_fin >= CURDATE() "
                + "THEN 0 ELSE 1 END, a.date_fin";

        try (Connection cnx = ConnexionBD.getConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                abonnements.add(mapper(rs));
            }

        } catch (SQLException e) {
            System.err.println("Erreur liste abonnements : " + e.getMessage());
        }
        return abonnements;
    }

    /**
     * Retourne les abonnements d'un membre.
     */
    public List<Abonnement> listerParMembre(int membreId) {
        mettreAJourStatutsExpirés();

        List<Abonnement> abonnements = new ArrayList<>();
        String sql = "SELECT a.id, a.membre_id, a.type, a.prix, a.date_debut, a.date_fin, a.statut, "
                + "COALESCE(m.nom, '') as nom, COALESCE(m.prenom, '') as prenom "
                + "FROM abonnements a "
                + "LEFT JOIN membres m ON m.id = a.membre_id "
                + "WHERE a.membre_id = ? "
                + "ORDER BY CASE WHEN UPPER(a.statut) = 'ACTIF' "
                + "AND a.date_debut <= CURDATE() AND a.date_fin >= CURDATE() "
                + "THEN 0 ELSE 1 END, a.date_fin";

        try (Connection cnx = ConnexionBD.getConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setInt(1, membreId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    abonnements.add(mapper(rs));
                }
            }
        } catch (SQLException e) {
            System.err.println("Erreur liste abonnements membre : " + e.getMessage());
        }
        return abonnements;
    }

    /**
     * Abonnements actifs (statut ACTIF et date_fin >= aujourd'hui).
     */
    public List<Abonnement> listerActifsParMembre(int membreId) {
        mettreAJourStatutsExpirés();

        List<Abonnement> abonnements = new ArrayList<>();
        String sql = "SELECT a.id, a.membre_id, a.type, a.prix, a.date_debut, a.date_fin, a.statut, "
                + "COALESCE(m.nom, '') as nom, COALESCE(m.prenom, '') as prenom "
                + "FROM abonnements a "
                + "LEFT JOIN membres m ON m.id = a.membre_id "
                + "WHERE a.membre_id = ? AND UPPER(a.statut) = 'ACTIF' "
                + "AND a.date_debut <= CURDATE() AND a.date_fin >= CURDATE() "
                + "ORDER BY a.date_fin";

        try (Connection cnx = ConnexionBD.getConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setInt(1, membreId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    abonnements.add(mapper(rs));
                }
            }
        } catch (SQLException e) {
            System.err.println("Erreur liste abonnements actifs membre : " + e.getMessage());
        }
        return abonnements;
    }

    /**
     * Recherche insensible a la casse sur l'adherent (nom, prenom, matricule)
     * et sur la formule (type).
     */
    public List<Abonnement> rechercher(String terme) {
        mettreAJourStatutsExpirés();
        String valeur = terme == null ? "" : terme.trim();
        if (valeur.isEmpty()) {
            return listerTout();
        }

        List<Abonnement> abonnements = new ArrayList<>();
        String sql = "SELECT a.id, a.membre_id, a.type, a.prix, a.date_debut, a.date_fin, a.statut, "
                + "COALESCE(m.nom, '') as nom, COALESCE(m.prenom, '') as prenom "
                + "FROM abonnements a "
                + "LEFT JOIN membres m ON m.id = a.membre_id "
                + "WHERE LOWER(CONCAT(COALESCE(m.prenom, ''), ' ', COALESCE(m.nom, ''), ' ', "
                + "COALESCE(m.numero_membre, ''), ' ', COALESCE(a.type, ''))) LIKE ? "
                + "ORDER BY CASE WHEN UPPER(a.statut) = 'ACTIF' "
                + "AND a.date_debut <= CURDATE() AND a.date_fin >= CURDATE() "
                + "THEN 0 ELSE 1 END, a.date_fin";

        try (Connection cnx = ConnexionBD.getConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setString(1, "%" + valeur.toLowerCase(java.util.Locale.ROOT) + "%");
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    abonnements.add(mapper(rs));
                }
            }
        } catch (SQLException e) {
            System.err.println("Erreur recherche abonnements : " + e.getMessage());
        }
        return abonnements;
    }

    /** Abonnements expirés ou arrivant à échéance dans les jours indiqués. */
    public List<Abonnement> listerARenouveler(int joursAlerte) {
        mettreAJourStatutsExpirés();

        List<Abonnement> abonnements = new ArrayList<>();
        String sql = "SELECT a.id, a.membre_id, a.type, a.prix, a.date_debut, a.date_fin, a.statut, "
                + "COALESCE(m.nom, '') as nom, COALESCE(m.prenom, '') as prenom "
                + "FROM abonnements a "
                + "LEFT JOIN membres m ON m.id = a.membre_id "
                + "WHERE UPPER(a.statut) <> 'SUSPENDU' "
                + "AND a.date_fin <= DATE_ADD(CURDATE(), INTERVAL ? DAY) "
                + "ORDER BY a.date_fin";

        try (Connection cnx = ConnexionBD.getConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setInt(1, Math.max(0, joursAlerte));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    abonnements.add(mapper(rs));
                }
            }
        } catch (SQLException e) {
            System.err.println("Erreur liste abonnements à renouveler : " + e.getMessage());
        }
        return abonnements;
    }

    /** Compteurs de l'ecran : total, actifs, à renouveler. */
    public Statistiques statistiques(int joursAlerte) {
        mettreAJourStatutsExpirés();

        String sql = "SELECT COUNT(*) AS total, "
                + "SUM(CASE WHEN UPPER(statut) = 'ACTIF' AND date_debut <= CURDATE() "
                + "AND date_fin >= CURDATE() THEN 1 ELSE 0 END) AS actifs, "
                + "SUM(CASE WHEN UPPER(statut) <> 'SUSPENDU' "
                + "AND date_fin <= DATE_ADD(CURDATE(), INTERVAL ? DAY) THEN 1 ELSE 0 END) AS a_renouveler "
                + "FROM abonnements";

        try (Connection cnx = ConnexionBD.getConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setInt(1, Math.max(0, joursAlerte));
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return new Statistiques(rs.getInt("total"), rs.getInt("actifs"),
                            rs.getInt("a_renouveler"));
                }
            }
        } catch (SQLException e) {
            System.err.println("Erreur statistiques abonnements : " + e.getMessage());
        }
        return new Statistiques(0, 0, 0);
    }

    /**
     * Marque EXPIRE les abonnements ACTIF dont la date de fin est passée et
     * désactive les adhérents qui n'ont plus aucun abonnement valide.
     */
    public void mettreAJourStatutsExpirés() {
        mettreAJourStatutsExpires();
    }

    public void synchroniserStatuts() {
        mettreAJourStatutsExpires();
    }

    public void mettreAJourStatutsExpires() {
        String abonnements = "UPDATE abonnements SET statut = 'EXPIRE' "
                + "WHERE UPPER(statut) = 'ACTIF' AND date_fin < CURDATE()";

        // Un adhérent actif dont tous les contrats sont échus passe INACTIF.
        // On ne touche pas aux fiches qui n'ont jamais eu d'abonnement.
        String adherents = "UPDATE membres m SET m.statut = 'INACTIF' "
                + "WHERE UPPER(m.statut) = 'ACTIF' "
                + "AND NOT EXISTS (SELECT 1 FROM abonnements a WHERE a.membre_id = m.id "
                + "AND UPPER(a.statut) = 'ACTIF' AND a.date_debut <= CURDATE() "
                + "AND a.date_fin >= CURDATE()) "
                + "AND EXISTS (SELECT 1 FROM abonnements e WHERE e.membre_id = m.id "
                + "AND UPPER(e.statut) = 'EXPIRE')";

        try (Connection cnx = ConnexionBD.getConnexion()) {
            try (PreparedStatement ps = cnx.prepareStatement(abonnements)) {
                ps.executeUpdate();
            }
            try (PreparedStatement ps = cnx.prepareStatement(adherents)) {
                ps.executeUpdate();
            }
        } catch (SQLException e) {
            System.err.println("Erreur mise à jour statuts abonnements : " + e.getMessage());
        }
    }

    public Abonnement rechercherParId(int id) {
        mettreAJourStatutsExpirés();

        try (Connection cnx = ConnexionBD.getConnexion()) {
            return rechercherParId(cnx, id);
        } catch (SQLException e) {
            System.err.println("Erreur recherche abonnement : " + e.getMessage());
        }
        return null;
    }

    public Abonnement rechercherParId(Connection cnx, int id) throws SQLException {
        String sql = "SELECT a.id, a.membre_id, a.type, a.prix, a.date_debut, a.date_fin, a.statut, "
                + "COALESCE(m.nom, '') as nom, COALESCE(m.prenom, '') as prenom "
                + "FROM abonnements a LEFT JOIN membres m ON m.id = a.membre_id WHERE a.id = ?";
        try (PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapper(rs) : null;
            }
        }
    }

    public boolean ajouter(Abonnement a) {
        try (Connection cnx = ConnexionBD.getConnexion()) {
            return ajouter(cnx, a);
        } catch (SQLException e) {
            System.err.println("Erreur ajout abonnement : " + e.getMessage());
            return false;
        }
    }

    /** Variante transactionnelle : la connexion appartient a l'appelant. */
    public boolean ajouter(Connection cnx, Abonnement a) throws SQLException {
        String sql = "INSERT INTO abonnements (membre_id, type, prix, date_debut, date_fin, statut) "
                + "VALUES (?, ?, ?, ?, ?, ?)";

        try (PreparedStatement ps = cnx.prepareStatement(sql, PreparedStatement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, a.getMembreId());
            ps.setString(2, a.getType());
            ps.setDouble(3, a.getPrix());
            ps.setDate(4, a.getDateDebut() != null ? Date.valueOf(a.getDateDebut()) : Date.valueOf(LocalDate.now()));
            ps.setDate(5, a.getDateFin() != null ? Date.valueOf(a.getDateFin()) : null);
            ps.setString(6, a.getStatut() != null ? a.getStatut() : "ACTIF");

            boolean ok = ps.executeUpdate() > 0;
            if (ok) {
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) {
                        a.setId(keys.getInt(1));
                    }
                }
            }
            return ok;
        }
    }

    public boolean modifier(Abonnement a) {
        try (Connection cnx = ConnexionBD.getConnexion()) {
            return modifier(cnx, a);
        } catch (SQLException e) {
            System.err.println("Erreur modification abonnement : " + e.getMessage());
            return false;
        }
    }

    /** Variante transactionnelle : la connexion appartient a l'appelant. */
    public boolean modifier(Connection cnx, Abonnement a) throws SQLException {
        String sql = "UPDATE abonnements SET membre_id=?, type=?, prix=?, date_debut=?, date_fin=?, statut=? "
                + "WHERE id=?";

        try (PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setInt(1, a.getMembreId());
            ps.setString(2, a.getType());
            ps.setDouble(3, a.getPrix());
            ps.setDate(4, a.getDateDebut() != null ? Date.valueOf(a.getDateDebut()) : null);
            ps.setDate(5, a.getDateFin() != null ? Date.valueOf(a.getDateFin()) : null);
            ps.setString(6, a.getStatut());
            ps.setInt(7, a.getId());

            return ps.executeUpdate() > 0;
        }
    }

    public void verrouillerMembre(Connection cnx, int membreId) throws SQLException {
        try (PreparedStatement ps = cnx.prepareStatement(
                "SELECT id FROM membres WHERE id = ? FOR UPDATE")) {
            ps.setInt(1, membreId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new SQLException("L'adhérent est introuvable.");
                }
            }
        }
    }

    /**
     * Vrai si un abonnement actif chevauche la période demandée.
     * @param ignorerId abonnement exclu lors d'un renouvellement ou d'une modification
     */
    public boolean aUnAbonnementActif(Connection cnx, int membreId, LocalDate debut,
                                      LocalDate fin, int ignorerId) throws SQLException {
        LocalDate premierJour = debut == null ? LocalDate.now() : debut;
        LocalDate dernierJour = fin == null ? premierJour : fin;
        String sql = "SELECT 1 FROM abonnements "
                + "WHERE membre_id = ? AND UPPER(statut) = 'ACTIF' AND id <> ? "
                + "AND date_debut <= ? AND date_fin >= ? LIMIT 1";

        try (PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setInt(1, membreId);
            ps.setInt(2, ignorerId);
            ps.setDate(3, Date.valueOf(dernierJour));
            ps.setDate(4, Date.valueOf(premierJour));
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public boolean aUnContratEnCours(Connection cnx, int membreId, LocalDate debut,
                                     LocalDate fin, int ignorerId) throws SQLException {
        LocalDate premierJour = debut == null ? LocalDate.now() : debut;
        LocalDate dernierJour = fin == null ? premierJour : fin;
        String sql = "SELECT 1 FROM abonnements WHERE membre_id = ? AND id <> ? "
                + "AND UPPER(statut) IN ('ACTIF', 'EN_ATTENTE_PAIEMENT', 'EN_ATTENTE_ACTIVATION') "
                + "AND date_debut <= ? AND date_fin >= ? LIMIT 1";
        try (PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setInt(1, membreId);
            ps.setInt(2, ignorerId);
            ps.setDate(3, Date.valueOf(dernierJour));
            ps.setDate(4, Date.valueOf(premierJour));
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public String activerSiPossible(Connection cnx, int abonnementId, int membreId)
            throws SQLException {
        verrouillerMembre(cnx, membreId);
        String selection = "SELECT membre_id, date_debut, date_fin, statut "
                + "FROM abonnements WHERE id = ? FOR UPDATE";
        LocalDate debut;
        LocalDate fin;
        try (PreparedStatement ps = cnx.prepareStatement(selection)) {
            ps.setInt(1, abonnementId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new SQLException("L'abonnement à activer est introuvable.");
                }
                if (rs.getInt("membre_id") != membreId) {
                    throw new SQLException("Le paiement et l'abonnement ne correspondent pas.");
                }
                Date dateDebut = rs.getDate("date_debut");
                Date dateFin = rs.getDate("date_fin");
                debut = dateDebut == null ? LocalDate.now() : dateDebut.toLocalDate();
                fin = dateFin == null ? debut : dateFin.toLocalDate();
                if (!Abonnement.EN_ATTENTE_PAIEMENT.equalsIgnoreCase(rs.getString("statut"))) {
                    return rs.getString("statut");
                }
            }
        }

        String statut;
        if (fin.isBefore(LocalDate.now())) {
            statut = "EXPIRE";
        } else if (aUnAbonnementActif(cnx, membreId, debut, fin, abonnementId)) {
            statut = Abonnement.EN_ATTENTE_ACTIVATION;
        } else {
            statut = "ACTIF";
        }

        try (PreparedStatement ps = cnx.prepareStatement(
                "UPDATE abonnements SET statut = ? WHERE id = ? AND UPPER(statut) = ?")) {
            ps.setString(1, statut);
            ps.setInt(2, abonnementId);
            ps.setString(3, Abonnement.EN_ATTENTE_PAIEMENT);
            if (ps.executeUpdate() == 1) {
                rafraichirStatutMembre(cnx, membreId);
                return statut;
            }
        }
        return null;
    }

    /**
     * Recalcule le statut de l'adherent a partir de ses abonnements :
     * ACTIF s'il en a au moins un valide, INACTIF sinon.
     */
    public void rafraichirStatutMembre(Connection cnx, int membreId) throws SQLException {
        String sql = "UPDATE membres m SET m.statut = CASE WHEN EXISTS ("
                + "SELECT 1 FROM abonnements a WHERE a.membre_id = m.id "
                + "AND UPPER(a.statut) = 'ACTIF' "
                + "AND a.date_debut <= CURDATE() AND a.date_fin >= CURDATE()) "
                + "THEN 'ACTIF' ELSE 'INACTIF' END WHERE m.id = ?";

        try (PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setInt(1, membreId);
            ps.executeUpdate();
        }
    }

    public boolean supprimer(int id) {
        // Seul l'administrateur detient SUBSCRIPTION_CANCEL : le controle est
        // repete ici pour qu'aucun appelant ne puisse contourner l'ecran.
        AuthorizationService.exiger(Permission.SUBSCRIPTION_CANCEL);

        String membreSql = "SELECT membre_id FROM abonnements WHERE id = ?";
        String sql = "DELETE FROM abonnements WHERE id = ?";

        try (Connection cnx = ConnexionBD.getConnexion()) {
            boolean autoCommit = cnx.getAutoCommit();
            cnx.setAutoCommit(false);
            try {
                int membreId = 0;
                try (PreparedStatement ps = cnx.prepareStatement(membreSql)) {
                    ps.setInt(1, id);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            membreId = rs.getInt(1);
                        }
                    }
                }

                boolean supprime;
                try (PreparedStatement ps = cnx.prepareStatement(sql)) {
                    ps.setInt(1, id);
                    supprime = ps.executeUpdate() > 0;
                }
                if (supprime && membreId > 0) {
                    // Le dernier contrat peut avoir porte le statut ACTIF de
                    // l'adherent : on le recalcule avant de valider.
                    rafraichirStatutMembre(cnx, membreId);
                }
                cnx.commit();
                return supprime;
            } catch (SQLException e) {
                cnx.rollback();
                throw e;
            } finally {
                cnx.setAutoCommit(autoCommit);
            }
        } catch (SQLException e) {
            System.err.println("Erreur suppression abonnement : " + e.getMessage());
            return false;
        }
    }

    private Abonnement mapper(ResultSet rs) throws SQLException {
        Abonnement a = new Abonnement();
        a.setId(rs.getInt("id"));
        a.setMembreId(rs.getInt("membre_id"));
        a.setType(rs.getString("type"));
        a.setPrix(rs.getDouble("prix"));
        if (rs.getDate("date_debut") != null) {
            a.setDateDebut(rs.getDate("date_debut").toLocalDate());
        }
        if (rs.getDate("date_fin") != null) {
            a.setDateFin(rs.getDate("date_fin").toLocalDate());
        }
        a.setStatut(rs.getString("statut"));
        a.setNomMembre(rs.getString("nom"));
        a.setPrenomMembre(rs.getString("prenom"));
        return a;
    }
}
