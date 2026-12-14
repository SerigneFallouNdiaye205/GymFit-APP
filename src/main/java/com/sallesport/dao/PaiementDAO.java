package com.sallesport.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import com.sallesport.exception.ValidationException;
import com.sallesport.model.Paiement;
import com.sallesport.security.AuthorizationService;
import com.sallesport.shared.enums.Permission;
import com.sallesport.util.ConnexionBD;

public class PaiementDAO {

    /** Memoisation de la presence de la colonne token_paydunya (migration V10). */
    private static Boolean colonneTokenPresente;
    private static Boolean colonneUrlPresente;

    public List<Paiement> listerTout() {
        List<Paiement> paiements = new ArrayList<>();
        String sql = "SELECT p.*, m.nom, m.prenom FROM paiements p "
                + "JOIN membres m ON m.id = p.membre_id ORDER BY p.date_paiement DESC";

        try (Connection cnx = ConnexionBD.getConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                paiements.add(mapper(rs));
            }

        } catch (SQLException e) {
            System.err.println("Erreur liste paiements : " + e.getMessage());
        }
        return paiements;
    }

    public List<Paiement> listerParMembre(int membreId) {
        List<Paiement> paiements = new ArrayList<>();
        String sql = "SELECT p.*, m.nom, m.prenom FROM paiements p "
                + "JOIN membres m ON m.id = p.membre_id "
                + "WHERE p.membre_id = ? ORDER BY p.date_paiement DESC";

        try (Connection cnx = ConnexionBD.getConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setInt(1, membreId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    paiements.add(mapper(rs));
                }
            }
        } catch (SQLException e) {
            System.err.println("Erreur liste paiements membre : " + e.getMessage());
        }
        return paiements;
    }

    public Paiement rechercherParId(int id) {
        try (Connection cnx = ConnexionBD.getConnexion()) {
            return rechercherParId(cnx, id);
        } catch (SQLException e) {
            System.err.println("Erreur recherche paiement : " + e.getMessage());
            return null;
        }
    }

    /**
     * Variante transactionnelle : la connexion appartient à l'appelant et
     * n'est jamais fermée ici. Elle verrouille le paiement jusqu'à la fin de
     * la transaction pour empêcher deux validations concurrentes.
     */
    public Paiement rechercherParId(Connection cnx, int id) throws SQLException {
        String sql = "SELECT p.*, m.nom, m.prenom FROM paiements p "
                + "JOIN membres m ON m.id = p.membre_id WHERE p.id = ? FOR UPDATE";
        try (PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapper(rs) : null;
            }
        }
    }

    public boolean aUnPaiementPayePourAbonnement(Connection cnx, int abonnementId)
            throws SQLException {
        String sql = "SELECT 1 FROM paiements WHERE abonnement_id = ? "
                + "AND UPPER(statut) IN ('PAYE', 'VALIDE') LIMIT 1";
        try (PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setInt(1, abonnementId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    /**
     * Enregistre un nouveau paiement. Le statut par défaut ("PAYE") est
     * appliqué si p.getStatut() est vide. VALIDE reste accepté en compatibilité legacy.
     *
     * <p>La colonne {@code token_paydunya} n'est ecrite que si la base la
     * possede : sur une base plus ancienne, l'enregistrement aboutit quand meme.</p>
     */
    public boolean ajouter(Paiement p) {
        try (Connection cnx = ConnexionBD.getConnexion()) {
            return ajouter(cnx, p);
        } catch (SQLException e) {
            System.err.println("Erreur ajout paiement : " + e.getMessage());
            return false;
        }
    }

    /**
     * Variante transactionnelle : la connexion appartient a l'appelant et
     * n'est jamais fermee ici. Elle permet d'ecrire l'abonnement et son
     * paiement dans la meme transaction.
     */
    public boolean ajouter(Connection cnx, Paiement p) throws SQLException {
        boolean token = colonneTokenPresente();
        boolean url = colonneUrlPresente();
        if (p.getTokenPaydunya() != null && !token || p.getUrlPaydunya() != null && !url) {
            throw new SQLException(
                    "Appliquez la migration PayDunya avant d'enregistrer un checkout en ligne.");
        }
        StringBuilder colonnes = new StringBuilder(
                "membre_id, abonnement_id, montant, mode_paiement, statut, reference");
        int nombreValeurs = 6;
        if (token) {
            colonnes.append(", token_paydunya");
            nombreValeurs++;
        }
        if (url) {
            colonnes.append(", url_paydunya");
            nombreValeurs++;
        }
        colonnes.append(", date_paiement");
        nombreValeurs++;
        String valeurs = String.join(", ", java.util.Collections.nCopies(nombreValeurs, "?"));
        String sql = "INSERT INTO paiements (" + colonnes + ") VALUES (" + valeurs + ")";

        try (PreparedStatement ps = cnx.prepareStatement(sql, PreparedStatement.RETURN_GENERATED_KEYS)) {
            int index = 1;
            ps.setInt(index++, p.getMembreId());
            ps.setInt(index++, p.getAbonnementId());
            ps.setDouble(index++, p.getMontant());
            ps.setString(index++, p.getModePaiement());
            ps.setString(index++, p.getStatut() != null ? p.getStatut() : "PAYE");
            ps.setString(index++, p.getReference());
            if (token) {
                ps.setString(index++, p.getTokenPaydunya());
            }
            if (url) {
                ps.setString(index++, p.getUrlPaydunya());
            }
            Timestamp date = Timestamp.valueOf(
                    p.getDatePaiement() != null ? p.getDatePaiement() : LocalDateTime.now());
            ps.setTimestamp(index, date);

            boolean ok = ps.executeUpdate() > 0;
            if (ok) {
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) {
                        p.setId(keys.getInt(1));
                    }
                }
            }
            return ok;
        }
    }

    public boolean modifier(Paiement p) {
        AuthorizationService.exiger(Permission.PAYMENT_CREATE);
        try (Connection cnx = ConnexionBD.getConnexion()) {
            return modifier(cnx, p);
        } catch (SQLException e) {
            System.err.println("Erreur modification paiement : " + e.getMessage());
            return false;
        }
    }

    public boolean modifier(Connection cnx, Paiement p) throws SQLException {
        boolean token = colonneTokenPresente();
        boolean url = colonneUrlPresente();
        if (p.getTokenPaydunya() != null && !token || p.getUrlPaydunya() != null && !url) {
            throw new SQLException(
                    "Appliquez la migration PayDunya avant de modifier ce paiement.");
        }
        StringBuilder sql = new StringBuilder(
                "UPDATE paiements SET membre_id=?, abonnement_id=?, montant=?, mode_paiement=?, "
                        + "statut=?, reference=?");
        if (token) {
            sql.append(", token_paydunya=?");
        }
        if (url) {
            sql.append(", url_paydunya=?");
        }
        sql.append(", date_paiement=? WHERE id=?");

        try (PreparedStatement ps = cnx.prepareStatement(sql.toString())) {
            int index = 1;
            ps.setInt(index++, p.getMembreId());
            ps.setInt(index++, p.getAbonnementId());
            ps.setDouble(index++, p.getMontant());
            ps.setString(index++, p.getModePaiement());
            ps.setString(index++, p.getStatut());
            ps.setString(index++, p.getReference());
            if (token) {
                ps.setString(index++, p.getTokenPaydunya());
            }
            if (url) {
                ps.setString(index++, p.getUrlPaydunya());
            }
            Timestamp date = Timestamp.valueOf(
                    p.getDatePaiement() != null ? p.getDatePaiement() : LocalDateTime.now());
            ps.setTimestamp(index++, date);
            ps.setInt(index, p.getId());
            return ps.executeUpdate() > 0;
        }
    }

    public boolean supprimer(int id) {
        AuthorizationService.exiger(Permission.PAYMENT_CREATE);
        StringBuilder sql = new StringBuilder(
                "DELETE FROM paiements WHERE id = ? "
                        + "AND UPPER(statut) NOT IN ('PAYE', 'VALIDE') "
                        + "AND NOT EXISTS (SELECT 1 FROM factures_paiement f "
                        + "WHERE f.paiement_id = paiements.id)");
        if (colonneTokenPresente()) {
            sql.append(" AND (token_paydunya IS NULL OR token_paydunya = '')");
        }

        try (Connection cnx = ConnexionBD.getConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql.toString())) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("Erreur suppression paiement : " + e.getMessage());
            return false;
        }
    }

    /**
     * Change le seul statut d'un paiement (valider un encaissement en attente,
     * annuler ou rembourser). On ne reecrit pas les autres colonnes : un
     * paiement ne doit jamais perdre silencieusement son montant, son mode ou
     * sa reference au passage.
     *
     * @param id     identifiant du paiement
     * @param statut EN_ATTENTE, PAYE, ANNULE, ECHEC, EXPIRE (VALIDE accepté en compatibilité)
     */
    public boolean changerStatut(int id, String statut) {
        if ("PAYE".equalsIgnoreCase(statut) || "VALIDE".equalsIgnoreCase(statut)) {
            throw new ValidationException(
                    "Un paiement ne peut être marqué payé que par le service d'encaissement.");
        }
        AuthorizationService.exiger("ANNULE".equalsIgnoreCase(statut)
                ? Permission.PAYMENT_REFUND
                : Permission.PAYMENT_CREATE);
        try (Connection cnx = ConnexionBD.getConnexion()) {
            return changerStatut(cnx, id, statut);
        } catch (SQLException e) {
            System.err.println("Erreur changement de statut paiement : " + e.getMessage());
            return false;
        }
    }

    public boolean changerStatut(Connection cnx, int id, String statut) throws SQLException {
        String sql = "UPDATE paiements SET statut = ? WHERE id = ?";
        try (PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setString(1, statut);
            ps.setInt(2, id);
            return ps.executeUpdate() == 1;
        }
    }

    public boolean mettreAJourStatutParReference(String reference, String statut) {
        if (reference == null || reference.isBlank()) {
            return false;
        }
        AuthorizationService.exiger("ANNULE".equalsIgnoreCase(statut)
                ? Permission.PAYMENT_REFUND
                : Permission.PAYMENT_CREATE);
        return mettreAJourStatutParReferenceSysteme(reference, statut);
    }

    public boolean mettreAJourStatutParReferenceSysteme(String reference, String statut) {
        if (reference == null || reference.isBlank()) {
            return false;
        }
        if ("PAYE".equalsIgnoreCase(statut) || "VALIDE".equalsIgnoreCase(statut)) {
            throw new ValidationException(
                    "Un paiement PayDunya doit être confirmé par le service de rapprochement.");
        }
        String sql = "UPDATE paiements SET statut = ? WHERE reference = ?";

        try (Connection cnx = ConnexionBD.getConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setString(1, statut);
            ps.setString(2, reference.trim());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("Erreur mise à jour statut paiement par référence : " + e.getMessage());
            return false;
        }
    }

    public boolean enregistrerToken(int paiementId, String tokenPaydunya) {
        return enregistrerCheckout(paiementId, null, tokenPaydunya, null);
    }

    public boolean enregistrerCheckout(int paiementId, String tokenPaydunya, String urlPaydunya) {
        return enregistrerCheckout(paiementId, null, tokenPaydunya, urlPaydunya);
    }

    public boolean enregistrerCheckout(int paiementId, String reference,
                                       String tokenPaydunya, String urlPaydunya) {
        if (!colonneTokenPresente()) {
            return false;
        }
        AuthorizationService.exiger(Permission.PAYMENT_CREATE);
        try (Connection cnx = ConnexionBD.getConnexion()) {
            return enregistrerCheckout(cnx, paiementId, reference, tokenPaydunya, urlPaydunya);
        } catch (SQLException e) {
            System.err.println("Erreur enregistrement token PayDunya : " + e.getMessage());
            return false;
        }
    }

    public boolean enregistrerCheckout(Connection cnx, int paiementId, String tokenPaydunya,
                                       String urlPaydunya) throws SQLException {
        return enregistrerCheckout(cnx, paiementId, null, tokenPaydunya, urlPaydunya);
    }

    public boolean enregistrerCheckout(Connection cnx, int paiementId, String reference,
                                       String tokenPaydunya, String urlPaydunya) throws SQLException {
        if (!colonneTokenPresente() || urlPaydunya != null && !colonneUrlPresente()) {
            return false;
        }
        boolean urlPresente = colonneUrlPresente();
        StringBuilder sql = new StringBuilder("UPDATE paiements SET ");
        if (reference != null) {
            sql.append("reference = ?, ");
        }
        sql.append("token_paydunya = ?");
        if (urlPresente) {
            sql.append(", url_paydunya = ?");
        }
        sql.append(" WHERE id = ? AND UPPER(statut) = 'EN_ATTENTE'");
        try (PreparedStatement ps = cnx.prepareStatement(sql.toString())) {
            int index = 1;
            if (reference != null) {
                ps.setString(index++, reference);
            }
            ps.setString(index++, tokenPaydunya);
            if (urlPresente) {
                ps.setString(index++, urlPaydunya);
            }
            ps.setInt(index, paiementId);
            return ps.executeUpdate() == 1;
        }
    }

    public boolean renouvelerCheckout(int paiementId, String reference, String tokenPaydunya,
                                      String urlPaydunya) {
        AuthorizationService.exiger(Permission.PAYMENT_CREATE);
        if (!colonneTokenPresente() || !colonneUrlPresente()) {
            return false;
        }
        String sql = "UPDATE paiements SET reference = ?, token_paydunya = ?, url_paydunya = ?, "
                + "statut = 'EN_ATTENTE', date_paiement = CURRENT_TIMESTAMP "
                + "WHERE id = ? AND UPPER(statut) IN ('ANNULE', 'ECHEC', 'EXPIRE')";
        try (Connection cnx = ConnexionBD.getConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setString(1, reference);
            ps.setString(2, tokenPaydunya);
            ps.setString(3, urlPaydunya);
            ps.setInt(4, paiementId);
            return ps.executeUpdate() == 1;
        } catch (SQLException e) {
            System.err.println("Erreur renouvellement checkout PayDunya : " + e.getMessage());
            return false;
        }
    }

    public List<Paiement> enAttenteAvecToken() {
        List<Paiement> paiements = new ArrayList<>();
        if (!colonneTokenPresente()) {
            return paiements;
        }
        String sql = "SELECT p.*, m.nom, m.prenom FROM paiements p "
                + "JOIN membres m ON m.id = p.membre_id "
                + "WHERE p.statut = 'EN_ATTENTE' AND p.token_paydunya IS NOT NULL AND p.token_paydunya <> '' "
                + "ORDER BY p.date_paiement DESC";

        try (Connection cnx = ConnexionBD.getConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                paiements.add(mapper(rs));
            }
        } catch (SQLException e) {
            System.err.println("Erreur liste paiements en attente avec token : " + e.getMessage());
        }
        return paiements;
    }

    /**
     * La presence de la colonne {@code token_paydunya} est verifiee une seule
     * fois par execution, puis memorisee : le cout est negligeable et cela
     * evite une requete de metadonnees a chaque paiement.
     */
    private static synchronized boolean colonneTokenPresente() {
        if (colonneTokenPresente == null) {
            colonneTokenPresente = detecterColonne("token_paydunya");
        }
        return colonneTokenPresente;
    }

    private static synchronized boolean colonneUrlPresente() {
        if (colonneUrlPresente == null) {
            colonneUrlPresente = detecterColonne("url_paydunya");
        }
        return colonneUrlPresente;
    }

    private static boolean detecterColonne(String nomColonne) {
        try (Connection cnx = ConnexionBD.getConnexion();
             ResultSet rs = cnx.getMetaData().getColumns(
                     cnx.getCatalog(), null, "paiements", nomColonne)) {
            return rs.next();
        } catch (SQLException e) {
            System.err.println("Erreur detection colonne " + nomColonne + " : " + e.getMessage());
            return false;
        }
    }

    private Paiement mapper(ResultSet rs) throws SQLException {
        Paiement p = new Paiement();
        p.setId(rs.getInt("id"));
        p.setMembreId(rs.getInt("membre_id"));
        p.setAbonnementId(rs.getInt("abonnement_id"));
        p.setMontant(rs.getDouble("montant"));
        if (rs.getTimestamp("date_paiement") != null) {
            p.setDatePaiement(rs.getTimestamp("date_paiement").toLocalDateTime());
        }
        p.setModePaiement(rs.getString("mode_paiement"));
        p.setStatut(rs.getString("statut"));
        p.setReference(rs.getString("reference"));
        try {
            p.setTokenPaydunya(rs.getString("token_paydunya"));
        } catch (SQLException ignore) {
            // Ancienne base sans la colonne : on laisse le token a null.
        }
        try {
            p.setUrlPaydunya(rs.getString("url_paydunya"));
        } catch (SQLException ignore) {
            // Ancienne base sans la colonne : on laisse l'URL a null.
        }
        p.setNomMembre(rs.getString("nom"));
        p.setPrenomMembre(rs.getString("prenom"));
        return p;
    }
}
