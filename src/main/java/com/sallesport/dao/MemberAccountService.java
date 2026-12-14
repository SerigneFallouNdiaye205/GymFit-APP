package com.sallesport.dao;

import com.sallesport.database.ConnectionManager;
import com.sallesport.exception.AppException;
import com.sallesport.exception.DatabaseException;
import com.sallesport.model.Abonnement;
import com.sallesport.model.LigneSeance;
import com.sallesport.model.Paiement;
import com.sallesport.model.Seance;
import com.sallesport.security.AuthorizationService;
import com.sallesport.security.MemberIdentity;
import com.sallesport.shared.enums.Permission;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Time;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Lectures des inscriptions et données de compte du seul membre connecté. */
public class MemberAccountService {

    public record Reservation(Seance seance, int inscriptionId, String statut) {
    }

    private final SeanceDAO seanceDAO = new SeanceDAO();

    public List<Abonnement> lireMesAbonnements() {
        AuthorizationService.exiger(Permission.SUBSCRIPTION_READ);
        String sql = "SELECT a.* FROM abonnements a JOIN membres m ON m.id=a.membre_id "
                + "WHERE BINARY m.numero_membre=BINARY ? ORDER BY a.date_debut DESC, a.id DESC";
        try (Connection cnx = ConnectionManager.obtenirConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setString(1, MemberIdentity.numeroMembreCourant());
            try (ResultSet rs = ps.executeQuery()) {
                List<Abonnement> abonnements = new ArrayList<>();
                while (rs.next()) {
                    Abonnement abonnement = new Abonnement();
                    abonnement.setId(rs.getInt("id"));
                    abonnement.setMembreId(rs.getInt("membre_id"));
                    abonnement.setType(rs.getString("type"));
                    abonnement.setPrix(rs.getDouble("prix"));
                    abonnement.setDateDebut(rs.getDate("date_debut").toLocalDate());
                    abonnement.setDateFin(rs.getDate("date_fin").toLocalDate());
                    abonnement.setStatut(rs.getString("statut"));
                    abonnement.setStatut(abonnement.getStatutEffectif(LocalDate.now()));
                    abonnements.add(abonnement);
                }
                return List.copyOf(abonnements);
            }
        } catch (AppException e) {
            throw e;
        } catch (SQLException e) {
            throw new DatabaseException("La lecture de vos abonnements a échoué.", e);
        }
    }

    public List<Paiement> lireMesPaiements() {
        AuthorizationService.exiger(Permission.PAYMENT_READ);
        String sql = "SELECT p.* FROM paiements p JOIN membres m ON m.id=p.membre_id "
                + "WHERE BINARY m.numero_membre=BINARY ? ORDER BY p.date_paiement DESC";
        try (Connection cnx = ConnectionManager.obtenirConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setString(1, MemberIdentity.numeroMembreCourant());
            try (ResultSet rs = ps.executeQuery()) {
                List<Paiement> paiements = new ArrayList<>();
                while (rs.next()) {
                    Paiement paiement = new Paiement();
                    paiement.setId(rs.getInt("id"));
                    paiement.setMembreId(rs.getInt("membre_id"));
                    paiement.setAbonnementId(rs.getInt("abonnement_id"));
                    paiement.setMontant(rs.getDouble("montant"));
                    Timestamp datePaiement = rs.getTimestamp("date_paiement");
                    paiement.setDatePaiement(datePaiement == null
                            ? null : datePaiement.toLocalDateTime());
                    paiement.setModePaiement(rs.getString("mode_paiement"));
                    paiement.setStatut(rs.getString("statut"));
                    paiement.setReference(rs.getString("reference"));
                    paiements.add(paiement);
                }
                return List.copyOf(paiements);
            }
        } catch (AppException e) {
            throw e;
        } catch (SQLException e) {
            throw new DatabaseException("La lecture de vos paiements a échoué.", e);
        }
    }

    public List<Reservation> lireMesSeances() {
        AuthorizationService.exiger(Permission.PLANNING_READ);
        String sql = "SELECT s.*,c.nom AS nom_coach,c.prenom AS prenom_coach,"
                + "i.id AS inscription_id,i.statut,"
                + "(SELECT COUNT(*) FROM inscriptions_seances i2 WHERE i2.seance_id=s.id "
                + "AND COALESCE(i2.statut,'CONFIRMEE') NOT IN ('ANNULEE','ATTENTE')) AS inscrits,"
                + "(SELECT COUNT(*) FROM inscriptions_seances i2 WHERE i2.seance_id=s.id "
                + "AND i2.statut='ATTENTE') AS en_attente "
                + "FROM inscriptions_seances i JOIN membres m ON m.id=i.membre_id "
                + "JOIN seances s ON s.id=i.seance_id "
                + "JOIN coachs c ON c.id=s.coach_id "
                + "WHERE BINARY m.numero_membre=BINARY ? "
                + "ORDER BY CASE WHEN COALESCE(s.annulee, 0) = 0 "
                + "AND COALESCE(i.statut, '') <> 'ANNULEE' "
                + "AND TIMESTAMP(s.date_seance, s.heure_debut) >= NOW() THEN 0 ELSE 1 END, "
                + "CASE WHEN COALESCE(s.annulee, 0) = 0 "
                + "AND COALESCE(i.statut, '') <> 'ANNULEE' "
                + "AND TIMESTAMP(s.date_seance, s.heure_debut) >= NOW() "
                + "THEN TIMESTAMP(s.date_seance, s.heure_debut) END ASC, "
                + "TIMESTAMP(s.date_seance, s.heure_debut) DESC";
        try (Connection cnx = ConnectionManager.obtenirConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setString(1, MemberIdentity.numeroMembreCourant());
            try (ResultSet rs = ps.executeQuery()) {
                List<Reservation> reservations = new ArrayList<>();
                while (rs.next()) {
                    Seance seance = new Seance();
                    seance.setId(rs.getInt("id"));
                    seance.setCoachId(rs.getInt("coach_id"));
                    seance.setNom(rs.getString("nom"));
                    seance.setType(rs.getString("type_seance"));
                    seance.setNiveau(rs.getString("niveau"));
                    seance.setDateSeance(rs.getDate("date_seance").toLocalDate());
                    Time debut = rs.getTime("heure_debut");
                    Time fin = rs.getTime("heure_fin");
                    seance.setHeureDebut(debut == null ? null : debut.toLocalTime());
                    seance.setHeureFin(fin == null ? null : fin.toLocalTime());
                    seance.setSalle(rs.getString("salle"));
                    seance.setCapacite(rs.getInt("capacite"));
                    seance.setInscrits(rs.getInt("inscrits"));
                    seance.setEnAttente(rs.getInt("en_attente"));
                    seance.setAnnulee(rs.getBoolean("annulee"));
                    seance.setNomCoach(rs.getString("nom_coach"));
                    seance.setPrenomCoach(rs.getString("prenom_coach"));
                    String statut = rs.getString("statut");
                    reservations.add(new Reservation(seance, rs.getInt("inscription_id"),
                            statut == null ? "CONFIRMEE" : statut));
                }
                return List.copyOf(reservations);
            }
        } catch (AppException e) {
            throw e;
        } catch (SQLException e) {
            throw new DatabaseException("La lecture de vos inscriptions aux séances a échoué.", e);
        }
    }

    public List<LigneSeance> listerSeancesAReserver() {
        AuthorizationService.exiger(Permission.PLANNING_READ);
        return seanceDAO.listerPlanningAvenir();
    }

    public SeanceDAO.ResultatInscription reserverSeance(int seanceId) {
        AuthorizationService.exiger(Permission.SESSION_BOOK);
        String numeroMembre = MemberIdentity.numeroMembreCourant();
        int membreId = trouverMembreActif(numeroMembre);
        if (membreId < 0) {
            return new SeanceDAO.ResultatInscription(false, false,
                    "Votre dossier adhérent n'est pas actif. Contactez l'accueil.");
        }
        return seanceDAO.inscrire(seanceId, membreId);
    }

    public SeanceDAO.Retrait annulerMaReservation(int inscriptionId) {
        AuthorizationService.exiger(Permission.SESSION_BOOK);
        return seanceDAO.desinscrireMembre(MemberIdentity.numeroMembreCourant(), inscriptionId);
    }

    private int trouverMembreActif(String numeroMembre) {
        String sql = "SELECT id FROM membres WHERE BINARY numero_membre=BINARY ? AND statut='ACTIF'";
        try (Connection cnx = ConnectionManager.obtenirConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setString(1, numeroMembre);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt("id") : -1;
            }
        } catch (AppException e) {
            throw e;
        } catch (SQLException e) {
            throw new DatabaseException("La vérification de votre dossier adhérent a échoué.", e);
        }
    }
}
