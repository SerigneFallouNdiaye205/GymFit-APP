package com.sallesport.dao;

import com.sallesport.database.ConnectionManager;
import com.sallesport.exception.DatabaseException;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;

/**
 * Acces a la table {@code utilisateurs}.
 *
 * <p>Le DAO ne compare plus le mot de passe. Il se contente de restituer le
 * condensat enregistre ; la verification est faite par
 * {@link com.sallesport.security.PasswordService}. Cette separation est
 * volontaire : la decision « le mot de passe est-il correct » releve de la
 * securite, pas de l'acces aux donnees, et une requete SQL ne peut de toute
 * facon pas evaluer un hachage BCrypt.</p>
 */
public class UtilisateurDAO {

    private static final String COLONNES =
            "id, username, password_hash, type, statut, numero_membre, changement_mot_de_passe_requis";

    /**
     * Recupere un compte par son identifiant de connexion.
     *
     * @return le compte, ou null s'il n'existe pas
     */
    public CompteUtilisateur chercherParUsername(String username) {
        return chercher(
                "SELECT " + COLONNES + " FROM utilisateurs WHERE username = ?", username);
    }

    /**
     * Recupere le compte rattache a une fiche membre (lien numero_membre).
     *
     * @return le compte, ou null si aucune fiche ne porte ce numero
     */
    public CompteUtilisateur chercherParNumeroMembre(String numeroMembre) {
        return chercher(
                "SELECT " + COLONNES + " FROM utilisateurs WHERE numero_membre = ?", numeroMembre);
    }

    /** Lecture d'une ligne unique : le SQL varie, la lecture est commune. */
    private CompteUtilisateur chercher(String sql, String valeur) {

        try (Connection cnx = ConnectionManager.obtenirConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql)) {

            ps.setString(1, valeur);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return new CompteUtilisateur(
                            rs.getInt("id"),
                            rs.getString("username"),
                            rs.getString("password_hash"),
                            rs.getString("type"),
                            rs.getString("statut"),
                            rs.getString("numero_membre"),
                            rs.getBoolean("changement_mot_de_passe_requis")
                    );
                }
            }

        } catch (SQLException e) {
            throw new DatabaseException(
                    "Impossible de verifier les identifiants.", e
            );
        }

        return null;
    }

    /**
     * Recupere un compte d'equipe par son identifiant numerique.
     *
     * <p>Lecture utilisee par l'ecran « Mon profil » : elle restitue la photo
     * et l'etat du compte sans jamais exposer le condensat du mot de passe.</p>
     *
     * @return le compte, ou null s'il n'existe pas
     */
    public CompteAgent chercherAgentParId(int id) {
        String sql = "SELECT id, username, type, statut, photo, date_derniere_connexion "
                + "FROM utilisateurs WHERE id = ?";

        try (Connection cnx = ConnectionManager.obtenirConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql)) {

            ps.setInt(1, id);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    Timestamp connexion = rs.getTimestamp("date_derniere_connexion");
                    return new CompteAgent(
                            rs.getInt("id"),
                            rs.getString("username"),
                            rs.getString("type"),
                            rs.getString("statut"),
                            rs.getString("photo"),
                            connexion == null ? null : connexion.toLocalDateTime()
                    );
                }
            }

        } catch (SQLException e) {
            throw new DatabaseException("Impossible de lire le profil du compte.", e);
        }

        return null;
    }

    /** Enregistre la photo de profil d'un compte d'equipe. */
    public void modifierPhoto(int utilisateurId, String photo) {
        String sql = "UPDATE utilisateurs SET photo = ? WHERE id = ?";

        try (Connection cnx = ConnectionManager.obtenirConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql)) {

            ps.setString(1, photo);
            ps.setInt(2, utilisateurId);
            ps.executeUpdate();

        } catch (SQLException e) {
            throw new DatabaseException("La photo du profil n'a pas pu etre enregistree.", e);
        }
    }

    /**
     * Relie un compte a la fiche membre qu'il represente.
     *
     * <p>L'inscription publique laisse choisir un identifiant libre ; sans ce
     * lien, l'espace membre ne saurait plus quelle fiche charger. Un compte
     * non membre passe {@code null} et reste sans lien.</p>
     */
    public void lierMembre(int utilisateurId, String numeroMembre) {
        String sql = "UPDATE utilisateurs SET numero_membre = ? WHERE id = ?";

        try (Connection cnx = ConnectionManager.obtenirConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql)) {

            ps.setString(1, numeroMembre);
            ps.setInt(2, utilisateurId);
            ps.executeUpdate();

        } catch (SQLException e) {
            throw new DatabaseException(
                    "Impossible de relier le compte a sa fiche membre.", e
            );
        }
    }

    /**
     * Change le condensat du mot de passe d'un compte.
     *
     * <p>Appele par la reinitialisation depuis l'ecran de connexion, apres
     * verification de l'email. Le hachage est deja effectue par l'appelant
     * via {@link com.sallesport.security.PasswordService}.</p>
     */
    public void modifierMotDePasse(int utilisateurId, String condensat) {
        String sql = "UPDATE utilisateurs SET password_hash = ?, changement_mot_de_passe_requis = 0 "
                + "WHERE id = ?";

        try (Connection cnx = ConnectionManager.obtenirConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql)) {

            ps.setString(1, condensat);
            ps.setInt(2, utilisateurId);
            ps.executeUpdate();

        } catch (SQLException e) {
            throw new DatabaseException(
                    "Impossible de modifier le mot de passe.", e
            );
        }
    }

    /** Consigne l'heure de la reussite de connexion. */
    public void enregistrerConnexion(int utilisateurId) {
        String sql = "UPDATE utilisateurs SET date_derniere_connexion = ? WHERE id = ?";

        try (Connection cnx = ConnectionManager.obtenirConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql)) {

            ps.setTimestamp(1, Timestamp.valueOf(LocalDateTime.now()));
            ps.setInt(2, utilisateurId);
            ps.executeUpdate();

        } catch (SQLException e) {
            throw new DatabaseException(
                    "Connexion reussie, mais l'heure n'a pas pu etre consignee.", e
            );
        }
    }

    /** Ecrit un nouveau condensat pour un compte. */
    public void changerMotDePasse(int utilisateurId, String condensat) {
        String sql = "UPDATE utilisateurs SET password_hash = ?, changement_mot_de_passe_requis = 0 "
                + "WHERE id = ?";

        try (Connection cnx = ConnectionManager.obtenirConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql)) {

            ps.setString(1, condensat);
            ps.setInt(2, utilisateurId);
            ps.executeUpdate();

        } catch (SQLException e) {
            throw new DatabaseException(
                    "Le mot de passe n'a pas pu etre enregistre.", e
            );
        }
    }

    /**
     * Cree un compte et rend son identifiant.
     *
     * <p>Appele par l'inscription publique : le hachage du mot de passe est
     * deja effectue par l'appelant via
     * {@link com.sallesport.security.PasswordService}.</p>
     */
    public int creer(String username, String condensat, String type, String statut) {
        String sql = "INSERT INTO utilisateurs (username, password_hash, type, statut) "
                + "VALUES (?, ?, ?, ?)";

        try (Connection cnx = ConnectionManager.obtenirConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql, PreparedStatement.RETURN_GENERATED_KEYS)) {

            ps.setString(1, username);
            ps.setString(2, condensat);
            ps.setString(3, type);
            ps.setString(4, statut);
            ps.executeUpdate();

            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) {
                    return rs.getInt(1);
                }
            }

            throw new DatabaseException("Le compte cree n'a pas pu etre identifie.", null);

        } catch (SQLException e) {
            throw new DatabaseException("Le compte n'a pas pu etre cree.", e);
        }
    }

    /**
     * Liste les comptes d'equipe (tout sauf les adherents), sans condensat.
     *
     * <p>Utilise par l'ecran {@code gestion-utilisateurs} : les comptes
     * MEMBRE sont geres par l'inscription et ne sont pas des comptes
     * d'equipent.</p>
     */
    public java.util.List<CompteAgent> listerAgents() {
        String sql = "SELECT id, username, type, statut, photo, date_derniere_connexion "
                + "FROM utilisateurs WHERE type <> 'MEMBRE' ORDER BY type, username";

        java.util.List<CompteAgent> comptes = new java.util.ArrayList<>();

        try (Connection cnx = ConnectionManager.obtenirConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                Timestamp connexion = rs.getTimestamp("date_derniere_connexion");
                comptes.add(new CompteAgent(
                        rs.getInt("id"),
                        rs.getString("username"),
                        rs.getString("type"),
                        rs.getString("statut"),
                        rs.getString("photo"),
                        connexion == null ? null : connexion.toLocalDateTime()
                ));
            }

        } catch (SQLException e) {
            throw new DatabaseException("Impossible de lister les comptes utilisateurs.", e);
        }

        return comptes;
    }

    /** Vrai si l'identifiant de connexion est deja pris. */
    public boolean usernameExiste(String username) {
        String sql = "SELECT COUNT(*) FROM utilisateurs WHERE username = ?";

        try (Connection cnx = ConnectionManager.obtenirConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql)) {

            ps.setString(1, username);

            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }

        } catch (SQLException e) {
            throw new DatabaseException("Impossible de verifier l'identifiant.", e);
        }
    }

    /** Bascule l'etat d'un compte : ACTIF pour le reactiver, INACTIF pour le suspendre. */
    public void changerStatut(int utilisateurId, String statut) {
        String sql = "UPDATE utilisateurs SET statut = ? WHERE id = ?";

        try (Connection cnx = ConnectionManager.obtenirConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql)) {

            ps.setString(1, statut);
            ps.setInt(2, utilisateurId);
            ps.executeUpdate();

        } catch (SQLException e) {
            throw new DatabaseException("Le statut du compte n'a pas pu etre modifie.", e);
        }
    }

    /**
     * Compte les comptes utilisables.
     *
     * <p>Utilise par l'ecran d'administration pour verifier qu'il reste au
     * moins un administrateur actif, condition pour interdire la desactivation
     * du dernier.</p>
     */
    public int compterAdministratursActifs() {
        String sql = "SELECT COUNT(*) FROM utilisateurs "
                + "WHERE type = 'ADMINISTRATEUR' AND statut = 'ACTIF'";

        try (Connection cnx = ConnectionManager.obtenirConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            return rs.next() ? rs.getInt(1) : 0;

        } catch (SQLException e) {
            throw new DatabaseException(
                    "Impossible de verifier les administrateurs actifs.", e
            );
        }
    }
}
