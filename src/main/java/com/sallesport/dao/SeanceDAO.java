package com.sallesport.dao;

import com.sallesport.database.ConnectionManager;
import com.sallesport.model.LigneSeance;
import com.sallesport.model.Seance;
import com.sallesport.model.SeanceSaisie;
import com.sallesport.database.TransactionManager;
import com.sallesport.exception.AppException;
import com.sallesport.exception.DatabaseException;
import com.sallesport.util.ConnexionBD;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Time;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

public class SeanceDAO {

    private static final DateTimeFormatter JOUR = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    /** Inscription qui occupe une place : ni annulée, ni en liste d'attente. */
    private static final String OCCUPE = "COALESCE(i.statut, 'CONFIRMEE') NOT IN ('ANNULEE', 'ATTENTE')";

    public record CoachChoix(int id, String nomComplet, String specialite) {
        public CoachChoix(int id, String nomComplet) {
            this(id, nomComplet, "");
        }

        @Override
        public String toString() {
            return specialite == null || specialite.isBlank()
                    ? nomComplet : nomComplet + " · " + specialite;
        }
    }

    public record MembreChoix(int id, String nomComplet) {
        @Override
        public String toString() {
            return nomComplet;
        }
    }

    /** statut : CONFIRMEE, PRESENT, ABSENT ou ATTENTE. */
    public record Participant(int inscriptionId, int membreId, String nomComplet, String numeroMembre,
                              String statut) {
    }

    public record ResultatInscription(boolean succes, boolean enAttente, String message) {
    }

    /** promu : nom de l'adhérent passé de la liste d'attente à inscrit (ou null). */
    public record Retrait(boolean succes, String promu) {
    }

    // ------------------------------------------------------------ lecture

    /** Ancienne liste simple, conservée pour les autres écrans qui l'utilisent. */
    public List<Seance> listerTout() {
        return listerTout(null);
    }

    /** Liste les séances d'un seul coach, sans charger le planning des autres coachs. */
    public List<Seance> listerPourCoach(int coachId) {
        return listerTout(coachId);
    }

    private List<Seance> listerTout(Integer coachId) {
        List<Seance> seances = new ArrayList<>();
        String sql = "SELECT s.*, c.nom AS nom_coach, c.prenom AS prenom_coach "
                + "FROM seances s JOIN coachs c ON c.id = s.coach_id "
                + (coachId == null ? "" : "WHERE s.coach_id = ? "
                        + "AND LOWER(TRIM(COALESCE(c.specialite, ''))) "
                        + "= LOWER(TRIM(COALESCE(s.type_seance, ''))) ")
                + "ORDER BY CASE WHEN COALESCE(s.annulee, 0) = 0 "
                + "AND TIMESTAMP(s.date_seance, s.heure_debut) >= NOW() THEN 0 ELSE 1 END, "
                + "CASE WHEN COALESCE(s.annulee, 0) = 0 "
                + "AND TIMESTAMP(s.date_seance, s.heure_debut) >= NOW() "
                + "THEN TIMESTAMP(s.date_seance, s.heure_debut) END ASC, "
                + "TIMESTAMP(s.date_seance, s.heure_debut) DESC";
        try (Connection cnx = ConnexionBD.getConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql)) {
            if (coachId != null) {
                ps.setInt(1, coachId);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Seance s = new Seance();
                    s.setId(rs.getInt("id"));
                    s.setCoachId(rs.getInt("coach_id"));
                    s.setNom(rs.getString("nom"));
                    s.setDateSeance(rs.getDate("date_seance").toLocalDate());
                    s.setHeureDebut(rs.getTime("heure_debut").toLocalTime());
                    s.setHeureFin(rs.getTime("heure_fin").toLocalTime());
                    s.setSalle(rs.getString("salle"));
                    s.setCapacite(rs.getInt("capacite"));
                    s.setNomCoach(rs.getString("nom_coach"));
                    s.setPrenomCoach(rs.getString("prenom_coach"));
                    seances.add(s);
                }
            }
        } catch (SQLException e) {
            System.err.println("Erreur liste séances : " + e.getMessage());
        }
        return seances;
    }

    public List<LigneSeance> listerPlanning() {
        return listerPlanning(null);
    }

    /** Planning restreint aux séances d'un coach. */
    public List<LigneSeance> listerPlanningCoach(Integer coachId) {
        return listerPlanning(coachId);
    }

    public List<LigneSeance> listerPlanningAvenir() {
        try (Connection cnx = ConnectionManager.obtenirConnexion()) {
            LocalDateTime maintenant = LocalDateTime.now();
            return listerPlanning(cnx, null).stream()
                    .filter(seance -> !seance.isAnnulee())
                    .filter(seance -> maintenant.isBefore(
                            LocalDateTime.of(seance.getDateSeance(), seance.getHeureDebut())))
                    .toList();
        } catch (AppException e) {
            throw e;
        } catch (SQLException e) {
            throw new DatabaseException("La lecture du planning des séances a échoué.", e);
        }
    }

    private List<LigneSeance> listerPlanning(Integer coachId) {
        List<LigneSeance> lignes = new ArrayList<>();
        try (Connection cnx = ConnexionBD.getConnexion()) {
            return listerPlanning(cnx, coachId);
        } catch (SQLException e) {
            System.err.println("Erreur planning séances : " + e.getMessage());
            return lignes;
        }
    }

    private List<LigneSeance> listerPlanning(Connection cnx, Integer coachId) throws SQLException {
        List<LigneSeance> lignes = new ArrayList<>();
        String sql = "SELECT s.id, s.coach_id, s.nom, s.type_seance, s.niveau, s.date_seance, s.heure_debut, "
                + "s.heure_fin, s.salle, s.capacite, s.annulee, c.nom AS nom_coach, c.prenom AS prenom_coach, "
                + "(SELECT COUNT(*) FROM inscriptions_seances i WHERE i.seance_id = s.id AND " + OCCUPE + ") AS inscrits, "
                + "(SELECT COUNT(*) FROM inscriptions_seances i WHERE i.seance_id = s.id AND i.statut = 'ATTENTE') AS attente "
                + "FROM seances s JOIN coachs c ON c.id = s.coach_id "
                + (coachId == null ? "" : "WHERE s.coach_id = ? "
                        + "AND LOWER(TRIM(COALESCE(c.specialite, ''))) "
                        + "= LOWER(TRIM(COALESCE(s.type_seance, ''))) ")
                + "ORDER BY CASE WHEN COALESCE(s.annulee, 0) = 0 "
                + "AND TIMESTAMP(s.date_seance, s.heure_debut) >= NOW() THEN 0 ELSE 1 END, "
                + "CASE WHEN COALESCE(s.annulee, 0) = 0 "
                + "AND TIMESTAMP(s.date_seance, s.heure_debut) >= NOW() "
                + "THEN TIMESTAMP(s.date_seance, s.heure_debut) END ASC, "
                + "TIMESTAMP(s.date_seance, s.heure_debut) DESC";
        try (PreparedStatement ps = cnx.prepareStatement(sql)) {
            if (coachId != null) {
                ps.setInt(1, coachId);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    lignes.add(new LigneSeance(rs.getInt("id"), rs.getInt("coach_id"), rs.getString("nom"),
                            rs.getString("type_seance"), rs.getString("niveau"),
                            rs.getString("prenom_coach") + " " + rs.getString("nom_coach"),
                            rs.getDate("date_seance").toLocalDate(), rs.getTime("heure_debut").toLocalTime(),
                            rs.getTime("heure_fin").toLocalTime(), rs.getString("salle"), rs.getInt("capacite"),
                            rs.getInt("inscrits"), rs.getInt("attente"), rs.getBoolean("annulee")));
                }
            }
        }
        return lignes;
    }

    public List<CoachChoix> listerCoachs() {
        List<CoachChoix> coachs = new ArrayList<>();
        String sql = "SELECT id, nom, prenom, specialite FROM coachs ORDER BY nom, prenom";
        try (Connection cnx = ConnexionBD.getConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                 coachs.add(new CoachChoix(rs.getInt("id"),
                         rs.getString("prenom") + " " + rs.getString("nom"),
                         rs.getString("specialite")));
            }
        } catch (SQLException e) {
            throw new DatabaseException("La liste des coachs n'a pas pu être chargée.", e);
        }
        return coachs;
    }

    /**
     * Fiche coach reliée au compte connecté.
     *
     * @param identifiant nom de compte ({@code utilisateurs.username})
     * @return l'id du coach, ou null si le compte n'est relié à aucune fiche coach
     */
    public Integer trouverCoachId(String identifiant) {
        if (identifiant == null || identifiant.isBlank()) {
            return null;
        }
        String sql = "SELECT cu.coach_id FROM coach_utilisateurs cu "
                + "JOIN utilisateurs u ON u.id = cu.utilisateur_id WHERE u.username = ?";
        try (Connection cnx = ConnexionBD.getConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setString(1, identifiant);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                int coachId = rs.getInt("coach_id");
                return rs.wasNull() ? null : coachId;
            }
        } catch (SQLException e) {
            System.err.println("Erreur recherche coach : " + e.getMessage());
            return null;
        }
    }

    /** @return le nombre d'adhérents actifs affectés à ce coach (0 si la table n'est pas joignable) */
    public int compterAdherentsSuivis(int coachId) {
        String sql = "SELECT COUNT(*) FROM coach_membres cm JOIN membres m ON m.id = cm.membre_id "
                + "WHERE cm.coach_id = ? AND cm.actif = 1";
        try (Connection cnx = ConnexionBD.getConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setInt(1, coachId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (SQLException e) {
            System.err.println("Erreur adhérents suivis : " + e.getMessage());
            return 0;
        }
    }

    // ----------------------------------------------------------- conflits

    /** @return un message prêt à afficher, ou null s'il n'y a aucun conflit */
    public String trouverConflit(LocalDate date, LocalTime debut, LocalTime fin,
                                 int coachId, String salle, int idExclu) {
        try (Connection cnx = ConnexionBD.getConnexion()) {
            return conflit(cnx, date, debut, fin, coachId, salle, idExclu);
        } catch (SQLException e) {
            System.err.println("Erreur vérification conflit : " + e.getMessage());
            return "Vérification impossible : la base de données ne répond pas.";
        }
    }

    private String conflit(Connection cnx, LocalDate date, LocalTime debut, LocalTime fin,
                           int coachId, String salle, int idExclu) throws SQLException {
        String sql = "SELECT coach_id, nom FROM seances WHERE date_seance = ? AND heure_debut < ? "
                + "AND heure_fin > ? AND annulee = 0 AND id <> ? AND (coach_id = ? OR salle = ?) LIMIT 1";
        try (PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(date));
            ps.setTime(2, Time.valueOf(fin));
            ps.setTime(3, Time.valueOf(debut));
            ps.setInt(4, idExclu);
            ps.setInt(5, coachId);
            ps.setString(6, salle);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                String autre = rs.getString("nom");
                if (rs.getInt("coach_id") == coachId) {
                    return "Ce coach a déjà la séance « " + autre + " » sur ce créneau.";
                }
                return "La salle « " + salle + " » est déjà occupée par « " + autre + " » sur ce créneau.";
            }
        }
    }

    // ------------------------------------------------------- écriture séance

    private void remplir(PreparedStatement ps, SeanceSaisie s, LocalDate jour) throws SQLException {
        ps.setInt(1, s.coachId());
        ps.setString(2, s.nom());
        ps.setString(3, s.type());
        ps.setString(4, s.niveau());
        ps.setDate(5, Date.valueOf(jour));
        ps.setTime(6, Time.valueOf(s.debut()));
        ps.setTime(7, Time.valueOf(s.fin()));
        ps.setString(8, s.salle());
        ps.setInt(9, s.capacite());
    }

    /**
     * Crée la séance, répétée chaque semaine si semaines > 1 (tout ou rien).
     *
     * @return null si tout est enregistré, sinon le message d'erreur
     */
    public String creer(SeanceSaisie s, int semaines) {
        String sql = "INSERT INTO seances (coach_id, nom, type_seance, niveau, date_seance, heure_debut, "
                + "heure_fin, salle, capacite) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";
        Connection cnx = null;
        try {
            cnx = ConnexionBD.getConnexion();
            cnx.setAutoCommit(false);
            if (!coachCorrespondSpecialite(cnx, s.coachId(), s.type())) {
                cnx.rollback();
                return messageSpecialite(s.type());
            }
            for (int k = 0; k < Math.max(1, semaines); k++) {
                LocalDate jour = s.date().plusWeeks(k);
                String conflit = conflit(cnx, jour, s.debut(), s.fin(), s.coachId(), s.salle(), 0);
                if (conflit != null) {
                    cnx.rollback();
                    return (k == 0 ? "" : "Le " + jour.format(JOUR) + " : ") + conflit;
                }
                try (PreparedStatement ps = cnx.prepareStatement(sql)) {
                    remplir(ps, s, jour);
                    ps.executeUpdate();
                }
            }
            cnx.commit();
            return null;
        } catch (SQLException e) {
            retourArriere(cnx);
            System.err.println("Erreur création séance : " + e.getMessage());
            return "L'enregistrement a échoué : " + e.getMessage();
        } finally {
            fermer(cnx);
        }
    }

    /** @return null si la séance est modifiée, sinon le message d'erreur */
    public String modifier(int id, SeanceSaisie s) {
        String sql = "UPDATE seances SET coach_id = ?, nom = ?, type_seance = ?, niveau = ?, date_seance = ?, "
                + "heure_debut = ?, heure_fin = ?, salle = ?, capacite = ? WHERE id = ?";
        try (Connection cnx = ConnexionBD.getConnexion()) {
            if (!coachCorrespondSpecialite(cnx, s.coachId(), s.type())) {
                return messageSpecialite(s.type());
            }
            String conflit = conflit(cnx, s.date(), s.debut(), s.fin(), s.coachId(), s.salle(), id);
            if (conflit != null) {
                return conflit;
            }
            int inscrits = compterInscrits(cnx, id);
            if (s.capacite() < inscrits) {
                return "La capacité ne peut pas être inférieure au nombre d'inscrits (" + inscrits + ").";
            }
            try (PreparedStatement ps = cnx.prepareStatement(sql)) {
                remplir(ps, s, s.date());
                ps.setInt(10, id);
                ps.executeUpdate();
            }
            return null;
        } catch (SQLException e) {
            System.err.println("Erreur modification séance : " + e.getMessage());
            return "La modification a échoué : " + e.getMessage();
        }
    }

    private boolean coachCorrespondSpecialite(Connection cnx, int coachId, String typeSeance)
            throws SQLException {
        String sql = "SELECT 1 FROM coachs WHERE id = ? "
                + "AND LOWER(TRIM(COALESCE(specialite, ''))) = LOWER(TRIM(COALESCE(?, '')))";
        try (PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setInt(1, coachId);
            ps.setString(2, typeSeance);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    private static String messageSpecialite(String typeSeance) {
        return "Le coach choisi doit avoir la spécialité « " + typeSeance + " » pour cette séance.";
    }

    private int compterInscrits(Connection cnx, int seanceId) throws SQLException {
        String sql = "SELECT COUNT(*) FROM inscriptions_seances i WHERE i.seance_id = ? AND " + OCCUPE;
        try (PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setInt(1, seanceId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    /** Annule la séance : elle reste dans l'historique mais n'accepte plus d'inscription. */
    public boolean annuler(int id) {
        return executerMiseAJour("UPDATE seances SET annulee = 1 WHERE id = ?", id);
    }

    public boolean supprimer(int id) {
        return executerMiseAJour("DELETE FROM seances WHERE id = ?", id);
    }

    private boolean executerMiseAJour(String sql, int id) {
        try (Connection cnx = ConnexionBD.getConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setInt(1, id);
            return ps.executeUpdate() == 1;
        } catch (SQLException e) {
            System.err.println("Erreur séance : " + e.getMessage());
            return false;
        }
    }

    // ------------------------------------------------------- inscriptions

    public List<Participant> listerParticipants(int seanceId) {
        List<Participant> participants = new ArrayList<>();
        String sql = "SELECT i.id, i.membre_id, i.statut, m.nom, m.prenom, m.numero_membre "
                + "FROM inscriptions_seances i JOIN membres m ON m.id = i.membre_id "
                + "WHERE i.seance_id = ? AND COALESCE(i.statut, 'CONFIRMEE') <> 'ANNULEE' "
                + "ORDER BY (i.statut = 'ATTENTE'), i.date_inscription, i.id";
        try (Connection cnx = ConnexionBD.getConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setInt(1, seanceId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String statut = rs.getString("statut");
                    participants.add(new Participant(rs.getInt("id"), rs.getInt("membre_id"),
                            rs.getString("prenom") + " " + rs.getString("nom"), rs.getString("numero_membre"),
                            statut == null ? "CONFIRMEE" : statut));
                }
            }
        } catch (SQLException e) {
            System.err.println("Erreur participants : " + e.getMessage());
        }
        return participants;
    }

    /** Adhérents actifs pas encore inscrits (ni en attente) à cette séance. */
    public List<MembreChoix> listerMembresDisponibles(int seanceId) {
        List<MembreChoix> membres = new ArrayList<>();
        String sql = "SELECT id, nom, prenom, numero_membre FROM membres WHERE statut = 'ACTIF' "
                + "AND id NOT IN (SELECT membre_id FROM inscriptions_seances WHERE seance_id = ? "
                + "AND COALESCE(statut, 'CONFIRMEE') <> 'ANNULEE') ORDER BY nom, prenom";
        try (Connection cnx = ConnexionBD.getConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setInt(1, seanceId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    membres.add(new MembreChoix(rs.getInt("id"), rs.getString("prenom") + " "
                            + rs.getString("nom") + " (" + rs.getString("numero_membre") + ")"));
                }
            }
        } catch (SQLException e) {
            System.err.println("Erreur liste adhérents : " + e.getMessage());
        }
        return membres;
    }

    private static ResultatInscription echec(String message) {
        return new ResultatInscription(false, false, message);
    }

    /**
     * Inscrit un adhérent : refuse si la séance est annulée ou terminée, si l'adhérent est déjà
     * inscrit ou n'a pas d'abonnement actif. Si la séance est complète, il passe en liste d'attente.
     */
    public ResultatInscription inscrire(int seanceId, int membreId) {
        return TransactionManager.executer(cnx -> {
            int capacite;
            boolean annulee;
            LocalDateTime debut;
            try (PreparedStatement ps = cnx.prepareStatement(
                    "SELECT capacite, annulee, date_seance, heure_debut FROM seances WHERE id = ? FOR UPDATE")) {
                ps.setInt(1, seanceId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        return echec("Séance introuvable.");
                    }
                    capacite = rs.getInt("capacite");
                    annulee = rs.getBoolean("annulee");
                    debut = LocalDateTime.of(rs.getDate("date_seance").toLocalDate(),
                            rs.getTime("heure_debut").toLocalTime());
                }
            }
            if (annulee) {
                return echec("Cette séance est annulée.");
            }
            if (!LocalDateTime.now().isBefore(debut)) {
                return echec("Les réservations sont fermées : la séance a commencé.");
            }
            try (PreparedStatement ps = cnx.prepareStatement(
                    "SELECT statut FROM membres WHERE id = ?")) {
                ps.setInt(1, membreId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next() || !"ACTIF".equalsIgnoreCase(rs.getString("statut"))) {
                        return echec("Cet adhérent n'est pas actif.");
                    }
                }
            }
            try (PreparedStatement ps = cnx.prepareStatement("SELECT COUNT(*) FROM inscriptions_seances "
                    + "WHERE seance_id = ? AND membre_id = ? AND COALESCE(statut, 'CONFIRMEE') <> 'ANNULEE'")) {
                ps.setInt(1, seanceId);
                ps.setInt(2, membreId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next() && rs.getInt(1) > 0) {
                        return echec("Cet adhérent est déjà inscrit à cette séance.");
                    }
                }
            }
            if (!abonnementActif(cnx, membreId)) {
                return echec("Cet adhérent n'a pas d'abonnement actif.");
            }
            int inscrits;
            try (PreparedStatement ps = cnx.prepareStatement(
                    "SELECT COUNT(*) FROM inscriptions_seances i WHERE i.seance_id = ? AND " + OCCUPE)) {
                ps.setInt(1, seanceId);
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    inscrits = rs.getInt(1);
                }
            }
            boolean complet = inscrits >= capacite;
            try (PreparedStatement ps = cnx.prepareStatement(
                    "INSERT INTO inscriptions_seances (seance_id, membre_id, statut) VALUES (?, ?, ?)")) {
                ps.setInt(1, seanceId);
                ps.setInt(2, membreId);
                ps.setString(3, complet ? "ATTENTE" : "CONFIRMEE");
                ps.executeUpdate();
            }
            if (complet) {
                return new ResultatInscription(true, true,
                        "La séance est complète : l'adhérent est en liste d'attente.");
            }
            return new ResultatInscription(true, false, "Votre place est réservée.");
        });
    }

    /**
     * Règle « abonnement actif » : au moins un abonnement dont la date de fin n'est pas dépassée.
     */
    private boolean abonnementActif(Connection cnx, int membreId) throws SQLException {
        String sql = "SELECT COUNT(*) FROM abonnements WHERE membre_id = ? AND statut = 'ACTIF' "
                + "AND date_debut <= CURDATE() AND date_fin >= CURDATE()";
        try (PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setInt(1, membreId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        }
    }

    /** Retire une inscription ; le premier de la liste d'attente prend sa place. */
    public Retrait desinscrire(int inscriptionId) {
        try {
            return TransactionManager.executer(cnx -> retirerInscription(cnx, inscriptionId, null));
        } catch (AppException e) {
            System.err.println("Erreur désinscription : " + e.getMessage());
            return new Retrait(false, null);
        }
    }

    public Retrait desinscrireMembre(String numeroMembre, int inscriptionId) {
        try {
            return TransactionManager.executer(cnx -> retirerInscription(cnx, inscriptionId, numeroMembre));
        } catch (AppException e) {
            System.err.println("Erreur désinscription membre : " + e.getMessage());
            return new Retrait(false, null);
        }
    }

    private Retrait retirerInscription(Connection cnx, int inscriptionId, String numeroMembre)
            throws SQLException {
        String selection = "SELECT i.seance_id, i.statut, s.date_seance, s.heure_debut, s.annulee "
                + "FROM inscriptions_seances i JOIN membres m ON m.id = i.membre_id "
                + "JOIN seances s ON s.id = i.seance_id WHERE i.id = ?"
                + (numeroMembre == null ? "" : " AND BINARY m.numero_membre = BINARY ?");
        int seanceId;
        String statut;
        LocalDateTime debutSeance;
        boolean annulee;
        try (PreparedStatement ps = cnx.prepareStatement(selection)) {
            ps.setInt(1, inscriptionId);
            if (numeroMembre != null) {
                ps.setString(2, numeroMembre);
            }
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return new Retrait(false, null);
                }
                seanceId = rs.getInt("seance_id");
                statut = rs.getString("statut");
                debutSeance = LocalDateTime.of(rs.getDate("date_seance").toLocalDate(),
                        rs.getTime("heure_debut").toLocalTime());
                annulee = rs.getBoolean("annulee");
            }
        }
        if (numeroMembre != null && (annulee || !LocalDateTime.now().isBefore(debutSeance))) {
            return new Retrait(false, null);
        }
        if (numeroMembre != null
                && !"CONFIRMEE".equals(statut) && !"ATTENTE".equals(statut)) {
            return new Retrait(false, null);
        }
        try (PreparedStatement ps = cnx.prepareStatement(
                "SELECT id FROM seances WHERE id = ? FOR UPDATE")) {
            ps.setInt(1, seanceId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return new Retrait(false, null);
                }
            }
        }
        try (PreparedStatement ps = cnx.prepareStatement("DELETE FROM inscriptions_seances WHERE id = ?")) {
            ps.setInt(1, inscriptionId);
            if (ps.executeUpdate() != 1) {
                return new Retrait(false, null);
            }
        }
        String promu = annulee || !LocalDateTime.now().isBefore(debutSeance)
                || "ATTENTE".equals(statut) ? null : promouvoirPremierEnAttente(cnx, seanceId);
        return new Retrait(true, promu);
    }

    private String promouvoirPremierEnAttente(Connection cnx, int seanceId) throws SQLException {
        int id;
        int membreId;
        String nom;
        String nomSeance;
        LocalDate dateSeance;
        try (PreparedStatement ps = cnx.prepareStatement(
                "SELECT nom, date_seance FROM seances WHERE id = ?")) {
            ps.setInt(1, seanceId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                nomSeance = rs.getString("nom");
                dateSeance = rs.getDate("date_seance").toLocalDate();
            }
        }
        try (PreparedStatement ps = cnx.prepareStatement(
                "SELECT i.id, i.membre_id, m.prenom, m.nom FROM inscriptions_seances i JOIN membres m ON m.id = i.membre_id "
                        + "WHERE i.seance_id = ? AND i.statut = 'ATTENTE' ORDER BY i.date_inscription, i.id LIMIT 1")) {
            ps.setInt(1, seanceId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                id = rs.getInt("id");
                membreId = rs.getInt("membre_id");
                nom = rs.getString("prenom") + " " + rs.getString("nom");
            }
        }
        try (PreparedStatement ps = cnx.prepareStatement(
                "UPDATE inscriptions_seances SET statut = 'CONFIRMEE' WHERE id = ?")) {
            ps.setInt(1, id);
            ps.executeUpdate();
        }
        try (PreparedStatement ps = cnx.prepareStatement(
                "INSERT INTO notifications(utilisateur_id, membre_id, titre, message) "
                        + "SELECT u.id, m.id, ?, ? FROM membres m JOIN utilisateurs u "
                        + "ON BINARY u.numero_membre = BINARY m.numero_membre WHERE m.id = ?")) {
            ps.setString(1, "Place disponible");
            ps.setString(2, "Une place s'est libérée pour « " + nomSeance + " » le "
                    + dateSeance.format(JOUR) + " ; votre inscription est confirmée.");
            ps.setInt(3, membreId);
            ps.executeUpdate();
        }
        return nom;
    }

    /** @param statut PRESENT ou ABSENT */
    public boolean marquerPresence(int inscriptionId, String statut) {
        try (Connection cnx = ConnexionBD.getConnexion();
             PreparedStatement ps = cnx.prepareStatement(
                     "UPDATE inscriptions_seances SET statut = ? WHERE id = ?")) {
            ps.setString(1, statut);
            ps.setInt(2, inscriptionId);
            return ps.executeUpdate() == 1;
        } catch (SQLException e) {
            System.err.println("Erreur présence : " + e.getMessage());
            return false;
        }
    }

    /** @return le nombre d'adhérents marqués présents (les listes d'attente sont ignorées) */
    public int marquerTousPresents(int seanceId) {
        try (Connection cnx = ConnexionBD.getConnexion();
             PreparedStatement ps = cnx.prepareStatement("UPDATE inscriptions_seances SET statut = 'PRESENT' "
                     + "WHERE seance_id = ? AND COALESCE(statut, 'CONFIRMEE') = 'CONFIRMEE'")) {
            ps.setInt(1, seanceId);
            return ps.executeUpdate();
        } catch (SQLException e) {
            System.err.println("Erreur présences : " + e.getMessage());
            return 0;
        }
    }

    // ------------------------------------------------------------ transaction

    private static void retourArriere(Connection cnx) {
        try {
            if (cnx != null) {
                cnx.rollback();
            }
        } catch (SQLException e) {
            System.err.println("Retour arrière impossible : " + e.getMessage());
        }
    }

    private static void fermer(Connection cnx) {
        try {
            if (cnx != null) {
                cnx.setAutoCommit(true);
                cnx.close();
            }
        } catch (SQLException e) {
            System.err.println("Fermeture de connexion : " + e.getMessage());
        }
    }
}
