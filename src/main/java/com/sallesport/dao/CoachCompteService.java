package com.sallesport.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.text.Normalizer;
import java.util.Locale;

import com.sallesport.database.TransactionManager;
import com.sallesport.exception.ConflictException;
import com.sallesport.exception.NotFoundException;
import com.sallesport.model.Coach;
import com.sallesport.security.AuthorizationService;
import com.sallesport.security.PasswordService;
import com.sallesport.shared.enums.Permission;

/** Crée atomiquement une fiche coach, son compte et leur association. */
public final class CoachCompteService {

    private static final int LONGUEUR_MAX_IDENTIFIANT = 50;

    public record IdentifiantsTemporaires(String identifiant, String motDePasse) {
    }

    private record Creation(int coachId, IdentifiantsTemporaires identifiants) {
    }

    /**
     * Crée le coach et un compte COACH actif. Le mot de passe n'est rendu
     * qu'une seule fois et son changement est imposé à la première connexion.
     */
    public IdentifiantsTemporaires enregistrer(Coach coach) {
        AuthorizationService.exiger(Permission.COACH_ACCOUNT_LINK);

        String motDePasse = MembreCompteService.genererMotDePasseTemporaire();
        String condensat = PasswordService.hacher(motDePasse);
        Creation creation = TransactionManager.executer(cnx -> {
            int coachId = insererCoach(cnx, coach);
            String identifiant = identifiantDisponible(cnx,
                    identifiantBase(coach.getPrenom(), coach.getNom()));
            int utilisateurId;
            try {
                utilisateurId = insererCompte(cnx, identifiant, condensat);
            } catch (SQLException e) {
                if (e.getErrorCode() == 1062) {
                    throw new ConflictException(
                            "L'identifiant de connexion généré vient d'être pris. Réessayez l'enregistrement.");
                }
                throw e;
            }
            associer(cnx, coachId, utilisateurId);
            return new Creation(coachId, new IdentifiantsTemporaires(identifiant, motDePasse));
        });

        coach.setId(creation.coachId());
        coach.setUsername(creation.identifiants().identifiant());
        coach.setStatut("ACTIF");
        return creation.identifiants();
    }

    static String identifiantBase(String prenom, String nom) {
        String identifiant = "coach." + segment(prenom) + "." + segment(nom);
        identifiant = identifiant.replaceAll("\\.+", ".").replaceAll("^\\.|\\.$", "");
        return identifiant.substring(0, Math.min(identifiant.length(), LONGUEUR_MAX_IDENTIFIANT - 5));
    }

    private static String segment(String texte) {
        String sansAccents = Normalizer.normalize(texte == null ? "" : texte, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
        return sansAccents.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", ".")
                .replaceAll("^\\.|\\.$", "");
    }

    private static String identifiantDisponible(Connection cnx, String base) throws SQLException {
        String sql = "SELECT 1 FROM utilisateurs WHERE username = ?";
        try (PreparedStatement ps = cnx.prepareStatement(sql)) {
            for (int numero = 1; numero <= 100_000; numero++) {
                String suffixe = numero == 1 ? "" : "." + numero;
                int longueurBase = LONGUEUR_MAX_IDENTIFIANT - suffixe.length();
                String identifiant = base.substring(0, Math.min(base.length(), longueurBase)) + suffixe;
                ps.setString(1, identifiant);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        return identifiant;
                    }
                }
            }
        }
        throw new ConflictException("Aucun identifiant de connexion disponible pour ce coach.");
    }

    private static int insererCoach(Connection cnx, Coach coach) throws SQLException {
        String sql = "INSERT INTO coachs "
                + "(nom, prenom, telephone, email, specialite, salaire, disponibilite) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = cnx.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, coach.getNom());
            ps.setString(2, coach.getPrenom());
            ps.setString(3, coach.getTelephone());
            ps.setString(4, coach.getEmail());
            ps.setString(5, coach.getSpecialite());
            ps.setDouble(6, coach.getSalaire());
            ps.setString(7, coach.getDisponibilite());
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) {
                    return rs.getInt(1);
                }
            }
        }
        throw new NotFoundException("La fiche du coach créée n'a pas pu être identifiée.");
    }

    private static int insererCompte(Connection cnx, String identifiant, String condensat)
            throws SQLException {
        String sql = "INSERT INTO utilisateurs "
                + "(username, password_hash, type, statut, changement_mot_de_passe_requis) "
                + "VALUES (?, ?, 'COACH', 'ACTIF', 1)";
        try (PreparedStatement ps = cnx.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, identifiant);
            ps.setString(2, condensat);
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) {
                    return rs.getInt(1);
                }
            }
        }
        throw new NotFoundException("Le compte du coach créé n'a pas pu être identifié.");
    }

    private static void associer(Connection cnx, int coachId, int utilisateurId) throws SQLException {
        try (PreparedStatement ps = cnx.prepareStatement(
                "INSERT INTO coach_utilisateurs(coach_id,utilisateur_id) VALUES(?,?)")) {
            ps.setInt(1, coachId);
            ps.setInt(2, utilisateurId);
            ps.executeUpdate();
        }
    }
}
