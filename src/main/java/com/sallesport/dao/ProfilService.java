package com.sallesport.dao;

import com.sallesport.exception.AuthorizationException;
import com.sallesport.exception.NotFoundException;
import com.sallesport.model.ProfilMembre;
import com.sallesport.security.AuthorizationService;
import com.sallesport.security.CurrentUser;
import com.sallesport.security.SessionManager;
import com.sallesport.shared.enums.Permission;
import com.sallesport.shared.enums.Role;

/**
 * Profil du compte connecte, quel que soit son role.
 *
 * <p>Un adherent possede une fiche {@code membres} (nom, contact, photo) ; un
 * compte d'equipe vit uniquement dans {@code utilisateurs} (identifiant, role,
 * photo). La coquille et l'ecran « Mon profil » n'ont pas a connaitre cette
 * difference : cette facade resout la bonne source et applique la permission
 * {@link Permission#PROFILE_UPDATE} avant toute ecriture.</p>
 */
public class ProfilService {

    private final MemberProfileService memberProfileService = new MemberProfileService();
    private final UtilisateurDAO utilisateurDAO = new UtilisateurDAO();

    /** Vrai si le compte connecte represente un adherent. */
    public boolean estMembre() {
        return SessionManager.getUtilisateur().role() == Role.MEMBRE;
    }

    /** Profil complet de l'adherent connecte. */
    public ProfilMembre lireProfilMembre() {
        return memberProfileService.lireMonProfil();
    }

    /** Compte d'equipe connecte (sans condensat de mot de passe). */
    public CompteAgent lireCompteAgent() {
        CurrentUser utilisateur = SessionManager.getUtilisateur();
        CompteAgent agent = utilisateurDAO.chercherAgentParId(utilisateur.id());
        if (agent == null) {
            throw new NotFoundException("Le compte connecte est introuvable.");
        }
        return agent;
    }

    /**
     * Photo actuelle du compte connecte, ou {@code null} si elle est absente
     * ou illisible. Ne leve jamais : la coquille doit s'afficher meme si la
     * base est momentanement injoignable.
     */
    public String photoCourante() {
        try {
            if (estMembre()) {
                return lireProfilMembre().photo();
            }
            return lireCompteAgent().photo();
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** Met a jour les coordonnees et la photo de l'adherent connecte. */
    public void enregistrerProfilMembre(String telephone, String email, String adresse, String photo) {
        memberProfileService.mettreAJourContact(telephone, email, adresse, photo);
    }

    /** Met a jour la photo du compte d'equipe connecte. */
    public void enregistrerPhotoAgent(String photo) {
        AuthorizationService.exiger(Permission.PROFILE_UPDATE);
        CurrentUser utilisateur = SessionManager.getUtilisateur();
        if (utilisateur.role() == Role.MEMBRE) {
            throw new AuthorizationException(
                    "Un adherent modifie sa photo depuis sa fiche membre.");
        }
        utilisateurDAO.modifierPhoto(utilisateur.id(), photo);
    }
}
