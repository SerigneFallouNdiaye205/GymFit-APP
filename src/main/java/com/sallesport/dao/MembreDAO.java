package com.sallesport.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.sallesport.exception.DatabaseException;
import com.sallesport.model.Membre;
import com.sallesport.util.ConnexionBD;
import com.sallesport.util.MatriculeUtil;
import com.sallesport.util.QrUtil;

/**
 * DAO pour la table "membres".
 */
public class MembreDAO implements DAO<Membre> {

    // =========================================================
    // AJOUTER
    // =========================================================
    @Override
    public boolean ajouter(Membre m) {

        String sql = "INSERT INTO membres "
                + "(numero_membre, nom, prenom, sexe, date_naissance, "
                + "telephone, email, adresse, objectif, poids, taille, photo, date_inscription, statut, qr_token) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

        try (Connection cnx = ConnexionBD.getConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql)) {

            ps.setString(1, m.getNumeroMembre());
            ps.setString(2, m.getNom());
            ps.setString(3, m.getPrenom());
            ps.setString(4, m.getSexe());

            if (m.getDateNaissance() != null) {
                ps.setDate(5, java.sql.Date.valueOf(m.getDateNaissance()));
            } else {
                ps.setDate(5, null);
            }

            ps.setString(6, m.getTelephone());
            ps.setString(7, m.getEmail());
            ps.setString(8, m.getAdresse());
            ps.setString(9, m.getObjectif());
            if (m.getPoids() != null) {
                ps.setBigDecimal(10, java.math.BigDecimal.valueOf(m.getPoids()));
            } else {
                ps.setNull(10, java.sql.Types.DECIMAL);
            }
            if (m.getTaille() != null) {
                ps.setBigDecimal(11, java.math.BigDecimal.valueOf(m.getTaille()));
            } else {
                ps.setNull(11, java.sql.Types.DECIMAL);
            }
            ps.setString(12, m.getPhoto());

            LocalDate dateInscription =
                    m.getDateInscription() != null
                            ? m.getDateInscription()
                            : LocalDate.now();

            ps.setDate(13, java.sql.Date.valueOf(dateInscription));

            ps.setString(
                    14,
                    m.getStatut() != null
                            ? m.getStatut()
                            : "ACTIF"
            );
            String jeton = m.getQrToken() == null || m.getQrToken().isBlank()
                    ? QrUtil.nouveauJeton()
                    : m.getQrToken();
            ps.setString(15, jeton);

            return ps.executeUpdate() > 0;

        } catch (SQLException e) {
            System.err.println("Erreur ajout membre : " + e.getMessage());
            return false;
        }
    }


    // =========================================================
    // MODIFIER
    // =========================================================
    @Override
    public boolean modifier(Membre m) {

        String sql = "UPDATE membres SET "
                + "numero_membre=?, nom=?, prenom=?, sexe=?, "
                + "date_naissance=?, telephone=?, email=?, adresse=?, "
                + "objectif=?, poids=?, taille=?, photo=?, statut=? "
                + "WHERE id=?";

        try (Connection cnx = ConnexionBD.getConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql)) {

            ps.setString(1, m.getNumeroMembre());
            ps.setString(2, m.getNom());
            ps.setString(3, m.getPrenom());
            ps.setString(4, m.getSexe());

            if (m.getDateNaissance() != null) {
                ps.setDate(5, java.sql.Date.valueOf(m.getDateNaissance()));
            } else {
                ps.setDate(5, null);
            }

            ps.setString(6, m.getTelephone());
            ps.setString(7, m.getEmail());
            ps.setString(8, m.getAdresse());
            ps.setString(9, m.getObjectif());
            if (m.getPoids() != null) {
                ps.setBigDecimal(10, java.math.BigDecimal.valueOf(m.getPoids()));
            } else {
                ps.setNull(10, java.sql.Types.DECIMAL);
            }
            if (m.getTaille() != null) {
                ps.setBigDecimal(11, java.math.BigDecimal.valueOf(m.getTaille()));
            } else {
                ps.setNull(11, java.sql.Types.DECIMAL);
            }
            ps.setString(12, m.getPhoto());
            ps.setString(13, m.getStatut());
            ps.setInt(14, m.getId());

            return ps.executeUpdate() > 0;

        } catch (SQLException e) {
            System.err.println(
                    "Erreur modification membre : "
                    + e.getMessage()
            );
            return false;
        }
    }


    // =========================================================
    // SUPPRIMER
    // =========================================================
    @Override
    public boolean supprimer(int id) {

        String sql = "DELETE FROM membres WHERE id = ?";

        try (Connection cnx = ConnexionBD.getConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql)) {

            ps.setInt(1, id);

            return ps.executeUpdate() > 0;

        } catch (SQLException e) {
            System.err.println(
                    "Erreur suppression membre : "
                    + e.getMessage()
            );
            return false;
        }
    }


    // =========================================================
    // RECHERCHER PAR ID
    // =========================================================
    @Override
    public Membre rechercherParId(int id) {

        String sql = "SELECT * FROM membres WHERE id = ?";

        try (Connection cnx = ConnexionBD.getConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql)) {

            ps.setInt(1, id);

            try (ResultSet rs = ps.executeQuery()) {

                if (rs.next()) {
                    return mapper(rs);
                }
            }

        } catch (SQLException e) {
            System.err.println(
                    "Erreur recherche membre : "
                    + e.getMessage()
            );
        }

        return null;
    }


    // =========================================================
    // LISTER TOUS LES MEMBRES
    // =========================================================
    @Override
    public List<Membre> listerTout() {

        String sql = "SELECT m.* FROM membres m "
                + "ORDER BY CASE WHEN EXISTS (SELECT 1 FROM abonnements a "
                + "WHERE a.membre_id = m.id "
                + "AND a.date_fin = (SELECT MAX(a2.date_fin) FROM abonnements a2 "
                + "WHERE a2.membre_id = m.id) "
                + "AND (a.statut IS NULL OR UPPER(a.statut) = 'ACTIF') "
                + "AND a.date_fin >= CURDATE()) THEN 0 ELSE 1 END, m.nom, m.prenom";

        return listerAvecRequete(sql);
    }

    /** Liste les adhérents sans abonnement actif ou en attente non expiré. */
    public List<Membre> listerDisponiblesPourAbonnement() {
        String sql = "SELECT m.* FROM membres m "
                + "WHERE NOT EXISTS (SELECT 1 FROM abonnements a "
                + "WHERE a.membre_id = m.id "
                + "AND UPPER(a.statut) IN "
                + "('ACTIF', 'EN_ATTENTE_PAIEMENT', 'EN_ATTENTE_ACTIVATION') "
                + "AND a.date_fin >= CURDATE()) "
                + "ORDER BY m.nom, m.prenom";

        return listerAvecRequete(sql);
    }

    private List<Membre> listerAvecRequete(String sql) {
        List<Membre> membres = new ArrayList<>();
        try (Connection cnx = ConnexionBD.getConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                membres.add(mapper(rs));
            }

        } catch (SQLException e) {
            throw new DatabaseException("La liste des adhérents n'a pas pu être chargée.", e);
        }

        return membres;
    }


    // =========================================================
    // RECHERCHER
    // =========================================================
    public List<Membre> rechercher(String motCle) {

        List<Membre> membres = new ArrayList<>();

        String sql = "SELECT m.* FROM membres m "
                + "WHERE m.nom LIKE ? "
                + "OR m.prenom LIKE ? "
                + "OR m.telephone LIKE ? "
                + "OR m.numero_membre LIKE ? "
                + "ORDER BY CASE WHEN EXISTS (SELECT 1 FROM abonnements a "
                + "WHERE a.membre_id = m.id "
                + "AND a.date_fin = (SELECT MAX(a2.date_fin) FROM abonnements a2 "
                + "WHERE a2.membre_id = m.id) "
                + "AND (a.statut IS NULL OR UPPER(a.statut) = 'ACTIF') "
                + "AND a.date_fin >= CURDATE()) THEN 0 ELSE 1 END, m.nom, m.prenom";

        try (Connection cnx = ConnexionBD.getConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql)) {

            String recherche = "%" + motCle + "%";

            ps.setString(1, recherche);
            ps.setString(2, recherche);
            ps.setString(3, recherche);
            ps.setString(4, recherche);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {
                    membres.add(mapper(rs));
                }
            }

        } catch (SQLException e) {
            System.err.println(
                    "Erreur recherche membre : "
                    + e.getMessage()
            );
        }

        return membres;
    }


    // =========================================================
    // CHERCHER PAR EMAIL
    // =========================================================
    /** Premier membre dont l'email correspond, insensible a la casse. */
    public Membre chercherParEmail(String email) {

        String sql =
                "SELECT * FROM membres "
                + "WHERE LOWER(email) = LOWER(?) "
                + "LIMIT 1";

        try (Connection cnx = ConnexionBD.getConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql)) {

            ps.setString(1, email);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapper(rs);
                }
            }

        } catch (SQLException e) {
            System.err.println(
                    "Erreur recherche membre par email : "
                    + e.getMessage()
            );
        }

        return null;
    }

    /** Vrai si une autre fiche utilise déjà cette adresse e-mail. */
    public boolean emailExiste(String email) {
        if (email == null || email.isBlank()) return false;
        String sql = "SELECT 1 FROM membres WHERE LOWER(email) = LOWER(?) LIMIT 1";
        try (Connection cnx = ConnexionBD.getConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setString(1, email.trim());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            throw new DatabaseException("Impossible de vérifier l'adresse e-mail.", e);
        }
    }

    /** Vrai si une autre fiche utilise déjà ce numéro normalisé. */
    public boolean telephoneExiste(String telephone) {
        if (telephone == null || telephone.isBlank()) return false;
        String sql = "SELECT 1 FROM membres WHERE REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(telephone, ' ', ''), '.', ''), '-', ''), '(', ''), ')', '') = ? LIMIT 1";
        try (Connection cnx = ConnexionBD.getConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setString(1, telephone.replaceAll("\\D", ""));
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            throw new DatabaseException("Impossible de vérifier le téléphone.", e);
        }
    }


    // =========================================================
    // RECHERCHER PAR NUMERO D'ADHERENT
    // =========================================================
    /** Fiche dont le numero correspond exactement (pointage QR au comptoir). */
    public Membre rechercherParNumero(String numeroMembre) {

        if (numeroMembre == null || numeroMembre.isBlank()) {
            return null;
        }

        // La base peut contenir l'ancienne forme MB0001 ou la forme officielle
        // GYM-000001 : on interroge les deux sans jamais transformer la valeur
        // stockee, pour que le numero affiche reste celui de la fiche.
        String sql =
                "SELECT * FROM membres "
                + "WHERE numero_membre IN (?, ?, ?) "
                + "LIMIT 1";

        String brut = MatriculeUtil.normaliser(numeroMembre);
        try (Connection cnx = ConnexionBD.getConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql)) {

            ps.setString(1, brut);
            ps.setString(2, MatriculeUtil.versTechnique(brut));
            ps.setString(3, MatriculeUtil.versAffichage(brut));

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapper(rs);
                }
            }

        } catch (SQLException e) {
            // On remonte la panne au lieu de renvoyer null : sinon le comptoir
            // lit « aucun adherent ne correspond » alors que la base est HS.
            throw new DatabaseException(
                    "Lecture de l'adhérent impossible : la base de données ne répond pas.", e);
        }

        return null;
    }


    // =========================================================
    // PRESENCES DU JOUR
    // =========================================================
    /** Une ligne de la feuille d'appel du jour : adherent + horodatage. */
    public record PresenceJour(String nomComplet, String numeroMembre,
                               java.time.LocalDateTime presentLe, String source) {
    }

    /**
     * Presences physiques enregistrees aujourd'hui, de la plus recente a la
     * plus ancienne. Alimente la feuille d'appel du comptoir.
     */
    public List<PresenceJour> listerPresencesDuJour() {

        List<PresenceJour> presences = new ArrayList<>();

        String sql =
                "SELECT m.nom, m.prenom, m.numero_membre, p.present_le, p.source "
                + "FROM presences_physiques p "
                + "JOIN membres m ON m.id = p.membre_id "
                + "WHERE DATE(p.present_le) = CURDATE() "
                + "ORDER BY p.present_le DESC";

        try (Connection cnx = ConnexionBD.getConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                presences.add(new PresenceJour(
                        (rs.getString("prenom") + " " + rs.getString("nom")).trim(),
                        rs.getString("numero_membre"),
                        rs.getTimestamp("present_le").toLocalDateTime(),
                        rs.getString("source")));
            }

        } catch (SQLException e) {
            System.err.println(
                    "Erreur liste présences du jour : "
                    + e.getMessage()
            );
        }

        return presences;
    }


    // =========================================================
    // COMPTER LES MEMBRES
    // =========================================================
    public int compterMembres() {

        String sql = "SELECT COUNT(*) FROM membres";

        try (Connection cnx = ConnexionBD.getConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            if (rs.next()) {
                return rs.getInt(1);
            }

        } catch (SQLException e) {
            System.err.println(
                    "Erreur comptage membres : "
                    + e.getMessage()
            );
        }

        return 0;
    }

    /** Objectif courant d'un adherent, tel qu'affiche dans la liste. */
    public record ObjectifResume(String titre, String statut) {}

    /**
     * Lit l'objectif le plus pertinent par adherent en une seule requete.
     * Un objectif ACTIF prime sur un objectif ACHIEVED ; sans quoi le plus
     * recent gagne. Evite une requete par ligne de la table.
     */
    public Map<Integer, ObjectifResume> lireObjectifsRecents() {
        Map<Integer, ObjectifResume> resultat = new HashMap<>();
        String sql = "SELECT membre_id,titre,statut FROM objectifs "
                + "WHERE statut IN ('ACTIVE','ACHIEVED') "
                + "ORDER BY CASE statut WHEN 'ACTIVE' THEN 0 ELSE 1 END, debut DESC, id DESC";
        try (Connection cnx = ConnexionBD.getConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                resultat.putIfAbsent(rs.getInt("membre_id"),
                        new ObjectifResume(rs.getString("titre"), rs.getString("statut")));
            }
        } catch (SQLException e) {
            throw new DatabaseException("Lecture des objectifs impossible : la base de données ne répond pas.", e);
        }
        return resultat;
    }

    /**
     * Calcule le prochain numéro à partir du plus grand identifiant existant,
     * pas du nombre de fiches : supprimer une ancienne fiche ne crée pas de
     * collision avec les numéros qui restent.
     */
    /**
     * Remplace le jeton QR d'un adhérent. La carte imprimée précédemment
     * devient immédiatement invalide : c'est l'action attendue lorsqu'une
     * carte est perdue.
     *
     * @return le nouveau jeton, ou {@code null} si la fiche n'existe pas.
     */
    public String regenererJetonQr(int membreId) {
        String jeton = QrUtil.nouveauJeton();
        String sql = "UPDATE membres SET qr_token = ? WHERE id = ?";
        try (Connection cnx = ConnexionBD.getConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setString(1, jeton);
            ps.setInt(2, membreId);
            return ps.executeUpdate() > 0 ? jeton : null;
        } catch (SQLException e) {
            throw new DatabaseException("Le jeton QR n'a pas pu être régénéré.", e);
        }
    }

    /**
     * Garantit qu'un adhérent possède un jeton. Utilisé à l'ouverture de la
     * carte pour les fiches créées avant l'ajout de la colonne.
     */
    public String assurerJetonQr(Membre membre) {
        if (membre == null || membre.getId() <= 0) {
            return null;
        }
        if (membre.getQrToken() != null && !membre.getQrToken().isBlank()) {
            return membre.getQrToken();
        }
        String jeton = regenererJetonQr(membre.getId());
        if (jeton != null) {
            membre.setQrToken(jeton);
        }
        return jeton;
    }

    /**
     * Prochain matricule au format officiel GYM-000001.
     *
     * <p>Le calcul tient compte des deux écritures : après la migration, les
     * fiches sont en GYM et une requête limitée à l'ancien préfixe MB
     * redémarrerait à 1, en attribuant à un nouvel adhérent le numéro d'une
     * fiche déjà existante. Les comptes membres sont inclus pour ne jamais
     * réutiliser un numéro déjà lié à une connexion.</p>
     */
    public String prochainNumeroMembre() {
        String sql = "SELECT COALESCE(MAX(n), 0) + 1 FROM ("
                + "SELECT CAST(REGEXP_REPLACE(numero_membre, '^[^0-9]*', '') AS UNSIGNED) AS n "
                + "FROM membres WHERE numero_membre REGEXP '^(MB[0-9]+|GYM-?[0-9]+)$' "
                + "UNION ALL "
                + "SELECT CAST(REGEXP_REPLACE(numero_membre, '^[^0-9]*', '') AS UNSIGNED) AS n "
                + "FROM utilisateurs WHERE numero_membre REGEXP '^(MB[0-9]+|GYM-?[0-9]+)$'"
                + ") numeros";
        try (Connection cnx = ConnexionBD.getConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                return String.format(java.util.Locale.ROOT, "GYM-%06d", rs.getLong(1));
            }
            throw new DatabaseException("Le prochain numéro d'adhérent n'a pas pu être calculé.", null);
        } catch (SQLException e) {
            throw new DatabaseException("Le prochain numéro d'adhérent n'a pas pu être calculé.", e);
        }
    }


    // =========================================================
    // CONVERTIR RESULTSET → MEMBRE
    // =========================================================
    private Membre mapper(ResultSet rs) throws SQLException {
        Membre m = new Membre();

        m.setId(rs.getInt("id"));
        m.setNumeroMembre(rs.getString("numero_membre"));
        m.setNom(rs.getString("nom"));
        m.setPrenom(rs.getString("prenom"));
        m.setSexe(rs.getString("sexe"));

        if (rs.getDate("date_naissance") != null) {
            m.setDateNaissance(rs.getDate("date_naissance").toLocalDate());
        }

        m.setTelephone(rs.getString("telephone"));
        m.setEmail(rs.getString("email"));
        m.setAdresse(rs.getString("adresse"));
        m.setObjectif(rs.getString("objectif"));
        java.math.BigDecimal poids = rs.getBigDecimal("poids");
        m.setPoids(poids == null ? null : poids.doubleValue());
        java.math.BigDecimal taille = rs.getBigDecimal("taille");
        m.setTaille(taille == null ? null : taille.doubleValue());
        m.setPhoto(rs.getString("photo"));

        if (rs.getDate("date_inscription") != null) {
            m.setDateInscription(rs.getDate("date_inscription").toLocalDate());
        }

        m.setStatut(rs.getString("statut"));
        // Ne pas casser une base qui n'a pas encore reçu la migration QR.
        m.setQrToken(lireTexteOptionnel(rs, "qr_token"));

        return m;
    }

    private static String lireTexteOptionnel(ResultSet rs, String colonne) {
        try {
            return rs.getString(colonne);
        } catch (SQLException absente) {
            return null;
        }
    }
}