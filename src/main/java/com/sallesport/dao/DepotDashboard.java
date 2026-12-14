package com.sallesport.dao;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import com.sallesport.model.DashboardData;

/**
 * Contrat de lecture du tableau de bord.
 *
 * <p>L'interface permet de tester l'assemblage et les règles d'affichage sans
 * base : chaque méthode est un agrégat, jamais une liste complète chargée en
 * mémoire par l'écran.</p>
 */
public interface DepotDashboard {

    /** Nombre d'adhérents, aligné sur la vue {@code v_adherents}. */
    int compterAdherents();

    /** Inscriptions entre deux dates (fin exclue). */
    int compterInscriptions(LocalDate debut, LocalDate finExclue);

    /** Séances non annulées d'une journée. */
    int compterSeances(LocalDate jour);

    /** Séances non annulées d'une journée, avec coach et remplissage. */
    List<DashboardData.SeanceJour> listerSeances(LocalDate jour);

    /** Prochaine séance non annulée à partir de l'instant fourni. */
    DashboardData.ProchaineSeance prochaineSeance(LocalDateTime maintenant);

    int compterCoachs();

    int compterCoachsDisponibles();

    /**
     * Revenu encaissé d'une période, calculé depuis les paiements validés.
     */
    double revenusPeriode(LocalDate debut, LocalDate finExclue);

    /** Répartition des abonnements par formule. */
    default List<DashboardData.RepartitionAbonnement> repartitionAbonnements() {
        return List.of();
    }

    /** Compteurs global, actifs, à renouveler et expirés des abonnements. */
    default DashboardData.StatistiquesAbonnements statistiquesAbonnements() {
        return new DashboardData.StatistiquesAbonnements(0, 0, 0, 0);
    }

    /** Abonnements qui expirent dans les sept prochains jours. */
    default List<DashboardData.RenouvellementAbonnement> abonnementsARenouveler(int limite) {
        return List.of();
    }

    /** Total encaissé par mode de paiement. */
    default List<DashboardData.RevenuParMode> revenusParMode() {
        return List.of();
    }

    /** Derniers règlements enregistrés. */
    default List<DashboardData.PaiementRecent> derniersPaiements(int limite) {
        return List.of();
    }

    /** Derniers adhérents inscrits, avec leur abonnement actif. */
    default List<DashboardData.AdherentRecent> derniersAdherents(int limite) {
        return List.of();
    }
}
