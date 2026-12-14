package com.sallesport.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.List;

/**
 * Photographie complète du tableau de bord administrateur.
 *
 * <p>Toutes les valeurs sont chargées en une seule tâche async. L'écran ne
 * calcule rien à partir de listes métier : il affiche ce que le service a
 * assemblé à partir des agrégats SQL.</p>
 */
public record DashboardData(
        LocalDate jour,
        int adherents,
        int inscriptionsMois,
        int inscriptionsMoisPrecedent,
        int seancesAujourdHui,
        List<SeanceJour> seancesJour,
        ProchaineSeance prochaineSeance,
        int coachsTotal,
        int coachsDisponibles,
        double revenusMois,
        double revenusMoisPrecedent,
        List<PointMois> evolutionAdherents,
        List<Integer> serieAdherents,
        List<Integer> serieSeances,
        List<Integer> serieCoachs,
        List<Double> serieRevenus,
        List<RepartitionAbonnement> repartitionAbonnements,
        StatistiquesAbonnements abonnements,
        List<RenouvellementAbonnement> abonnementsExpirants,
        List<NotificationDashboard> notifications,
        List<RevenuParMode> revenusParMode,
        List<PaiementRecent> derniersPaiements,
        List<AdherentRecent> derniersAdherents) {

    public DashboardData {
        seancesJour = List.copyOf(seancesJour == null ? List.of() : seancesJour);
        evolutionAdherents = List.copyOf(
                evolutionAdherents == null ? List.of() : evolutionAdherents);
        serieAdherents = List.copyOf(
                serieAdherents == null ? List.of() : serieAdherents);
        serieSeances = List.copyOf(
                serieSeances == null ? List.of() : serieSeances);
        serieCoachs = List.copyOf(
                serieCoachs == null ? List.of() : serieCoachs);
        serieRevenus = List.copyOf(
                serieRevenus == null ? List.of() : serieRevenus);
        repartitionAbonnements = List.copyOf(
                repartitionAbonnements == null ? List.of() : repartitionAbonnements);
        abonnements = abonnements == null
                ? new StatistiquesAbonnements(0, 0, 0, 0) : abonnements;
        abonnementsExpirants = List.copyOf(
                abonnementsExpirants == null ? List.of() : abonnementsExpirants);
        notifications = List.copyOf(
                notifications == null ? List.of() : notifications);
        revenusParMode = List.copyOf(
                revenusParMode == null ? List.of() : revenusParMode);
        derniersPaiements = List.copyOf(
                derniersPaiements == null ? List.of() : derniersPaiements);
        derniersAdherents = List.copyOf(
                derniersAdherents == null ? List.of() : derniersAdherents);
    }

    /** Une séance visible dans la colonne « Séances du jour ». */
    public record SeanceJour(
            int id,
            LocalTime heureDebut,
            String nom,
            String coach,
            String salle,
            int inscrits,
            int capacite) {
    }

    /** La prochaine séance non annulée, à partir de maintenant. */
    public record ProchaineSeance(
            LocalDate date,
            LocalTime heure,
            String nom) {
    }

    /** Un point de la courbe d'évolution : fin de mois et effectif cumulé. */
    public record PointMois(
            YearMonth mois,
            int adherents) {
    }

    /** Nombre d'abonnements pour une formule donnée. */
    public record RepartitionAbonnement(
            String type,
            int nombre) {
    }

    /** Compteurs de la carte « Répartition des abonnements ». */
    public record StatistiquesAbonnements(
            int total,
            int actifs,
            int aRenouveler,
            int expires) {
    }

    /** Un abonnement qui arrive à échéance dans les sept prochains jours. */
    public record RenouvellementAbonnement(
            String numeroMembre,
            String prenom,
            String nom,
            String type,
            LocalDate dateFin,
            int joursRestants) {

        public String nomComplet() {
            return (prenom + " " + nom).trim();
        }
    }

    /** Une ligne de la carte « Notifications ». */
    public record NotificationDashboard(
            String icone,
            String ton,
            String titre,
            String detail) {
    }

    /** Total encaissé par mode de paiement. */
    public record RevenuParMode(
            String mode,
            int nombre,
            double montant) {
    }

    /** Un règlement récent, prêt à afficher. */
    public record PaiementRecent(
            String prenom,
            String nom,
            String mode,
            LocalDateTime date,
            double montant,
            String statut) {

        public String nomComplet() {
            return (prenom + " " + nom).trim();
        }
    }

    /** Un adhérent récent, avec son abonnement actif s'il existe. */
    public record AdherentRecent(
            int id,
            String numeroMembre,
            String prenom,
            String nom,
            String telephone,
            String email,
            String photo,
            String typeAbonnement,
            LocalDate dateFinAbonnement,
            String statutAbonnement,
            String statutCompte,
            LocalDate dateInscription) {

        public String nomComplet() {
            return (prenom + " " + nom).trim();
        }
    }
}
