package com.sallesport.dao;

import com.sallesport.model.FactureDetail;
import com.sallesport.model.FacturePaiement;
import com.sallesport.model.LigneFacture;
import com.sallesport.model.StatutFacture;
import com.sallesport.model.TypeFacture;
import com.sallesport.payment.ModePaiement;
import com.sallesport.util.MatriculeUtil;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Accès aux factures et à leurs lignes.
 *
 * <p>La vue complète ({@link #trouverDetail(Connection, int)}) est chargée
 * par une seule requête de jointure ; les lignes suivent par une seconde
 * requête (une ligne par désignation). Toutes les méthodes transactionnelles
 * reçoivent la connexion de l'appelant pour rester dans la même transaction.</p>
 */
public class FacturePaiementDAO {

    private static final String COLONNES_ENTETE =
            "f.id, f.numero_facture, f.date_emission, f.type_facture, f.statut, "
                    + "f.sous_total, f.remise, f.montant_total, f.chemin_pdf, "
                    + "p.membre_id, p.mode_paiement, p.reference, "
                    + "m.numero_membre, m.nom, m.prenom, m.telephone, "
                    + "fo.numero_facture AS facture_origine_numero ";

    private static final String FROM_ENTETE =
            "FROM factures_paiement f "
                    + "LEFT JOIN paiements p ON p.id = f.paiement_id "
                    + "LEFT JOIN membres m ON m.id = p.membre_id "
                    + "LEFT JOIN factures_paiement fo ON fo.id = f.facture_origine_id ";

    /** Détail complet : en-tête + lignes. */
    public Optional<FactureDetail> trouverDetail(Connection connexion, int factureId) throws SQLException {
        Optional<FactureDetail> entete = trouverEntete(connexion, factureId);
        if (entete.isEmpty()) {
            return Optional.empty();
        }
        FactureDetail base = entete.get();
        List<LigneFacture> lignes = trouverLignes(connexion, factureId);
        return Optional.of(copierAvecLignes(base, lignes));
    }

    /** En-tête seul (sans les lignes). */
    public Optional<FactureDetail> trouverEntete(Connection connexion, int factureId) throws SQLException {
        String sql = "SELECT " + COLONNES_ENTETE + FROM_ENTETE + "WHERE f.id = ?";
        try (PreparedStatement ps = connexion.prepareStatement(sql)) {
            ps.setInt(1, factureId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(lireEntete(rs)) : Optional.empty();
            }
        }
    }

    /** Toutes les factures, de la plus récente à la plus ancienne. */
    public List<FactureDetail> listerToutes(Connection connexion) throws SQLException {
        String sql = "SELECT " + COLONNES_ENTETE + FROM_ENTETE
                + "ORDER BY f.date_emission DESC, f.id DESC";
        return lister(connexion, sql, null);
    }

    /** Factures d'un membre uniquement. */
    public List<FactureDetail> listerPourMembre(Connection connexion, int membreId) throws SQLException {
        String sql = "SELECT " + COLONNES_ENTETE + FROM_ENTETE
                + "WHERE p.membre_id = ? "
                + "ORDER BY f.date_emission DESC, f.id DESC";
        return lister(connexion, sql, membreId);
    }

    private List<FactureDetail> lister(Connection connexion, String sql, Integer membreId)
            throws SQLException {
        List<FactureDetail> resultat = new ArrayList<>();
        try (PreparedStatement ps = connexion.prepareStatement(sql)) {
            if (membreId != null) {
                ps.setInt(1, membreId);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    resultat.add(lireEntete(rs));
                }
            }
        }
        return resultat;
    }

    public List<LigneFacture> trouverLignes(Connection connexion, int factureId) throws SQLException {
        String sql = "SELECT id, facture_id, designation, detail, quantite, prix_unitaire "
                + "FROM lignes_facture WHERE facture_id = ? ORDER BY id";
        List<LigneFacture> lignes = new ArrayList<>();
        try (PreparedStatement ps = connexion.prepareStatement(sql)) {
            ps.setInt(1, factureId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    lignes.add(new LigneFacture(
                            rs.getInt("id"),
                            rs.getInt("facture_id"),
                            rs.getString("designation"),
                            rs.getString("detail"),
                            rs.getInt("quantite"),
                            rs.getDouble("prix_unitaire")));
                }
            }
        }
        return lignes;
    }

    private FactureDetail copierAvecLignes(FactureDetail source, List<LigneFacture> lignes) {
        return FactureDetail.builder()
                .id(source.getId())
                .membreId(source.getMembreId())
                .numero(source.getNumero())
                .dateEmission(source.getDateEmission())
                .type(source.getType())
                .statut(source.getStatut())
                .adherent(source.getAdherent())
                .paiement(source.getPaiement())
                .lignes(lignes)
                .sousTotal(source.getSousTotal())
                .remise(source.getRemise())
                .total(source.getTotal())
                .factureOrigineNumero(source.getFactureOrigineNumero())
                .cheminPdf(source.getCheminPdf())
                .build();
    }

    private FactureDetail lireEntete(ResultSet rs) throws SQLException {
        String prenom = rs.getString("prenom");
        String nom = rs.getString("nom");
        String nomComplet = (valeur(prenom) + " " + valeur(nom)).trim();
        String numeroAdherent = extraireNumeroAdherent(rs.getString("numero_membre"));

        return FactureDetail.builder()
                .id(rs.getInt("id"))
                .membreId(rs.getInt("membre_id"))
                .numero(rs.getString("numero_facture"))
                .dateEmission(lireDate(rs, "date_emission"))
                .type(TypeFacture.depuis(rs.getString("type_facture")))
                .statut(StatutFacture.depuis(rs.getString("statut")))
                .adherent(new FactureDetail.AdherentInfo(
                        nomComplet, numeroAdherent, rs.getString("telephone")))
                .paiement(new FactureDetail.PaiementInfo(
                        ModePaiement.fromCode(rs.getString("mode_paiement")),
                        rs.getString("reference")))
                .lignes(List.of())
                .sousTotal(rs.getDouble("sous_total"))
                .remise(rs.getDouble("remise"))
                .total(rs.getDouble("montant_total"))
                .factureOrigineNumero(rs.getString("facture_origine_numero"))
                .cheminPdf(rs.getString("chemin_pdf"))
                .build();
    }

    /**
     * Extrait le numéro d'adhérent lisible à partir du matricule.
     * Exemple : {@code GYM-000042} ou {@code MB0042} devient {@code 0042}.
     */
    private static String extraireNumeroAdherent(String matricule) {
        if (matricule == null || matricule.isBlank()) {
            return "";
        }
        String valeur = matricule.trim();
        java.util.regex.Matcher matcher = java.util.regex.Pattern.compile("\\d+").matcher(valeur);
        String dernierGroupe = null;
        while (matcher.find()) {
            dernierGroupe = matcher.group();
        }
        if (dernierGroupe == null) {
            return valeur;
        }
        try {
            long nombre = Long.parseLong(dernierGroupe);
            return String.format(java.util.Locale.ROOT, "%04d", nombre);
        } catch (NumberFormatException tropGrand) {
            return dernierGroupe;
        }
    }

    private static String valeur(String texte) {
        return texte == null ? "" : texte;
    }

    private static LocalDate lireDate(ResultSet rs, String colonne) throws SQLException {
        Date date = rs.getDate(colonne);
        if (date != null) {
            return date.toLocalDate();
        }
        Timestamp horodatage = rs.getTimestamp(colonne);
        return horodatage == null ? LocalDate.now() : horodatage.toLocalDateTime().toLocalDate();
    }

    /** Enregistre une facture et retourne son identifiant généré. */
    public int inserer(Connection connexion, FacturePaiement facture) throws SQLException {
        String sql = "INSERT INTO factures_paiement "
                + "(numero_facture, date_emission, montant_total, sous_total, remise, "
                + "type_facture, statut, paiement_id, facture_origine_id, chemin_pdf) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = connexion.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, facture.getNumeroFacture());
            ps.setDate(2, Date.valueOf(facture.getDateEmission()));
            ps.setDouble(3, facture.getMontantTotal());
            ps.setDouble(4, facture.getSousTotal());
            ps.setDouble(5, facture.getRemise());
            ps.setString(6, facture.getTypeFacture().name());
            ps.setString(7, facture.getStatut().name());
            ps.setInt(8, facture.getPaiementId());
            if (facture.getFactureOrigineId() == null) {
                ps.setNull(9, Types.INTEGER);
            } else {
                ps.setInt(9, facture.getFactureOrigineId());
            }
            if (facture.getCheminPdf() == null) {
                ps.setNull(10, Types.VARCHAR);
            } else {
                ps.setString(10, facture.getCheminPdf());
            }
            ps.executeUpdate();
            try (ResultSet cles = ps.getGeneratedKeys()) {
                if (cles.next()) {
                    int id = cles.getInt(1);
                    facture.setId(id);
                    return id;
                }
            }
        }
        throw new SQLException("La base n'a retourné aucun identifiant pour la facture.");
    }

    public void insererLignes(Connection connexion, int factureId, List<LigneFacture> lignes)
            throws SQLException {
        if (lignes == null || lignes.isEmpty()) {
            throw new SQLException("Une facture doit contenir au moins une ligne.");
        }
        String sql = "INSERT INTO lignes_facture "
                + "(facture_id, designation, detail, quantite, prix_unitaire) VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement ps = connexion.prepareStatement(sql)) {
            for (LigneFacture ligne : lignes) {
                ps.setInt(1, factureId);
                ps.setString(2, ligne.getDesignation());
                if (ligne.getDetail() == null) {
                    ps.setNull(3, Types.VARCHAR);
                } else {
                    ps.setString(3, ligne.getDetail());
                }
                ps.setInt(4, ligne.getQuantite());
                ps.setDouble(5, ligne.getPrixUnitaire());
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    /**
     * Incrémente et retourne le compteur de l'année, sous verrou.
     * À appeler dans la transaction qui insère la facture.
     */
    public int prochainNumero(Connection connexion, int annee) throws SQLException {
        String creer = "INSERT INTO compteurs_facture (annee, dernier_numero) VALUES (?, 0) "
                + "ON DUPLICATE KEY UPDATE dernier_numero = dernier_numero";
        try (PreparedStatement ps = connexion.prepareStatement(creer)) {
            ps.setInt(1, annee);
            ps.executeUpdate();
        }

        int dernier;
        String lire = "SELECT dernier_numero FROM compteurs_facture WHERE annee = ? FOR UPDATE";
        try (PreparedStatement ps = connexion.prepareStatement(lire)) {
            ps.setInt(1, annee);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new SQLException("Compteur de facture introuvable pour l'année " + annee + ".");
                }
                dernier = rs.getInt(1);
            }
        }

        int suivant = dernier + 1;
        String mettreAJour = "UPDATE compteurs_facture SET dernier_numero = ? WHERE annee = ?";
        try (PreparedStatement ps = connexion.prepareStatement(mettreAJour)) {
            ps.setInt(1, suivant);
            ps.setInt(2, annee);
            ps.executeUpdate();
        }
        return suivant;
    }

    public boolean numeroExiste(Connection connexion, String numero) throws SQLException {
        String sql = "SELECT COUNT(*) FROM factures_paiement WHERE numero_facture = ?";
        try (PreparedStatement ps = connexion.prepareStatement(sql)) {
            ps.setString(1, numero);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        }
    }

    public Optional<FacturePaiement> trouverEntite(Connection connexion, int id) throws SQLException {
        String sql = "SELECT id, numero_facture, date_emission, type_facture, statut, "
                + "sous_total, remise, montant_total, paiement_id, facture_origine_id, chemin_pdf "
                + "FROM factures_paiement WHERE id = ?";
        try (PreparedStatement ps = connexion.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                FacturePaiement facture = new FacturePaiement();
                facture.setId(rs.getInt("id"));
                facture.setNumeroFacture(rs.getString("numero_facture"));
                facture.setDateEmission(lireDate(rs, "date_emission"));
                facture.setTypeFacture(TypeFacture.depuis(rs.getString("type_facture")));
                facture.setStatut(StatutFacture.depuis(rs.getString("statut")));
                facture.setSousTotal(rs.getDouble("sous_total"));
                facture.setRemise(rs.getDouble("remise"));
                facture.setMontantTotal(rs.getDouble("montant_total"));
                facture.setPaiementId(rs.getInt("paiement_id"));
                int origine = rs.getInt("facture_origine_id");
                facture.setFactureOrigineId(rs.wasNull() ? null : origine);
                facture.setCheminPdf(rs.getString("chemin_pdf"));
                return Optional.of(facture);
            }
        }
    }

    public Optional<Integer> trouverIdParPaiement(Connection connexion, int paiementId)
            throws SQLException {
        String sql = "SELECT id FROM factures_paiement WHERE paiement_id = ?";
        try (PreparedStatement ps = connexion.prepareStatement(sql)) {
            ps.setInt(1, paiementId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(rs.getInt(1)) : Optional.empty();
            }
        }
    }

    public Optional<Double> trouverMontantTotalParPaiement(Connection connexion, int paiementId)
            throws SQLException {
        String sql = "SELECT montant_total FROM factures_paiement WHERE paiement_id = ?";
        try (PreparedStatement ps = connexion.prepareStatement(sql)) {
            ps.setInt(1, paiementId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(rs.getDouble(1)) : Optional.empty();
            }
        }
    }

    /** Change le statut ; refuse de « ressusciter » une facture annulée. */
    public boolean changerStatut(Connection connexion, int factureId, StatutFacture statut)
            throws SQLException {
        String sql = "UPDATE factures_paiement SET statut = ? "
                + "WHERE id = ? AND statut <> 'ANNULEE'";
        try (PreparedStatement ps = connexion.prepareStatement(sql)) {
            ps.setString(1, statut.name());
            ps.setInt(2, factureId);
            return ps.executeUpdate() == 1;
        }
    }

    public void enregistrerCheminPdf(Connection connexion, int factureId, String chemin)
            throws SQLException {
        String sql = "UPDATE factures_paiement SET chemin_pdf = ? WHERE id = ?";
        try (PreparedStatement ps = connexion.prepareStatement(sql)) {
            ps.setString(1, chemin);
            ps.setInt(2, factureId);
            ps.executeUpdate();
        }
    }
}
