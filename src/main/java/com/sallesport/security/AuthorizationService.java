package com.sallesport.security;

import com.sallesport.exception.AuthorizationException;
import com.sallesport.shared.enums.Permission;
import com.sallesport.shared.enums.Role;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

public final class AuthorizationService {

    private static final Map<Role, Set<Permission>> MATRICE = construireMatrice();

    private AuthorizationService() {}

    public static boolean estAutorise(Role role, Permission permission) {
        if (role == null || permission == null) {
            return false;
        }
        return MATRICE.getOrDefault(role, Set.of()).contains(permission);
    }

    public static void exiger(Permission permission) {
        CurrentUser utilisateur = SessionManager.getUtilisateur();
        if (!estAutorise(utilisateur.role(), permission)) {
            throw new AuthorizationException(
                    "Vous n'avez pas les autorisations necessaires pour cette action."
            );
        }
    }

    public static boolean estAutorise(Permission permission) {
        return SessionManager.estConnecte()
                && estAutorise(SessionManager.getRole(), permission);
    }

    private static Map<Role, Set<Permission>> construireMatrice() {
        Map<Role, Set<Permission>> matrice = new EnumMap<>(Role.class);

        matrice.put(Role.ADMINISTRATEUR, EnumSet.of(
                Permission.USER_READ,
                Permission.USER_CREATE,
                Permission.USER_UPDATE,
                Permission.USER_DEACTIVATE,
                Permission.USER_ACTIVATE,
                Permission.USER_UNLOCK,
                Permission.USER_RESET_PASSWORD,
                Permission.ROLE_ASSIGN,
                Permission.COACH_ACCOUNT_LINK,
                Permission.MEMBER_READ,
                Permission.MEMBER_CREATE,
                Permission.MEMBER_UPDATE,
                Permission.MEMBER_ARCHIVE,
                Permission.ATTENDANCE_READ,
                Permission.PROSPECT_READ,
                Permission.PROSPECT_CREATE,
                Permission.PROSPECT_UPDATE,
                Permission.SUBSCRIPTION_READ,
                Permission.PAYMENT_READ,
                Permission.PLANNING_READ,
                Permission.PLANNING_CREATE,
                Permission.PLANNING_UPDATE,
                Permission.PLANNING_CANCEL,
                Permission.PROGRAM_READ,
                Permission.COACH_ASSIGN,
                Permission.PROGRESS_READ,
                Permission.MEASUREMENT_READ,
                Permission.MEASUREMENT_CREATE,
                Permission.REPORT_READ,
                Permission.REPORT_EXPORT,
                Permission.AUDIT_READ,
                Permission.SETTINGS_READ,
                Permission.SETTINGS_UPDATE,
                Permission.PROFILE_UPDATE
        ));

        // ---------------------------------------------------------
        // Receptionniste : operations d'accueil. Aucun acces au
        // fonctionnel sportif ni au reporting avance.
        // ---------------------------------------------------------
        matrice.put(Role.RECEPTIONNISTE, EnumSet.of(
                Permission.MEMBER_READ,
                Permission.MEMBER_CREATE,
                Permission.MEMBER_UPDATE,
                Permission.PRESENCE_READ,
                Permission.PRESENCE_CREATE,
                Permission.PRESENCE_OVERRIDE,
                Permission.ATTENDANCE_READ,
                Permission.ATTENDANCE_CREATE,
                Permission.PROSPECT_READ,
                Permission.PROSPECT_CREATE,
                Permission.PROSPECT_UPDATE,
                Permission.SUBSCRIPTION_READ,
                Permission.SUBSCRIPTION_CREATE,
                Permission.SUBSCRIPTION_UPDATE,
                Permission.PAYMENT_READ,
                Permission.PAYMENT_CREATE,
                Permission.PLANNING_READ,
                Permission.REPORT_READ,
                Permission.PROFILE_UPDATE
        ));

        // ---------------------------------------------------------
        // Coach : accompagnement. Aucun acces financier ni administratif.
        // Le perimetre des membres ne se limite pas a cette matrice : le
        // controle d'affectation s'applique en plus.
        // ---------------------------------------------------------
        matrice.put(Role.COACH, EnumSet.of(
                Permission.MEMBER_READ,
                Permission.ATTENDANCE_READ,
                Permission.ATTENDANCE_CREATE,
                Permission.PLANNING_READ,
                Permission.PLANNING_UPDATE,
                Permission.PROGRAM_READ,
                Permission.PROGRAM_CREATE,
                Permission.PROGRAM_UPDATE,
                Permission.PROGRAM_PUBLISH,
                Permission.WORKOUT_READ,
                Permission.WORKOUT_START,
                Permission.WORKOUT_CREATE,
                Permission.WORKOUT_UPDATE,
                Permission.WORKOUT_COMPLETE,
                Permission.PERFORMANCE_CREATE,
                Permission.PERFORMANCE_VALIDATE,
                Permission.PROGRESS_READ,
                Permission.PROGRESS_CREATE,
                Permission.MEASUREMENT_READ,
                Permission.MEASUREMENT_CREATE,
                Permission.PROFILE_UPDATE
        ));

        matrice.put(Role.MEMBRE, EnumSet.of(
                Permission.ATTENDANCE_READ,
                Permission.PLANNING_READ,
                Permission.SESSION_BOOK,
                Permission.SUBSCRIPTION_READ,
                Permission.PAYMENT_READ,
                Permission.PROGRAM_READ,
                Permission.WORKOUT_READ,
                Permission.PROGRESS_READ,
                Permission.PERFORMANCE_SUBMIT,
                Permission.OBJECTIVE_PROPOSE,
                Permission.WORKOUT_START,
                Permission.WORKOUT_UPDATE,
                Permission.WORKOUT_COMPLETE,
                Permission.MEASUREMENT_READ,
                Permission.REPORT_READ,
                Permission.PROFILE_UPDATE
        ));

        return matrice;
    }
}
