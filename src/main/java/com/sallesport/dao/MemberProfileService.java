package com.sallesport.dao;

import com.sallesport.database.ConnectionManager;
import com.sallesport.exception.AppException;
import com.sallesport.exception.AuthorizationException;
import com.sallesport.exception.DatabaseException;
import com.sallesport.exception.NotFoundException;
import com.sallesport.model.ProfilMembre;
import com.sallesport.security.AuthorizationService;
import com.sallesport.security.MemberIdentity;
import com.sallesport.shared.enums.Permission;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/** Lecture du profil strictement rattaché au compte membre courant. */
public class MemberProfileService {

    public ProfilMembre lireMonProfil() {
        AuthorizationService.exiger(Permission.PROGRAM_READ);
        String numeroMembre = MemberIdentity.numeroMembreCourant();
        String sql = "SELECT id,numero_membre,nom,prenom,sexe,date_naissance,telephone,email,"
                + "adresse,photo,date_inscription,statut FROM membres "
                + "WHERE BINARY numero_membre=BINARY ?";
        try (Connection cnx = ConnectionManager.obtenirConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setString(1, numeroMembre);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new NotFoundException("Aucun membre ne correspond au compte connecté.");
                }
                return new ProfilMembre(rs.getInt("id"), rs.getString("numero_membre"),
                        rs.getString("nom"), rs.getString("prenom"), rs.getString("sexe"),
                        rs.getDate("date_naissance") == null ? null : rs.getDate("date_naissance").toLocalDate(),
                        rs.getString("telephone"), rs.getString("email"), rs.getString("adresse"),
                        rs.getString("photo"),
                        rs.getDate("date_inscription") == null ? null : rs.getDate("date_inscription").toLocalDate(),
                        rs.getString("statut"));
            }
        } catch (AuthorizationException | NotFoundException e) {
            throw e;
        } catch (AppException e) {
            throw e;
        } catch (SQLException e) {
            throw new DatabaseException("La lecture de votre profil a échoué.", e);
        }
    }

    /**
     * Enregistre les coordonnées et la photo du membre connecté.
     *
     * <p>Seule la fiche liée au compte est modifiable : le numéro d'adhérent,
     * le nom et la date de naissance restent gérés par l'accueil. La photo est
     * un chemin déjà déposé par {@link com.sallesport.util.PhotoMembre}.</p>
     */
    public void mettreAJourContact(String telephone, String email, String adresse, String photo) {
        AuthorizationService.exiger(Permission.PROFILE_UPDATE);
        String numeroMembre = MemberIdentity.numeroMembreCourant();
        String sql = "UPDATE membres SET telephone = ?, email = ?, adresse = ?, photo = ? "
                + "WHERE BINARY numero_membre = BINARY ?";
        try (Connection cnx = ConnectionManager.obtenirConnexion();
             PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setString(1, vide(telephone));
            ps.setString(2, vide(email));
            ps.setString(3, vide(adresse));
            ps.setString(4, photo);
            ps.setString(5, numeroMembre);
            if (ps.executeUpdate() == 0) {
                throw new NotFoundException("Aucune fiche membre ne correspond au compte connecté.");
            }
        } catch (AppException e) {
            throw e;
        } catch (SQLException e) {
            throw new DatabaseException("L'enregistrement de votre profil a échoué.", e);
        }
    }

    private static String vide(String valeur) {
        return valeur == null ? "" : valeur.trim();
    }
}
