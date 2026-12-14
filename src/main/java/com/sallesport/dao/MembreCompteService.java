package com.sallesport.dao;

import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;

import com.sallesport.database.ConnectionManager;
import com.sallesport.exception.DatabaseException;
import com.sallesport.model.Membre;
import com.sallesport.security.PasswordService;
import com.sallesport.util.QrUtil;

/** Enregistre une fiche membre et s'assure qu'elle dispose d'un compte de connexion. */
public final class MembreCompteService {

    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789";
    private static final SecureRandom ALEATOIRE = new SecureRandom();

    public record IdentifiantsTemporaires(String identifiant, String motDePasse) {
    }

    /**
     * Inscription publique : crée la fiche et son compte dans une seule
     * transaction. Le matricule devient automatiquement l'identifiant unique.
     */
    public String inscrirePubliquement(Membre membre, String motDePasse) {
        try (Connection connexion = ConnectionManager.obtenirConnexion()) {
            connexion.setAutoCommit(false);
            try {
                insererMembre(connexion, membre);

                String condensat = PasswordService.hacher(motDePasse);
                String insertion = "INSERT INTO utilisateurs "
                        + "(username, password_hash, type, statut, numero_membre, "
                        + "changement_mot_de_passe_requis) "
                        + "VALUES (?, ?, 'MEMBRE', 'ACTIF', ?, 0)";
                try (PreparedStatement ps = connexion.prepareStatement(insertion)) {
                    ps.setString(1, membre.getNumeroMembre());
                    ps.setString(2, condensat);
                    ps.setString(3, membre.getNumeroMembre());
                    ps.executeUpdate();
                }

                connexion.commit();
                return membre.getNumeroMembre();
            } catch (SQLException | RuntimeException e) {
                try {
                    connexion.rollback();
                } catch (SQLException rollback) {
                    e.addSuppressed(rollback);
                }
                if (e instanceof SQLException sql) {
                    throw new DatabaseException(
                            "L'inscription n'a pas pu être enregistrée.", sql);
                }
                throw e;
            }
        } catch (SQLException e) {
            throw new DatabaseException("La base de données ne répond pas.", e);
        }
    }

    /**
     * Enregistre la fiche et crée, si nécessaire, un compte lié dans la même
     * transaction. Le mot de passe temporaire est retourné une seule fois.
     */
    public IdentifiantsTemporaires enregistrer(Membre membre, boolean creation) {
        try (Connection connexion = ConnectionManager.obtenirConnexion()) {
            connexion.setAutoCommit(false);
            try {
                if (creation) {
                    insererMembre(connexion, membre);
                } else {
                    modifierMembre(connexion, membre);
                }
                IdentifiantsTemporaires identifiants = assurerCompte(
                        connexion, membre.getNumeroMembre(), membre.getStatut());
                connexion.commit();
                return identifiants;
            } catch (SQLException | RuntimeException e) {
                try {
                    connexion.rollback();
                } catch (SQLException rollback) {
                    e.addSuppressed(rollback);
                }
                if (e instanceof SQLException sql) {
                    throw new DatabaseException("Le dossier et le compte de l'adhérent n'ont pas pu être enregistrés.",
                            sql);
                }
                throw e;
            }
        } catch (SQLException e) {
            throw new DatabaseException("La base de données ne répond pas.", e);
        }
    }

    private static void insererMembre(Connection connexion, Membre membre) throws SQLException {
        String sql = "INSERT INTO membres (numero_membre, nom, prenom, sexe, date_naissance, "
                + "telephone, email, adresse, objectif, poids, taille, photo, "
                + "date_inscription, statut, qr_token) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = connexion.prepareStatement(sql)) {
            ps.setString(1, membre.getNumeroMembre());
            ps.setString(2, membre.getNom());
            ps.setString(3, membre.getPrenom());
            ps.setString(4, membre.getSexe());
            ps.setDate(5, membre.getDateNaissance() == null ? null : Date.valueOf(membre.getDateNaissance()));
            ps.setString(6, membre.getTelephone());
            ps.setString(7, membre.getEmail());
            ps.setString(8, membre.getAdresse());
            ps.setString(9, membre.getObjectif());
            if (membre.getPoids() == null) ps.setNull(10, java.sql.Types.DECIMAL);
            else ps.setBigDecimal(10, java.math.BigDecimal.valueOf(membre.getPoids()));
            if (membre.getTaille() == null) ps.setNull(11, java.sql.Types.DECIMAL);
            else ps.setBigDecimal(11, java.math.BigDecimal.valueOf(membre.getTaille()));
            ps.setString(12, membre.getPhoto());
            ps.setDate(13, Date.valueOf(membre.getDateInscription() == null
                    ? LocalDate.now() : membre.getDateInscription()));
            ps.setString(14, membre.getStatut() == null ? "ACTIF" : membre.getStatut());
            String jeton = membre.getQrToken() == null || membre.getQrToken().isBlank()
                    ? QrUtil.nouveauJeton()
                    : membre.getQrToken();
            ps.setString(15, jeton);
            membre.setQrToken(jeton);
            ps.executeUpdate();
        }
    }

    private static void modifierMembre(Connection connexion, Membre membre) throws SQLException {
        String sql = "UPDATE membres SET nom=?, prenom=?, sexe=?, date_naissance=?, telephone=?, "
                + "email=?, adresse=?, photo=?, statut=? WHERE id=?";
        try (PreparedStatement ps = connexion.prepareStatement(sql)) {
            ps.setString(1, membre.getNom());
            ps.setString(2, membre.getPrenom());
            ps.setString(3, membre.getSexe());
            ps.setDate(4, membre.getDateNaissance() == null ? null : Date.valueOf(membre.getDateNaissance()));
            ps.setString(5, membre.getTelephone());
            ps.setString(6, membre.getEmail());
            ps.setString(7, membre.getAdresse());
            ps.setString(8, membre.getPhoto());
            ps.setString(9, membre.getStatut());
            ps.setInt(10, membre.getId());
            if (ps.executeUpdate() == 0) {
                throw new SQLException("La fiche de l'adhérent n'existe plus.");
            }
        }
    }

    private static IdentifiantsTemporaires assurerCompte(Connection connexion, String numeroMembre, String statutMembre)
            throws SQLException {
        String sqlLie = "SELECT id, type FROM utilisateurs WHERE numero_membre = ? FOR UPDATE";
        try (PreparedStatement ps = connexion.prepareStatement(sqlLie)) {
            ps.setString(1, numeroMembre);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    if (!"MEMBRE".equalsIgnoreCase(rs.getString("type"))) {
                        throw new IllegalStateException("Le numéro d'adhérent est lié à un compte non membre.");
                    }
                    return null;
                }
            }
        }

        String sqlExistant = "SELECT id, type, numero_membre FROM utilisateurs WHERE username = ? FOR UPDATE";
        Integer compteExistant = null;
        String typeExistant = null;
        String numeroLie = null;
        try (PreparedStatement ps = connexion.prepareStatement(sqlExistant)) {
            ps.setString(1, numeroMembre);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    compteExistant = rs.getInt("id");
                    typeExistant = rs.getString("type");
                    numeroLie = rs.getString("numero_membre");
                }
            }
        }
        if (compteExistant != null) {
            if (!"MEMBRE".equalsIgnoreCase(typeExistant)
                    || (numeroLie != null && !numeroMembre.equals(numeroLie))) {
                throw new IllegalStateException(
                        "L'identifiant de connexion de cet adhérent est déjà utilisé.");
            }
            try (PreparedStatement lier = connexion.prepareStatement(
                    "UPDATE utilisateurs SET numero_membre = ? WHERE id = ?")) {
                lier.setString(1, numeroMembre);
                lier.setInt(2, compteExistant);
                lier.executeUpdate();
            }
            return null;
        }

        String motDePasse = genererMotDePasseTemporaire();
        String condensat = PasswordService.hacher(motDePasse);
        String insertion = "INSERT INTO utilisateurs "
                + "(username, password_hash, type, statut, numero_membre, changement_mot_de_passe_requis) "
                + "VALUES (?, ?, 'MEMBRE', ?, ?, 1)";
        try (PreparedStatement ps = connexion.prepareStatement(insertion)) {
            ps.setString(1, numeroMembre);
            ps.setString(2, condensat);
            ps.setString(3, "ACTIF".equalsIgnoreCase(statutMembre) ? "ACTIF" : "INACTIF");
            ps.setString(4, numeroMembre);
            ps.executeUpdate();
        }
        return new IdentifiantsTemporaires(numeroMembre, motDePasse);
    }

    static String genererMotDePasseTemporaire() {
        char[] caracteres = new char[20];
        caracteres[0] = 'G';
        caracteres[1] = 'f';
        caracteres[2] = '7';
        for (int i = 3; i < caracteres.length; i++) {
            caracteres[i] = ALPHABET.charAt(ALEATOIRE.nextInt(ALPHABET.length()));
        }
        return new String(caracteres);
    }
}
