package com.sallesport.dao;

import com.sallesport.config.ParametresPlateforme;
import com.sallesport.database.ConnectionManager;
import com.sallesport.database.TransactionManager;
import com.sallesport.exception.DatabaseException;
import com.sallesport.exception.ValidationException;
import com.sallesport.security.AuthorizationService;
import com.sallesport.security.CurrentUser;
import com.sallesport.security.SessionManager;
import com.sallesport.service.DepotPresence;
import com.sallesport.shared.enums.Permission;
import com.sallesport.util.MatriculeUtil;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.security.MessageDigest;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** Recherches et pointages des arrivées physiques à la salle. */
public final class PresencePhysiqueDAO implements DepotPresence {

    private static final Logger JOURNAL = LoggerFactory.getLogger(PresencePhysiqueDAO.class);

    /** Clé de configuration de la fenêtre anti-doublon, en minutes. */
    public static final String CLE_DOUBLON = ParametresPlateforme.PRESENCE_FENETRE_DOUBLON;
    public static final int DOUBLON_DEFAUT_MINUTES = 5;

    private static final String SQL_ADHERENT = """
            SELECT m.id, m.numero_membre, m.nom, m.prenom, m.telephone, m.photo,
                   CASE
                       WHEN UPPER(COALESCE(m.statut, '')) <> 'ACTIF' THEN 'INACTIF'
                       WHEN EXISTS (
                           SELECT 1 FROM abonnements a
                           WHERE a.membre_id = m.id
                             AND UPPER(a.statut) = 'ACTIF'
                             AND (a.date_debut IS NULL OR a.date_debut <= CURDATE())
                             AND a.date_fin >= CURDATE()
                       ) THEN 'ACTIF'
                       ELSE 'EXPIRE'
                   END AS statut_affiche,
                   GREATEST(COALESCE((
                       SELECT MAX(DATEDIFF(a2.date_fin, CURDATE()))
                       FROM abonnements a2
                       WHERE a2.membre_id = m.id
                         AND UPPER(a2.statut) = 'ACTIF'
                         AND (a2.date_debut IS NULL OR a2.date_debut <= CURDATE())
                         AND a2.date_fin >= CURDATE()
                   ), 0), 0) AS jours_restants,
                   (
                       SELECT a3.type
                       FROM abonnements a3
                       WHERE a3.membre_id = m.id
                         AND UPPER(a3.statut) = 'ACTIF'
                         AND (a3.date_debut IS NULL OR a3.date_debut <= CURDATE())
                         AND a3.date_fin >= CURDATE()
                       ORDER BY a3.date_fin DESC
                       LIMIT 1
                   ) AS formule
            FROM membres m
            WHERE %s
            LIMIT 1
            """;

    private static final int LIMITE_RECHERCHE = 250;
    private static final int LONGUEUR_MAX_MOTIF = 220;

    public record Ligne(
            int membreId,
            String numeroMembre,
            String prenom,
            String nom,
            String telephone,
            String statutMembre,
            boolean abonnementValide,
            LocalDateTime arrivee
    ) {
        public String nomComplet() {
            return ((prenom == null ? "" : prenom) + " " + (nom == null ? "" : nom)).trim();
        }

        public boolean estPresent() {
            return arrivee != null;
        }

        public boolean accesValide() {
            return "ACTIF".equalsIgnoreCase(statutMembre) && abonnementValide;
        }
    }

    public enum ResultatPointage {
        ENREGISTRE,
        DEJA_ENREGISTRE,
        ACCES_NON_VALIDE,
        MEMBRE_INTROUVABLE
    }

    /** Une ligne du flux des derniers pointages du jour. */
    public record PointageJour(
            int presenceId,
            int membreId,
            String nomComplet,
            String numeroMembre,
            LocalDateTime presentLe,
            String source,
            String resultat,
            String motif
    ) {
        public boolean annule() {
            return "ANNULE".equalsIgnoreCase(resultat);
        }
    }

    /** Résultat cohérent d'une journée : lignes affichées et compteurs. */
    public record ResumeJour(List<PointageJour> derniers,
                             DepotPresence.CompteursPresence compteurs) {
        public static ResumeJour vide() {
            return new ResumeJour(List.of(), DepotPresence.CompteursPresence.vides());
        }
    }

    /** Critères de l'écran d'historique. Les champs vides sont ignorés. */
    public record FiltreHistorique(
            LocalDate du,
            LocalDate au,
            String adherent,
            String source,
            String resultat
    ) {
        public static FiltreHistorique vide() {
            return new FiltreHistorique(null, null, "", "", "");
        }
    }

    /** Ligne de l'historique paginé. */
    public record LigneHistorique(
            int presenceId,
            int membreId,
            String numeroMembre,
            String nomComplet,
            String photo,
            LocalDateTime presentLe,
            String source,
            String resultat,
            String motif,
            String operateur
    ) {
        public boolean annulable() {
            return !"ANNULE".equalsIgnoreCase(resultat);
        }
    }

    public record PageHistorique(List<LigneHistorique> lignes, int total) {
        public static PageHistorique vide() {
            return new PageHistorique(List.of(), 0);
        }
    }

    // =========================================================
    // LECTURE POUR LE POINTAGE QR
    // =========================================================
    @Override
    public Optional<AdherentQr> trouverParQr(String numeroMembre, String jeton) {
        if (numeroMembre == null || jeton == null) {
            return Optional.empty();
        }
        Optional<String> attendu = jetonStocke(numeroMembre);
        if (attendu.isEmpty() || !comparerJeton(attendu.get(), jeton)) {
            return Optional.empty();
        }
        return trouverParMatricule(numeroMembre);
    }

    @Override
    public Optional<AdherentQr> trouverParMatricule(String numeroMembre) {
        if (numeroMembre == null || numeroMembre.isBlank()) {
            return Optional.empty();
        }
        String technique = MatriculeUtil.versTechnique(numeroMembre);
        String affichage = MatriculeUtil.versAffichage(numeroMembre);
        // Recherche tolérante : les données historiques utilisent MB0001, la
        // référence publique GYM-000001. Une migration des préfixes ne doit
        // pas interrompre le pointage.
        return trouver("m.numero_membre IN (?, ?)", technique, affichage);
    }

    /** Jeton QR stocké, lu sans jamais l'exposer à l'écran. */
    private Optional<String> jetonStocke(String numeroMembre) {
        String technique = MatriculeUtil.versTechnique(numeroMembre);
        String affichage = MatriculeUtil.versAffichage(numeroMembre);
        try (Connection cnx = ConnectionManager.obtenirConnexion();
             PreparedStatement ps = cnx.prepareStatement(
                     "SELECT m.qr_token FROM membres m "
                             + "WHERE m.numero_membre IN (?, ?) LIMIT 1")) {
            ps.setString(1, technique);
            ps.setString(2, affichage);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    String jeton = rs.getString(1);
                    return jeton == null ? Optional.empty() : Optional.of(jeton);
                }
            }
        } catch (SQLException e) {
            throw new DatabaseException(
                    "Lecture du jeton QR impossible : vérifiez que la migration QR a été exécutée.", e);
        }
        return Optional.empty();
    }

    /** Comparaison à temps constant, indépendante de la longueur utile. */
    private static boolean comparerJeton(String attendu, String fourni) {
        return MessageDigest.isEqual(
                attendu.getBytes(StandardCharsets.UTF_8),
                fourni.getBytes(StandardCharsets.UTF_8));
    }

    private Optional<AdherentQr> trouver(String condition, String... parametres) {
        String sql = String.format(SQL_ADHERENT, condition);
        try (Connection cnx = ConnectionManager.obtenirConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql)) {
            for (int i = 0; i < parametres.length; i++) {
                ps.setString(i + 1, parametres[i]);
            }
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                return Optional.of(new AdherentQr(
                        rs.getInt("id"),
                        rs.getString("numero_membre"),
                        rs.getString("nom"),
                        rs.getString("prenom"),
                        rs.getString("telephone"),
                        rs.getString("photo"),
                        rs.getString("statut_affiche"),
                        rs.getInt("jours_restants"),
                        rs.getString("formule")
                ));
            }
        } catch (SQLException e) {
            throw new DatabaseException(
                    "Lecture de l'adhérent impossible : vérifiez que la migration QR a été exécutée.", e);
        }
    }

    @Override
    public LocalDateTime dernierePresence(int membreId) {
        try (Connection cnx = ConnectionManager.obtenirConnexion();
             PreparedStatement ps = cnx.prepareStatement(
                     "SELECT MAX(present_le) FROM presences_physiques "
                             + "WHERE membre_id = ? "
                             + "AND COALESCE(resultat, 'ACCEPTE') = 'ACCEPTE'")) {
            ps.setInt(1, membreId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    Timestamp derniere = rs.getTimestamp(1);
                    return derniere == null ? null : derniere.toLocalDateTime();
                }
            }
        } catch (SQLException e) {
            throw new DatabaseException("Lecture de la dernière présence impossible.", e);
        }
        return null;
    }

    @Override
    public void enregistrerScan(int membreId, int utilisateurId, String source) {
        enregistrerScan(membreId, utilisateurId, source, "ACCEPTE", null);
    }

    @Override
    public void enregistrerScan(int membreId, int utilisateurId, String source,
                                String resultat, String motif) {
        try (Connection cnx = ConnectionManager.obtenirConnexion();
             PreparedStatement ps = cnx.prepareStatement(
                     "INSERT INTO presences_physiques "
                             + "(membre_id, enregistre_par_utilisateur_id, source, resultat, motif) "
                             + "VALUES (?, ?, ?, ?, ?)")) {
            ps.setInt(1, membreId);
            ps.setInt(2, utilisateurId);
            ps.setString(3, source);
            ps.setString(4, resultat == null ? "ACCEPTE" : resultat);
            ps.setString(5, tronquer(motif, LONGUEUR_MAX_MOTIF));
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DatabaseException("Le pointage n'a pas pu être enregistré.", e);
        }
    }

    @Override
    public void journaliserScan(String contenu, String statut, String motif,
                                Integer membreId, int utilisateurId) {
        try (Connection cnx = ConnectionManager.obtenirConnexion();
             PreparedStatement ps = cnx.prepareStatement(
                     "INSERT INTO scans_presence "
                             + "(contenu, statut, motif, membre_id, utilisateur_id) "
                             + "VALUES (?, ?, ?, ?, ?)")) {
            ps.setString(1, contenu == null ? "" : contenu);
            ps.setString(2, statut);
            ps.setString(3, tronquer(motif, LONGUEUR_MAX_MOTIF));
            if (membreId == null) {
                ps.setNull(4, Types.INTEGER);
            } else {
                ps.setInt(4, membreId);
            }
            ps.setInt(5, utilisateurId);
            ps.executeUpdate();
        } catch (SQLException e) {
            // La journalisation est une trace secondaire : elle ne doit jamais
            // empêcher un accueil de travailler.
            JOURNAL.warn("Scan non journalisé ({} / {}) : {}", statut, contenu, e.getMessage());
        }
    }

    @Override
    public int fenetreDoublonMinutes() {
        try (Connection cnx = ConnectionManager.obtenirConnexion();
             PreparedStatement ps = cnx.prepareStatement(
                     "SELECT valeur FROM parametres WHERE cle = ?")) {
            ps.setString(1, CLE_DOUBLON);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    String valeur = rs.getString(1);
                    if (valeur != null) {
                        int minutes = Integer.parseInt(valeur.trim());
                        return Math.max(1, Math.min(minutes, 24 * 60));
                    }
                }
            }
        } catch (SQLException | NumberFormatException e) {
            // Configuration absente ou illisible : on garde une valeur sûre.
            JOURNAL.warn("Fenêtre anti-doublon illisible, repli sur {} minutes : {}",
                    DOUBLON_DEFAUT_MINUTES, e.getMessage());
        }
        return DOUBLON_DEFAUT_MINUTES;
    }

    @Override
    public void notifierRefus(String contenu, String motif, Integer membreId, int utilisateurId) {
        String nom = nomAdherent(membreId);
        String message = "Accès refusé : " + (nom == null ? "carte inconnue" : nom)
                + " (" + (motif == null ? "motif inconnu" : motif) + ")";
        try (Connection cnx = ConnectionManager.obtenirConnexion();
             PreparedStatement ps = cnx.prepareStatement(
                     "INSERT INTO notifications (utilisateur_id, membre_id, titre, message) "
                             + "SELECT id, ?, 'Accès refusé', ? FROM utilisateurs "
                             + "WHERE type = 'ADMINISTRATEUR' AND statut = 'ACTIF'")) {
            if (membreId == null) {
                ps.setNull(1, Types.INTEGER);
            } else {
                ps.setInt(1, membreId);
            }
            ps.setString(2, tronquer(message, 500));
            ps.executeUpdate();
        } catch (SQLException e) {
            JOURNAL.warn("Notification de refus non enregistrée : {}", e.getMessage());
        }
    }

    private String nomAdherent(Integer membreId) {
        if (membreId == null) {
            return null;
        }
        try (Connection cnx = ConnectionManager.obtenirConnexion();
             PreparedStatement ps = cnx.prepareStatement(
                     "SELECT CONCAT_WS(' ', prenom, nom) FROM membres WHERE id = ?")) {
            ps.setInt(1, membreId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getString(1) : null;
            }
        } catch (SQLException e) {
            JOURNAL.warn("Nom de l'adhérent introuvable pour la notification : {}", e.getMessage());
            return null;
        }
    }

    /** Derniers pointages du jour, du plus récent au plus ancien. */
    public List<PointageJour> derniersPointagesDuJour(int limite) {
        AuthorizationService.exiger(Permission.PRESENCE_READ);
        int maximum = Math.max(1, Math.min(limite, 100));
        return lirePointagesDuJour().stream().limit(maximum).toList();
    }

    /** Toutes les lignes de pointage du jour, sans limite. */
    public List<PointageJour> pointagesDuJour() {
        AuthorizationService.exiger(Permission.PRESENCE_READ);
        return lirePointagesDuJour();
    }

    /**
     * Résumé cohérent de la journée : la liste et les compteurs sont calculés
     * à partir des mêmes lignes. Un DOUBLON n'entre donc ni dans les présents
     * ni dans les refusés, et les pointages des jours précédents sont exclus.
     */
    public ResumeJour resumerJour(int limite) {
        AuthorizationService.exiger(Permission.PRESENCE_READ);
        return resumer(lirePointagesDuJour(), LocalDate.now(),
                compterAbonnementsActifs(), limite);
    }

    /**
     * Calcule les compteurs et la liste à partir de lignes brutes. Méthode
     * pure, utilisée par l'écran et vérifiable sans base de données.
     */
    public static ResumeJour resumer(List<PointageJour> pointages, LocalDate jour,
                                     int abonnementsActifs, int limite) {
        LocalDate reference = jour == null ? LocalDate.now() : jour;
        int maximum = Math.max(1, Math.min(limite, 100));
        List<PointageJour> duJour = (pointages == null
                ? List.<PointageJour>of() : pointages)
                .stream()
                .filter(p -> p != null && p.presentLe() != null
                        && p.presentLe().toLocalDate().equals(reference))
                .sorted(Comparator.comparing(PointageJour::presentLe).reversed())
                .toList();

        // Présents = adhérents distincts avec au moins un ACCEPTE aujourd'hui.
        int presents = (int) duJour.stream()
                .filter(p -> estResultat(p.resultat(), "ACCEPTE"))
                .mapToInt(PointageJour::membreId)
                .distinct()
                .count();
        // Refusés = nombre de lignes REFUSE aujourd'hui.
        int refuses = (int) duJour.stream()
                .filter(p -> estResultat(p.resultat(), "REFUSE"))
                .count();
        // Passages = total des lignes du jour (les ANNULE sont hors compteur).
        int passages = (int) duJour.stream()
                .filter(p -> estPassage(p.resultat()))
                .count();

        return new ResumeJour(duJour.stream().limit(maximum).toList(),
                new DepotPresence.CompteursPresence(presents, passages, refuses,
                        Math.max(0, abonnementsActifs)));
    }

    private static boolean estResultat(String valeur, String attendu) {
        return attendu.equalsIgnoreCase(valeur == null ? "" : valeur.trim());
    }

    private static boolean estPassage(String resultat) {
        return estResultat(resultat, "ACCEPTE")
                || estResultat(resultat, "REFUSE")
                || estResultat(resultat, "DOUBLON")
                || estResultat(resultat, "DEJA_POINTE");
    }

    private List<PointageJour> lirePointagesDuJour() {
        List<PointageJour> pointages = new ArrayList<>();
        String sql = """
                SELECT p.id, p.membre_id, m.nom, m.prenom, m.numero_membre,
                       p.present_le, p.source,
                       COALESCE(p.resultat, 'ACCEPTE') AS resultat, p.motif
                FROM presences_physiques p
                JOIN membres m ON m.id = p.membre_id
                WHERE p.present_le >= CURDATE()
                  AND p.present_le < DATE_ADD(CURDATE(), INTERVAL 1 DAY)
                ORDER BY p.present_le DESC
                """;
        try (Connection cnx = ConnectionManager.obtenirConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                pointages.add(new PointageJour(
                        rs.getInt("id"),
                        rs.getInt("membre_id"),
                        (rs.getString("prenom") + " " + rs.getString("nom")).trim(),
                        rs.getString("numero_membre"),
                        rs.getTimestamp("present_le").toLocalDateTime(),
                        rs.getString("source"),
                        rs.getString("resultat"),
                        rs.getString("motif")
                ));
            }
        } catch (SQLException e) {
            throw new DatabaseException("Lecture des derniers pointages impossible.", e);
        }
        return pointages;
    }

    /** Nombre d'adhérents distincts réellement acceptés aujourd'hui. */
    @Override
    public int compterPresencesDuJour() {
        AuthorizationService.exiger(Permission.PRESENCE_READ);
        try (Connection cnx = ConnectionManager.obtenirConnexion();
             PreparedStatement ps = cnx.prepareStatement(
                     "SELECT COUNT(DISTINCT membre_id) FROM presences_physiques "
                             + "WHERE present_le >= CURDATE() "
                             + "AND present_le < DATE_ADD(CURDATE(), INTERVAL 1 DAY) "
                             + "AND COALESCE(resultat, 'ACCEPTE') = 'ACCEPTE'");
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        } catch (SQLException e) {
            throw new DatabaseException("Comptage des présences impossible.", e);
        }
    }

    /** Nombre total de passages du jour : acceptés, refusés et doublons. */
    @Override
    public int compterPassagesDuJour() {
        AuthorizationService.exiger(Permission.PRESENCE_READ);
        try (Connection cnx = ConnectionManager.obtenirConnexion();
             PreparedStatement ps = cnx.prepareStatement(
                     "SELECT COUNT(*) FROM presences_physiques "
                             + "WHERE present_le >= CURDATE() "
                             + "AND present_le < DATE_ADD(CURDATE(), INTERVAL 1 DAY) "
                             + "AND COALESCE(resultat, 'ACCEPTE') IN "
                             + "('ACCEPTE', 'REFUSE', 'DOUBLON', 'DEJA_POINTE')");
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        } catch (SQLException e) {
            throw new DatabaseException("Comptage des passages impossible.", e);
        }
    }

    /** Nombre de lignes refusées aujourd'hui, d'après les pointages. */
    @Override
    public int compterRefusDuJour() {
        AuthorizationService.exiger(Permission.PRESENCE_READ);
        try (Connection cnx = ConnectionManager.obtenirConnexion();
             PreparedStatement ps = cnx.prepareStatement(
                     "SELECT COUNT(*) FROM presences_physiques "
                             + "WHERE present_le >= CURDATE() "
                             + "AND present_le < DATE_ADD(CURDATE(), INTERVAL 1 DAY) "
                             + "AND COALESCE(resultat, 'ACCEPTE') = 'REFUSE'");
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        } catch (SQLException e) {
            throw new DatabaseException("Comptage des refus impossible.", e);
        }
    }

    /** Abonnements actifs et en cours de validité (un adhérent compté une fois). */
    @Override
    public int compterAbonnementsActifs() {
        AuthorizationService.exiger(Permission.PRESENCE_READ);
        try (Connection cnx = ConnectionManager.obtenirConnexion();
             PreparedStatement ps = cnx.prepareStatement(
                     "SELECT COUNT(DISTINCT m.id) FROM membres m "
                             + "JOIN abonnements a ON a.membre_id = m.id "
                             + "WHERE UPPER(a.statut) = 'ACTIF' "
                             + "AND (a.date_debut IS NULL OR a.date_debut <= CURDATE()) "
                             + "AND a.date_fin >= CURDATE()");
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        } catch (SQLException e) {
            throw new DatabaseException("Comptage des abonnements actifs impossible.", e);
        }
    }

    // =========================================================
    // HISTORIQUE PAGINÉ
    // =========================================================

    public PageHistorique historique(FiltreHistorique filtre, int debut, int taille) {
        AuthorizationService.exiger(Permission.PRESENCE_READ);
        FiltreHistorique criteres = filtre == null ? FiltreHistorique.vide() : filtre;
        int offset = Math.max(0, debut);
        int limite = Math.max(1, Math.min(taille, 200));

        List<String> conditions = new ArrayList<>();
        List<Object> valeurs = new ArrayList<>();
        construireFiltres(criteres, conditions, valeurs);
        String where = conditions.isEmpty() ? "" : " WHERE " + String.join(" AND ", conditions);

        String sqlTotal = "SELECT COUNT(*) FROM presences_physiques p "
                + "JOIN membres m ON m.id = p.membre_id " + where;
        String sqlLignes = """
                SELECT p.id, p.membre_id, m.numero_membre, m.nom, m.prenom, m.photo,
                       p.present_le, p.source,
                       COALESCE(p.resultat, 'ACCEPTE') AS resultat, p.motif,
                       u.username AS operateur
                FROM presences_physiques p
                JOIN membres m ON m.id = p.membre_id
                LEFT JOIN utilisateurs u ON u.id = p.enregistre_par_utilisateur_id
                """ + where + " ORDER BY p.present_le DESC LIMIT ? OFFSET ?";

        try (Connection cnx = ConnectionManager.obtenirConnexion()) {
            int total;
            try (PreparedStatement ps = cnx.prepareStatement(sqlTotal)) {
                affecter(ps, valeurs);
                try (ResultSet rs = ps.executeQuery()) {
                    total = rs.next() ? rs.getInt(1) : 0;
                }
            }

            List<LigneHistorique> lignes = new ArrayList<>();
            try (PreparedStatement ps = cnx.prepareStatement(sqlLignes)) {
                int index = affecter(ps, valeurs);
                ps.setInt(index++, limite);
                ps.setInt(index, offset);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        String nom = ((rs.getString("prenom") == null ? "" : rs.getString("prenom"))
                                + " " + (rs.getString("nom") == null ? "" : rs.getString("nom"))).trim();
                        lignes.add(new LigneHistorique(
                                rs.getInt("id"),
                                rs.getInt("membre_id"),
                                rs.getString("numero_membre"),
                                nom,
                                rs.getString("photo"),
                                rs.getTimestamp("present_le").toLocalDateTime(),
                                rs.getString("source"),
                                rs.getString("resultat"),
                                rs.getString("motif"),
                                rs.getString("operateur")
                        ));
                    }
                }
            }
            return new PageHistorique(lignes, total);
        } catch (SQLException e) {
            throw new DatabaseException("Lecture de l'historique des présences impossible.", e);
        }
    }

    private static void construireFiltres(FiltreHistorique filtre, List<String> conditions,
                                          List<Object> valeurs) {
        if (filtre.du() != null) {
            conditions.add("p.present_le >= ?");
            valeurs.add(Timestamp.valueOf(filtre.du().atStartOfDay()));
        }
        if (filtre.au() != null) {
            conditions.add("p.present_le < ?");
            valeurs.add(Timestamp.valueOf(filtre.au().plusDays(1).atStartOfDay()));
        }
        String adherent = filtre.adherent() == null ? "" : filtre.adherent().trim();
        if (!adherent.isEmpty()) {
            // La saisie peut être un nom, un téléphone, MB0001 ou GYM-000001 :
            // on interroge le matricule dans ses deux écritures.
            String matricule = MatriculeUtil.formatValide(adherent)
                    ? MatriculeUtil.versTechnique(adherent) : adherent;
            conditions.add("(LOWER(CONCAT_WS(' ', m.prenom, m.nom)) LIKE LOWER(?) "
                    + "OR LOWER(COALESCE(m.telephone, '')) LIKE LOWER(?) "
                    + "OR LOWER(m.numero_membre) LIKE LOWER(?))");
            String motif = "%" + adherent + "%";
            valeurs.add(motif);
            valeurs.add(motif);
            valeurs.add("%" + matricule + "%");
        }
        String source = filtre.source() == null ? "" : filtre.source().trim();
        if (!source.isEmpty()) {
            conditions.add("p.source = ?");
            valeurs.add(source);
        }
        String resultat = filtre.resultat() == null ? "" : filtre.resultat().trim();
        if (!resultat.isEmpty()) {
            if ("DOUBLON".equalsIgnoreCase(resultat)
                    || "DEJA_POINTE".equalsIgnoreCase(resultat)) {
                conditions.add("COALESCE(p.resultat, 'ACCEPTE') IN ('DOUBLON', 'DEJA_POINTE')");
            } else {
                conditions.add("COALESCE(p.resultat, 'ACCEPTE') = ?");
                valeurs.add(resultat);
            }
        }
    }

    private static int affecter(PreparedStatement ps, List<Object> valeurs) throws SQLException {
        int index = 1;
        for (Object valeur : valeurs) {
            if (valeur instanceof Timestamp horodatage) {
                ps.setTimestamp(index++, horodatage);
            } else {
                ps.setString(index++, String.valueOf(valeur));
            }
        }
        return index;
    }

    /**
     * Annule un pointage. Réservé aux profils disposant de
     * {@link Permission#PRESENCE_OVERRIDE} (réception). L'annulation est
     * logique : la ligne reste dans l'historique avec le statut {@code ANNULE},
     * et l'action est tracée dans {@code logs_actions}.
     */
    public boolean annulerPointage(int presenceId, String motif) {
        AuthorizationService.exiger(Permission.PRESENCE_OVERRIDE);
        if (presenceId <= 0) {
            throw new ValidationException("Pointage introuvable.");
        }
        if (motif == null || motif.isBlank()) {
            throw new ValidationException("Le motif d'annulation est obligatoire.");
        }
        String motifNettoye = motif.trim();
        if (motifNettoye.length() > LONGUEUR_MAX_MOTIF) {
            throw new ValidationException("Le motif ne peut pas dépasser 220 caractères.");
        }
        CurrentUser utilisateur = SessionManager.getUtilisateur();
        if (utilisateur == null) {
            throw new ValidationException("Aucun utilisateur n'est connecté.");
        }

        return TransactionManager.executer(cnx -> {
            int membreId;
            String ancienResultat;
            try (PreparedStatement ps = cnx.prepareStatement(
                    "SELECT membre_id, COALESCE(resultat, 'ACCEPTE') AS resultat "
                            + "FROM presences_physiques WHERE id = ? FOR UPDATE")) {
                ps.setInt(1, presenceId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        throw new ValidationException("Ce pointage n'existe plus.");
                    }
                    membreId = rs.getInt("membre_id");
                    ancienResultat = rs.getString("resultat");
                }
            }
            if ("ANNULE".equalsIgnoreCase(ancienResultat)) {
                throw new ValidationException("Ce pointage est déjà annulé.");
            }

            try (PreparedStatement ps = cnx.prepareStatement(
                    "UPDATE presences_physiques SET resultat = 'ANNULE', motif = ? WHERE id = ?")) {
                ps.setString(1, "Annulation par la réception : " + motifNettoye);
                ps.setInt(2, presenceId);
                ps.executeUpdate();
            }

            try (PreparedStatement ps = cnx.prepareStatement(
                    "INSERT INTO logs_actions "
                            + "(utilisateur_id, action, entite, entite_id, detail) "
                            + "VALUES (?, 'ANNULATION_POINTAGE', 'presences_physiques', ?, ?)")) {
                ps.setInt(1, utilisateur.id());
                ps.setInt(2, presenceId);
                ps.setString(3, tronquer("Adhérent " + membreId + " — " + motifNettoye, 500));
                ps.executeUpdate();
            }
            return true;
        });
    }

    public List<Ligne> rechercher(String terme) {
        AuthorizationService.exiger(Permission.PRESENCE_READ);
        String recherche = terme == null ? "" : terme.trim();
        String sql = """
                SELECT m.id, m.numero_membre, m.prenom, m.nom, m.telephone, m.statut,
                       EXISTS (
                           SELECT 1
                           FROM abonnements a
                           WHERE a.membre_id = m.id
                             AND UPPER(a.statut) = 'ACTIF'
                             AND (a.date_debut IS NULL OR a.date_debut <= CURDATE())
                             AND a.date_fin >= CURDATE()
                       ) AS abonnement_valide,
                       (
                           SELECT MIN(p.present_le)
                           FROM presences_physiques p
                           WHERE p.membre_id = m.id
                             AND p.present_le >= CURDATE()
                             AND p.present_le < DATE_ADD(CURDATE(), INTERVAL 1 DAY)
                             AND COALESCE(p.resultat, 'ACCEPTE') = 'ACCEPTE'
                       ) AS arrivee
                FROM membres m
                WHERE (
                    (? = '' AND EXISTS (
                        SELECT 1 FROM presences_physiques p
                        WHERE p.membre_id = m.id
                          AND p.present_le >= CURDATE()
                          AND p.present_le < DATE_ADD(CURDATE(), INTERVAL 1 DAY)
                          AND COALESCE(p.resultat, 'ACCEPTE') = 'ACCEPTE'
                    ))
                    OR (? <> '' AND (
                        LOWER(m.numero_membre) LIKE LOWER(?)
                        OR LOWER(CONCAT_WS(' ', m.prenom, m.nom)) LIKE LOWER(?)
                        OR LOWER(COALESCE(m.telephone, '')) LIKE LOWER(?)
                    ))
                )
                ORDER BY arrivee DESC, m.nom, m.prenom
                LIMIT ?
                """;

        List<Ligne> lignes = new ArrayList<>();
        String motif = "%" + recherche + "%";
        try (Connection cnx = ConnectionManager.obtenirConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setString(1, recherche);
            ps.setString(2, recherche);
            ps.setString(3, motif);
            ps.setString(4, motif);
            ps.setString(5, motif);
            ps.setInt(6, LIMITE_RECHERCHE);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Timestamp arrivee = rs.getTimestamp("arrivee");
                    lignes.add(new Ligne(
                            rs.getInt("id"),
                            rs.getString("numero_membre"),
                            rs.getString("prenom"),
                            rs.getString("nom"),
                            rs.getString("telephone"),
                            rs.getString("statut"),
                            rs.getBoolean("abonnement_valide"),
                            arrivee == null ? null : arrivee.toLocalDateTime()
                    ));
                }
            }
        } catch (SQLException e) {
            throw new DatabaseException("La recherche des présences a échoué.", e);
        }
        return lignes;
    }

    public ResultatPointage enregistrer(int membreId) {
        AuthorizationService.exiger(Permission.PRESENCE_CREATE);
        return enregistrer(membreId, null);
    }

    public ResultatPointage enregistrerAvecDerogation(int membreId, String motif) {
        AuthorizationService.exiger(Permission.PRESENCE_CREATE);
        AuthorizationService.exiger(Permission.PRESENCE_OVERRIDE);
        if (motif == null || motif.isBlank()) {
            throw new ValidationException("Le motif de la dérogation est obligatoire.");
        }
        String motifNettoye = motif.trim();
        if (motifNettoye.length() > LONGUEUR_MAX_MOTIF) {
            throw new ValidationException("Le motif ne peut pas dépasser 220 caractères.");
        }
        return enregistrer(membreId, motifNettoye);
    }

    private ResultatPointage enregistrer(int membreId, String motifDerogation) {
        if (membreId <= 0) {
            throw new ValidationException("Sélectionnez un adhérent valide.");
        }
        CurrentUser utilisateur = SessionManager.getUtilisateur();
        if (utilisateur == null) {
            AuthorizationService.exiger(Permission.PRESENCE_CREATE);
            throw new ValidationException("Aucun utilisateur n'est connecté.");
        }

        return TransactionManager.executer(cnx -> {
            String statutMembre = verrouillerMembre(cnx, membreId);
            if (statutMembre == null) {
                return ResultatPointage.MEMBRE_INTROUVABLE;
            }

            if (presenceDuJourExiste(cnx, membreId)) {
                return ResultatPointage.DEJA_ENREGISTRE;
            }

            boolean adhesionValide = "ACTIF".equalsIgnoreCase(statutMembre)
                    && possedeAdhesionValide(cnx, membreId);
            if (!adhesionValide && motifDerogation == null) {
                return ResultatPointage.ACCES_NON_VALIDE;
            }

            String note = motifDerogation == null
                    ? null
                    : "Dérogation accueil : " + motifDerogation;
            try (PreparedStatement ps = cnx.prepareStatement(
                    "INSERT INTO presences_physiques "
                            + "(membre_id, enregistre_par_utilisateur_id, source, note, resultat, motif) "
                            + "VALUES (?, ?, 'ACCUEIL', ?, 'ACCEPTE', ?)")) {
                ps.setInt(1, membreId);
                ps.setInt(2, utilisateur.id());
                ps.setString(3, note);
                ps.setString(4, note);
                ps.executeUpdate();
            }
            return ResultatPointage.ENREGISTRE;
        });
    }

    private static String verrouillerMembre(Connection cnx, int membreId) throws SQLException {
        try (PreparedStatement ps = cnx.prepareStatement(
                "SELECT statut FROM membres WHERE id = ? FOR UPDATE")) {
            ps.setInt(1, membreId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getString("statut") : null;
            }
        }
    }

    private static boolean presenceDuJourExiste(Connection cnx, int membreId) throws SQLException {
        try (PreparedStatement ps = cnx.prepareStatement(
                "SELECT 1 FROM presences_physiques "
                        + "WHERE membre_id = ? AND present_le >= CURDATE() "
                        + "AND present_le < DATE_ADD(CURDATE(), INTERVAL 1 DAY) "
                        + "AND COALESCE(resultat, 'ACCEPTE') <> 'ANNULE' LIMIT 1")) {
            ps.setInt(1, membreId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    private static boolean possedeAdhesionValide(Connection cnx, int membreId) throws SQLException {
        try (PreparedStatement ps = cnx.prepareStatement(
                "SELECT EXISTS (SELECT 1 FROM abonnements "
                        + "WHERE membre_id = ? AND UPPER(statut) = 'ACTIF' "
                        + "AND (date_debut IS NULL OR date_debut <= CURDATE()) "
                        + "AND date_fin >= CURDATE())")) {
            ps.setInt(1, membreId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getBoolean(1);
            }
        }
    }

    private static String tronquer(String texte, int maximum) {
        if (texte == null) {
            return null;
        }
        String propre = texte.trim();
        return propre.length() <= maximum ? propre : propre.substring(0, maximum);
    }
}
