package com.sallesport.dao;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Time;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import com.sallesport.database.ConnectionManager;
import com.sallesport.exception.DatabaseException;
import com.sallesport.model.DashboardData;

/**
 * Agrégats SQL du tableau de bord administrateur.
 *
 * <p>Les revenus sont calculés depuis {@code paiements}, la table alimentée
 * par les écrans de règlement de l'application. Les factures du modèle cible
 * ne sont pas encore la source d'écriture utilisée par ces écrans.</p>
 *
 * <p>Contrairement aux anciens DAO qui avalent les erreurs SQL, cette lecture
 * les propage : l'écran conserve ses anciennes valeurs et signale
 * « Mise à jour impossible » au lieu d'afficher des zéros trompeurs.</p>
 */
public class DashboardDAO implements DepotDashboard {

    /** Requête du compteur d'adhérents, volontairement testable. */
    public static final String REQUETE_ADHERENTS = "SELECT COUNT(*) FROM v_adherents";

    /** Repli lorsque la vue n'est pas déployée sur l'installation. */
    public static final String REQUETE_ADHERENTS_REPLI = "SELECT COUNT(*) FROM membres";

    private static final String PAIEMENTS_ENCAISSES =
            "UPPER(COALESCE(statut, '')) IN ('VALIDE', 'PAYE')";

    /** Revenu total à partir de la table des règlements réellement alimentée. */
    public static final String REQUETE_REVENUS_PERIODE =
            "SELECT COALESCE(SUM(montant), 0) FROM paiements "
                    + "WHERE " + PAIEMENTS_ENCAISSES
                    + " AND date_paiement >= ? AND date_paiement < ?";

    /** Répartition utilisant les mêmes statuts encaissés que le total des revenus. */
    public static final String REQUETE_REVENUS_PAR_MODE =
            "SELECT mode_paiement, COUNT(*) AS nombre, "
                    + "COALESCE(SUM(montant), 0) AS total FROM paiements "
                    + "WHERE " + PAIEMENTS_ENCAISSES
                    + " GROUP BY mode_paiement ORDER BY total DESC";

    private static final String OCCUPE =
            "COALESCE(i.statut, 'CONFIRMEE') NOT IN ('ANNULEE', 'ATTENTE')";

    @Override
    public int compterAdherents() {
        try (Connection cnx = ConnectionManager.obtenirConnexion()) {
            try {
                return compter(cnx, REQUETE_ADHERENTS);
            } catch (SQLException vueAbsente) {
                // Une installation ancienne n'a pas encore la vue : le nombre
                // de lignes de membres reste la même population.
                return compter(cnx, REQUETE_ADHERENTS_REPLI);
            }
        } catch (SQLException e) {
            throw new DatabaseException("Impossible de compter les adhérents.", e);
        }
    }

    @Override
    public int compterInscriptions(LocalDate debut, LocalDate finExclue) {
        String sql = "SELECT COUNT(*) FROM membres "
                + "WHERE date_inscription >= ? AND date_inscription < ?";
        try (Connection cnx = ConnectionManager.obtenirConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(debut));
            ps.setDate(2, Date.valueOf(finExclue));
            return lireEntier(ps);
        } catch (SQLException e) {
            throw new DatabaseException("Impossible de compter les inscriptions.", e);
        }
    }

    @Override
    public int compterSeances(LocalDate jour) {
        String sql = "SELECT COUNT(*) FROM seances WHERE date_seance = ? AND annulee = 0";
        try (Connection cnx = ConnectionManager.obtenirConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(jour));
            return lireEntier(ps);
        } catch (SQLException e) {
            throw new DatabaseException("Impossible de compter les séances du jour.", e);
        }
    }

    @Override
    public List<DashboardData.SeanceJour> listerSeances(LocalDate jour) {
        String sql = "SELECT s.id, s.heure_debut, s.nom, s.salle, s.capacite, "
                + "c.nom AS nom_coach, c.prenom AS prenom_coach, "
                + "(SELECT COUNT(*) FROM inscriptions_seances i "
                + " WHERE i.seance_id = s.id AND " + OCCUPE + ") AS inscrits "
                + "FROM seances s LEFT JOIN coachs c ON c.id = s.coach_id "
                + "WHERE s.date_seance = ? AND s.annulee = 0 "
                + "ORDER BY CASE WHEN TIMESTAMP(s.date_seance, s.heure_debut) >= NOW() THEN 0 ELSE 1 END, "
                + "CASE WHEN TIMESTAMP(s.date_seance, s.heure_debut) >= NOW() "
                + "THEN s.heure_debut END ASC, "
                + "s.heure_debut DESC, s.nom";
        List<DashboardData.SeanceJour> seances = new ArrayList<>();
        try (Connection cnx = ConnectionManager.obtenirConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(jour));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    seances.add(new DashboardData.SeanceJour(
                            rs.getInt("id"),
                            lireHeure(rs.getTime("heure_debut")),
                            texte(rs.getString("nom")),
                            nomCoach(rs.getString("prenom_coach"),
                                    rs.getString("nom_coach")),
                            texte(rs.getString("salle")),
                            rs.getInt("inscrits"),
                            rs.getInt("capacite")));
                }
            }
            return seances;
        } catch (SQLException e) {
            throw new DatabaseException("Impossible de lire les séances du jour.", e);
        }
    }

    @Override
    public DashboardData.ProchaineSeance prochaineSeance(LocalDateTime maintenant) {
        String sql = "SELECT nom, date_seance, heure_debut FROM seances "
                + "WHERE annulee = 0 "
                + "AND (date_seance > ? OR (date_seance = ? AND heure_debut >= ?)) "
                + "ORDER BY date_seance, heure_debut LIMIT 1";
        LocalDate jour = maintenant.toLocalDate();
        try (Connection cnx = ConnectionManager.obtenirConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(jour));
            ps.setDate(2, Date.valueOf(jour));
            ps.setTime(3, Time.valueOf(maintenant.toLocalTime()));
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                return new DashboardData.ProchaineSeance(
                        rs.getDate("date_seance").toLocalDate(),
                        lireHeure(rs.getTime("heure_debut")),
                        texte(rs.getString("nom")));
            }
        } catch (SQLException e) {
            throw new DatabaseException("Impossible de lire la prochaine séance.", e);
        }
    }

    @Override
    public int compterCoachs() {
        return compterSimple("SELECT COUNT(*) FROM coachs", "les coachs");
    }

    @Override
    public int compterCoachsDisponibles() {
        return compterSimple(
                "SELECT COUNT(*) FROM coachs WHERE UPPER(disponibilite) = 'DISPONIBLE'",
                "les coachs disponibles");
    }

    @Override
    public double revenusPeriode(LocalDate debut, LocalDate finExclue) {
        try (Connection cnx = ConnectionManager.obtenirConnexion();
             PreparedStatement ps = cnx.prepareStatement(REQUETE_REVENUS_PERIODE)) {
            ps.setDate(1, Date.valueOf(debut));
            ps.setDate(2, Date.valueOf(finExclue));
            return lireMontant(ps);
        } catch (SQLException e) {
            throw new DatabaseException("Impossible de calculer les revenus.", e);
        }
    }

    @Override
    public List<DashboardData.RepartitionAbonnement> repartitionAbonnements() {
        String sql = "SELECT COALESCE(NULLIF(TRIM(type), ''), 'Autre') AS type, "
                + "COUNT(*) AS nombre FROM abonnements "
                + "GROUP BY COALESCE(NULLIF(TRIM(type), ''), 'Autre') "
                + "ORDER BY nombre DESC, type";
        List<DashboardData.RepartitionAbonnement> resultats = new ArrayList<>();
        try (Connection cnx = ConnectionManager.obtenirConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                resultats.add(new DashboardData.RepartitionAbonnement(
                        texte(rs.getString("type")), rs.getInt("nombre")));
            }
            return resultats;
        } catch (SQLException e) {
            throw new DatabaseException(
                    "Impossible de lire la répartition des abonnements.", e);
        }
    }

    @Override
    public DashboardData.StatistiquesAbonnements statistiquesAbonnements() {
        String sql = "SELECT COUNT(*) AS total, "
                + "SUM(CASE WHEN UPPER(COALESCE(statut, '')) = 'SUSPENDU' "
                + "         THEN 1 ELSE 0 END) AS suspendus, "
                + "SUM(CASE WHEN UPPER(COALESCE(statut, '')) <> 'SUSPENDU' "
                + "          AND (UPPER(COALESCE(statut, '')) = 'EXPIRE' "
                + "               OR (date_fin IS NOT NULL AND date_fin < CURDATE())) "
                + "         THEN 1 ELSE 0 END) AS expires, "
                + "SUM(CASE WHEN UPPER(COALESCE(statut, '')) <> 'SUSPENDU' "
                + "          AND UPPER(COALESCE(statut, '')) <> 'EXPIRE' "
                + "          AND date_fin IS NOT NULL AND date_fin >= CURDATE() "
                + "          AND DATEDIFF(date_fin, CURDATE()) <= 7 "
                + "         THEN 1 ELSE 0 END) AS a_renouveler "
                + "FROM abonnements";
        try (Connection cnx = ConnectionManager.obtenirConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            if (!rs.next()) {
                return new DashboardData.StatistiquesAbonnements(0, 0, 0, 0);
            }
            int total = rs.getInt("total");
            int suspendus = rs.getInt("suspendus");
            int expires = rs.getInt("expires");
            int aRenouveler = rs.getInt("a_renouveler");
            int actifs = Math.max(0, total - suspendus - expires - aRenouveler);
            return new DashboardData.StatistiquesAbonnements(
                    total, actifs, aRenouveler, expires);
        } catch (SQLException e) {
            throw new DatabaseException(
                    "Impossible de compter les abonnements.", e);
        }
    }

    @Override
    public List<DashboardData.RenouvellementAbonnement> abonnementsARenouveler(int limite) {
        String sql = "SELECT m.numero_membre, m.nom, m.prenom, a.type, a.date_fin, "
                + "DATEDIFF(a.date_fin, CURDATE()) AS jours_restants "
                + "FROM abonnements a JOIN membres m ON m.id = a.membre_id "
                + "WHERE UPPER(COALESCE(a.statut, '')) = 'ACTIF' "
                + "AND a.date_fin BETWEEN CURDATE() AND DATE_ADD(CURDATE(), INTERVAL 7 DAY) "
                + "ORDER BY jours_restants, m.nom LIMIT ?";
        List<DashboardData.RenouvellementAbonnement> resultats = new ArrayList<>();
        try (Connection cnx = ConnectionManager.obtenirConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setInt(1, Math.max(1, limite));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    resultats.add(new DashboardData.RenouvellementAbonnement(
                            texte(rs.getString("numero_membre")),
                            texte(rs.getString("prenom")),
                            texte(rs.getString("nom")),
                            texte(rs.getString("type")),
                            rs.getDate("date_fin") == null
                                    ? null : rs.getDate("date_fin").toLocalDate(),
                            rs.getInt("jours_restants")));
                }
            }
            return resultats;
        } catch (SQLException e) {
            throw new DatabaseException(
                    "Impossible de lire les abonnements à renouveler.", e);
        }
    }

    @Override
    public List<DashboardData.RevenuParMode> revenusParMode() {
        List<DashboardData.RevenuParMode> resultats = new ArrayList<>();
        try (Connection cnx = ConnectionManager.obtenirConnexion();
             PreparedStatement ps = cnx.prepareStatement(REQUETE_REVENUS_PAR_MODE);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                resultats.add(new DashboardData.RevenuParMode(
                        texte(rs.getString("mode_paiement")),
                        rs.getInt("nombre"),
                        rs.getDouble("total")));
            }
            return resultats;
        } catch (SQLException e) {
            throw new DatabaseException(
                    "Impossible de lire les revenus par mode de paiement.", e);
        }
    }

    @Override
    public List<DashboardData.PaiementRecent> derniersPaiements(int limite) {
        String sql = "SELECT p.montant, p.date_paiement, p.mode_paiement, p.statut, "
                + "COALESCE(m.prenom, '') AS prenom, COALESCE(m.nom, '') AS nom "
                + "FROM paiements p JOIN membres m ON m.id = p.membre_id "
                + "ORDER BY p.date_paiement DESC, p.id DESC LIMIT ?";
        List<DashboardData.PaiementRecent> resultats = new ArrayList<>();
        try (Connection cnx = ConnectionManager.obtenirConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setInt(1, Math.max(1, limite));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    resultats.add(new DashboardData.PaiementRecent(
                            texte(rs.getString("prenom")),
                            texte(rs.getString("nom")),
                            texte(rs.getString("mode_paiement")),
                            rs.getTimestamp("date_paiement") == null ? null
                                    : rs.getTimestamp("date_paiement").toLocalDateTime(),
                            rs.getDouble("montant"),
                            texte(rs.getString("statut"))));
                }
            }
            return resultats;
        } catch (SQLException e) {
            throw new DatabaseException(
                    "Impossible de lire les derniers paiements.", e);
        }
    }

    @Override
    public List<DashboardData.AdherentRecent> derniersAdherents(int limite) {
        String sql = "SELECT m.id, m.numero_membre, m.nom, m.prenom, m.telephone, "
                + "m.email, m.photo, m.date_inscription, m.statut, "
                + "a.type AS type_abonnement, a.date_fin AS date_fin_abonnement, "
                + "a.statut AS statut_abonnement "
                + "FROM membres m "
                + "LEFT JOIN abonnements a ON a.id = ("
                + "  SELECT a2.id FROM abonnements a2 WHERE a2.membre_id = m.id "
                + "  AND UPPER(COALESCE(a2.statut, '')) = 'ACTIF' "
                + "  ORDER BY a2.date_fin DESC LIMIT 1) "
                + "ORDER BY m.date_inscription DESC, m.id DESC LIMIT ?";
        List<DashboardData.AdherentRecent> resultats = new ArrayList<>();
        try (Connection cnx = ConnectionManager.obtenirConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setInt(1, Math.max(1, limite));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    resultats.add(new DashboardData.AdherentRecent(
                            rs.getInt("id"),
                            texte(rs.getString("numero_membre")),
                            texte(rs.getString("prenom")),
                            texte(rs.getString("nom")),
                            texte(rs.getString("telephone")),
                            texte(rs.getString("email")),
                            rs.getString("photo"),
                            texte(rs.getString("type_abonnement")),
                            rs.getDate("date_fin_abonnement") == null ? null
                                    : rs.getDate("date_fin_abonnement").toLocalDate(),
                            texte(rs.getString("statut_abonnement")),
                            texte(rs.getString("statut")),
                            rs.getDate("date_inscription") == null ? null
                                    : rs.getDate("date_inscription").toLocalDate()));
                }
            }
            return resultats;
        } catch (SQLException e) {
            throw new DatabaseException(
                    "Impossible de lire les derniers adhérents.", e);
        }
    }

    private int compterSimple(String sql, String libelle) {
        try (Connection cnx = ConnectionManager.obtenirConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql)) {
            return lireEntier(ps);
        } catch (SQLException e) {
            throw new DatabaseException("Impossible de compter " + libelle + ".", e);
        }
    }

    private static int compter(Connection cnx, String sql) throws SQLException {
        try (PreparedStatement ps = cnx.prepareStatement(sql)) {
            return lireEntier(ps);
        }
    }

    private static int lireEntier(PreparedStatement ps) throws SQLException {
        try (ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }

    private static double lireMontant(PreparedStatement ps) throws SQLException {
        try (ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getDouble(1) : 0d;
        }
    }

    private static LocalTime lireHeure(Time heure) {
        return heure == null ? null : heure.toLocalTime();
    }

    private static String nomCoach(String prenom, String nom) {
        String p = texte(prenom);
        String n = texte(nom);
        String complet = (p + " " + n).trim();
        return complet.isEmpty() ? "Coach non affecté" : complet;
    }

    private static String texte(String valeur) {
        return valeur == null ? "" : valeur.trim();
    }
}
