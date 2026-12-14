package com.sallesport.security;

import com.sallesport.shared.enums.Permission;
import com.sallesport.shared.enums.Role;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests de la matrice d'autorisations.
 *
 * <p>Ces tests existent parce que la separation des roles est une regle de
 * gestion, pas une preference d'interface. Une matrice erronee ne provoque
 * aucune erreur visible : elle laisse simplement un role voir ou agir sur ce
 * qu'il ne devrait pas. Seule une assertion explicite le revele.</p>
 */
class AuthorizationServiceTest {

    @Test
    @DisplayName("L'administrateur consulte abonnements et paiements en lecture seule")
    void ladministrateurConsulteLesAbonnementsSansLesGerer() {
        assertTrue(AuthorizationService.estAutorise(
                Role.ADMINISTRATEUR, Permission.USER_READ));
        assertTrue(AuthorizationService.estAutorise(
                Role.ADMINISTRATEUR, Permission.AUDIT_READ));
        assertTrue(AuthorizationService.estAutorise(
                Role.ADMINISTRATEUR, Permission.ROLE_ASSIGN));
        assertTrue(AuthorizationService.estAutorise(
                Role.ADMINISTRATEUR, Permission.MEMBER_READ));
        assertTrue(AuthorizationService.estAutorise(
                Role.ADMINISTRATEUR, Permission.PLANNING_READ));
        assertTrue(AuthorizationService.estAutorise(
                Role.ADMINISTRATEUR, Permission.SUBSCRIPTION_READ));
        assertTrue(AuthorizationService.estAutorise(
                Role.ADMINISTRATEUR, Permission.PAYMENT_READ));
        assertTrue(AuthorizationService.estAutorise(
                Role.ADMINISTRATEUR, Permission.REPORT_READ));
        assertTrue(AuthorizationService.estAutorise(
                Role.ADMINISTRATEUR, Permission.REPORT_EXPORT));
        assertFalse(AuthorizationService.estAutorise(
                Role.ADMINISTRATEUR, Permission.PRESENCE_READ));
        assertFalse(AuthorizationService.estAutorise(
                Role.ADMINISTRATEUR, Permission.PRESENCE_CREATE));
        assertFalse(AuthorizationService.estAutorise(
                Role.ADMINISTRATEUR, Permission.PRESENCE_OVERRIDE));

        // La consultation est permise, mais pas les actions commerciales
        // commerciales.
        assertFalse(AuthorizationService.estAutorise(
                Role.ADMINISTRATEUR, Permission.PAYMENT_CREATE));
        assertFalse(AuthorizationService.estAutorise(
                Role.ADMINISTRATEUR, Permission.PAYMENT_REFUND));
        // Pas d'identité coach pour l'administrateur : il ne valide aucune mesure.
        assertFalse(AuthorizationService.estAutorise(
                Role.ADMINISTRATEUR, Permission.PERFORMANCE_VALIDATE));
    }

    @Test
    @DisplayName("Le réceptionniste encaisse sans jamais toucher au sportif")
    void leReceptionnisteEncaisseSansToucherAuSportif() {
        assertTrue(AuthorizationService.estAutorise(
                Role.RECEPTIONNISTE, Permission.MEMBER_CREATE));
        assertTrue(AuthorizationService.estAutorise(
                Role.RECEPTIONNISTE, Permission.PAYMENT_CREATE));
        assertTrue(AuthorizationService.estAutorise(
                Role.RECEPTIONNISTE, Permission.PRESENCE_READ));
        assertTrue(AuthorizationService.estAutorise(
                Role.RECEPTIONNISTE, Permission.PRESENCE_CREATE));
        assertTrue(AuthorizationService.estAutorise(
                Role.RECEPTIONNISTE, Permission.PRESENCE_OVERRIDE));

        // Ni le coaching, ni l'argent, ni les comptes.
        assertFalse(AuthorizationService.estAutorise(
                Role.RECEPTIONNISTE, Permission.PROGRAM_PUBLISH));
        assertFalse(AuthorizationService.estAutorise(
                Role.RECEPTIONNISTE, Permission.PAYMENT_REFUND));
        assertFalse(AuthorizationService.estAutorise(
                Role.RECEPTIONNISTE, Permission.USER_READ));
    }

    @Test
    @DisplayName("Le coach ne voit aucun montant et ne gère aucun compte")
    void leCoachNeVoitAucunMontantEtNeGererAucunCompte() {
        assertTrue(AuthorizationService.estAutorise(
                Role.COACH, Permission.PROGRAM_PUBLISH));
        assertTrue(AuthorizationService.estAutorise(
                Role.COACH, Permission.PROGRESS_CREATE));
        assertTrue(AuthorizationService.estAutorise(
                Role.COACH, Permission.PERFORMANCE_CREATE));
        assertTrue(AuthorizationService.estAutorise(
                Role.COACH, Permission.PERFORMANCE_VALIDATE));
        // Le coach atteste une mesure, il ne la déclare pas à la place du membre.
        assertFalse(AuthorizationService.estAutorise(
                Role.COACH, Permission.PERFORMANCE_SUBMIT));
        assertTrue(AuthorizationService.estAutorise(
                Role.COACH, Permission.ATTENDANCE_CREATE));
        assertTrue(AuthorizationService.estAutorise(
                Role.COACH, Permission.WORKOUT_START));

        assertFalse(AuthorizationService.estAutorise(
                Role.COACH, Permission.PAYMENT_READ));
        assertFalse(AuthorizationService.estAutorise(
                Role.COACH, Permission.SUBSCRIPTION_CREATE));
        assertFalse(AuthorizationService.estAutorise(
                Role.COACH, Permission.USER_CREATE));
    }

    @Test
    @DisplayName("Le membre ne dispose d'aucun droit de gestion")
    void leMembreNeDisposeDAucunDroitDeGestion() {
        assertTrue(AuthorizationService.estAutorise(
                Role.MEMBRE, Permission.PLANNING_READ));
        assertTrue(AuthorizationService.estAutorise(
                Role.MEMBRE, Permission.SESSION_BOOK));
        assertTrue(AuthorizationService.estAutorise(
                Role.MEMBRE, Permission.SUBSCRIPTION_READ));
        assertTrue(AuthorizationService.estAutorise(
                Role.MEMBRE, Permission.PAYMENT_READ));
        assertTrue(AuthorizationService.estAutorise(
                Role.MEMBRE, Permission.PROGRESS_READ));
        assertTrue(AuthorizationService.estAutorise(
                Role.MEMBRE, Permission.OBJECTIVE_PROPOSE));
        assertTrue(AuthorizationService.estAutorise(
                Role.MEMBRE, Permission.WORKOUT_START));
        assertTrue(AuthorizationService.estAutorise(
                Role.MEMBRE, Permission.WORKOUT_UPDATE));
        assertTrue(AuthorizationService.estAutorise(
                Role.MEMBRE, Permission.WORKOUT_COMPLETE));

        assertFalse(AuthorizationService.estAutorise(
                Role.MEMBRE, Permission.MEMBER_READ));
        assertFalse(AuthorizationService.estAutorise(
                Role.COACH, Permission.PRESENCE_CREATE));
        assertFalse(AuthorizationService.estAutorise(
                Role.RECEPTIONNISTE, Permission.SESSION_BOOK));
        assertFalse(AuthorizationService.estAutorise(
                Role.MEMBRE, Permission.PAYMENT_CREATE));
        assertFalse(AuthorizationService.estAutorise(
                Role.MEMBRE, Permission.ATTENDANCE_CREATE));
        assertTrue(AuthorizationService.estAutorise(
                Role.MEMBRE, Permission.PERFORMANCE_SUBMIT));
        assertFalse(AuthorizationService.estAutorise(
                Role.MEMBRE, Permission.PERFORMANCE_CREATE));
        // Une auto-saisie reste une proposition : seul le coach décide.
        assertFalse(AuthorizationService.estAutorise(
                Role.MEMBRE, Permission.PERFORMANCE_VALIDATE));
        assertFalse(AuthorizationService.estAutorise(
                Role.MEMBRE, Permission.USER_READ));
    }

    @Test
    @DisplayName("Les responsabilités de liaison coach sont séparées")
    void lesPermissionsDeLiaisonCoachSontSeparees() {
        assertTrue(AuthorizationService.estAutorise(
                Role.ADMINISTRATEUR, Permission.COACH_ACCOUNT_LINK));
        assertFalse(AuthorizationService.estAutorise(
                Role.COACH, Permission.COACH_ASSIGN));
    }

    @Test
    @DisplayName("Aucun rôle ne cumule administration et gestion commerciale")
    void aucunRoleNeCumuleAdministrationEtGestionCommerciale() {
        // Séparation des pouvoirs : le compte capable de créer un administrateur
        // ne doit pas être celui qui encaisse. Cette assertion échouera dès
        // qu'une permission sera ajoutée au mauvais endroit de la matrice.
        for (Role role : Role.values()) {
            boolean administre = AuthorizationService.estAutorise(
                    role, Permission.USER_CREATE);
            boolean encaisse = AuthorizationService.estAutorise(
                    role, Permission.PAYMENT_CREATE);

            assertFalse(administre && encaisse,
                    "Le rôle " + role + " ne doit pas administrer les comptes "
                            + "et encaisser en même temps.");
        }
    }

    @Test
    @DisplayName("Chaque rôle peut modifier son propre profil")
    void chaqueRolePeutModifierSonPropreProfil() {
        for (Role role : Role.values()) {
            assertTrue(AuthorizationService.estAutorise(role, Permission.PROFILE_UPDATE),
                    "Le rôle " + role + " doit pouvoir modifier son profil.");
        }
    }

    @Test
    @DisplayName("Le contrôle refuse l'action si aucune session n'est ouverte")
    void leControleRefuseLActionSiAucuneSessionNEstOuverte() {
        SessionManager.fermerSession();

        assertThrows(
                com.sallesport.exception.AuthorizationException.class,
                () -> AuthorizationService.exiger(Permission.USER_READ)
        );
        // La variante tolérante, elle, ne coupe pas le programme.
        assertFalse(AuthorizationService.estAutorise(Permission.USER_READ));
    }

    @Test
    @DisplayName("Un rôle inconnu n'est jamais autorisé")
    void unRoleInconnuNEstJamaisAutorise() {
        assertFalse(AuthorizationService.estAutorise(null, Permission.USER_READ));
        assertFalse(AuthorizationService.estAutorise(Role.ADMINISTRATEUR, null));
    }
}
