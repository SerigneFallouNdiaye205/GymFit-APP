package com.sallesport.shared.enums;

public enum Permission {

    MEMBER_READ("Consulter les membres", Module.MEMBRES),
    MEMBER_CREATE("Creer un membre", Module.MEMBRES),
    MEMBER_UPDATE("Modifier un membre", Module.MEMBRES),
    MEMBER_ARCHIVE("Archiver un membre", Module.MEMBRES),

    PRESENCE_READ("Consulter les presences physiques", Module.PRESENCES),
    PRESENCE_CREATE("Pointer une presence physique", Module.PRESENCES),
    PRESENCE_OVERRIDE("Deroger a une adhesion invalide", Module.PRESENCES),

    ATTENDANCE_READ("Consulter les presences", Module.PRESENCES),
    ATTENDANCE_CREATE("Enregistrer une presence", Module.PRESENCES),

    PROSPECT_READ("Consulter les prospects", Module.PROSPECTS),
    PROSPECT_CREATE("Creer un prospect", Module.PROSPECTS),
    PROSPECT_UPDATE("Modifier un prospect", Module.PROSPECTS),

    SUBSCRIPTION_READ("Consulter les abonnements", Module.ABONNEMENTS),
    SUBSCRIPTION_CREATE("Creer un abonnement", Module.ABONNEMENTS),
    SUBSCRIPTION_UPDATE("Modifier un abonnement", Module.ABONNEMENTS),
    SUBSCRIPTION_CANCEL("Annuler un abonnement", Module.ABONNEMENTS),

    PAYMENT_READ("Consulter les paiements", Module.PAIEMENTS),
    PAYMENT_CREATE("Enregistrer un paiement", Module.PAIEMENTS),
    PAYMENT_REFUND("Rembourser un paiement", Module.PAIEMENTS),

    PLANNING_READ("Consulter le planning", Module.PLANNING),
    SESSION_BOOK("Reserver sa place a une seance", Module.PLANNING),
    PLANNING_CREATE("Creer une seance", Module.PLANNING),
    PLANNING_UPDATE("Modifier une seance", Module.PLANNING),
    PLANNING_CANCEL("Annuler une seance", Module.PLANNING),

    PROGRAM_READ("Consulter les programmes", Module.COACHING),
    PROGRAM_CREATE("Creer un programme", Module.COACHING),
    PROGRAM_UPDATE("Modifier un programme", Module.COACHING),
    PROGRAM_PUBLISH("Publier un programme", Module.COACHING),
    OBJECTIVE_PROPOSE("Proposer un objectif sportif", Module.PROGRESSION),
    COACH_ASSIGN("Affecter un coach a un membre", Module.COACHING),
    COACH_ACCOUNT_LINK("Associer un compte a un coach", Module.ADMINISTRATION),

    WORKOUT_READ("Consulter les seances", Module.COACHING),
    WORKOUT_CREATE("Creer une seance sportive", Module.COACHING),
    WORKOUT_UPDATE("Modifier une seance sportive", Module.COACHING),
    WORKOUT_COMPLETE("Terminer une seance sportive", Module.COACHING),
    WORKOUT_START("Demarrer son entrainement", Module.COACHING),
    PERFORMANCE_CREATE("Enregistrer une performance officielle", Module.PROGRESSION),
    PERFORMANCE_SUBMIT("Soumettre une auto-saisie de performance", Module.PROGRESSION),
    PERFORMANCE_VALIDATE("Valider une auto-saisie de performance", Module.PROGRESSION),

    PROGRESS_READ("Consulter la progression", Module.PROGRESSION),
    PROGRESS_CREATE("Enregistrer une progression", Module.PROGRESSION),

    MEASUREMENT_READ("Consulter les mesures", Module.PROGRESSION),
    MEASUREMENT_CREATE("Enregistrer une mesure", Module.PROGRESSION),

    REPORT_READ("Consulter les rapports", Module.PILOTAGE),
    REPORT_EXPORT("Exporter les rapports", Module.PILOTAGE),

    USER_READ("Consulter les utilisateurs", Module.ADMINISTRATION),
    USER_CREATE("Creer un utilisateur", Module.ADMINISTRATION),
    USER_UPDATE("Modifier un utilisateur", Module.ADMINISTRATION),
    USER_DEACTIVATE("Desactiver un utilisateur", Module.ADMINISTRATION),
    USER_ACTIVATE("Activer un utilisateur", Module.ADMINISTRATION),
    USER_UNLOCK(" Deverrouiller un utilisateur", Module.ADMINISTRATION),
    USER_RESET_PASSWORD("Reinitialiser un mot de passe", Module.ADMINISTRATION),

    ROLE_ASSIGN("Attribuer un role", Module.ADMINISTRATION),
    AUDIT_READ("Consulter le journal d'audit", Module.ADMINISTRATION),
    SETTINGS_READ("Consulter la configuration", Module.ADMINISTRATION),
    SETTINGS_UPDATE("Modifier la configuration", Module.ADMINISTRATION),

    PROFILE_UPDATE("Modifier son propre profil", Module.PROFIL);

    public enum Module {
        MEMBRES("Membres"),
        PRESENCES("Présences"),
        PROSPECTS("Prospects"),
        ABONNEMENTS("Abonnements"),
        PAIEMENTS("Paiements"),
        PLANNING("Planning"),
        COACHING("Coaching"),
        PROGRESSION("Progression"),
        PILOTAGE("Pilotage"),
        ADMINISTRATION("Administration"),
        PROFIL("Profil");

        private final String libelle;

        Module(String libelle) {
            this.libelle = libelle;
        }

        public String getLibelle() {
            return libelle;
        }
    }

    private final String libelle;
    private final Module module;

    Permission(String libelle, Module module) {
        this.libelle = libelle;
        this.module = module;
    }

    public String getLibelle() {
        return libelle;
    }

    public Module getModule() {
        return module;
    }
}
