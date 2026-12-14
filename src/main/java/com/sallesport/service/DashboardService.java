package com.sallesport.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

import com.sallesport.dao.DashboardDAO;
import com.sallesport.dao.DepotDashboard;
import com.sallesport.model.DashboardData;
import com.sallesport.ui.format.Formats;

/**
 * Règles du tableau de bord administrateur.
 *
 * <p>Le service transforme des agrégats bruts en une photographie prête à
 * afficher : variations par rapport au mois précédent, revenus encaissés, courbe
 * d'adhérents et mini-courbes. Aucune règle de présentation ne fuit dans le
 * contrôleur, ce qui rend les calculs testables sans JavaFX ni base.</p>
 */
public final class DashboardService {

    public static final int MOIS_EVOLUTION = 6;
    public static final int JOURS_SEANCES = 7;

    private final DepotDashboard depot;

    public DashboardService() {
        this(new DashboardDAO());
    }

    public DashboardService(DepotDashboard depot) {
        if (depot == null) {
            throw new IllegalArgumentException("Le dépôt du tableau de bord est obligatoire.");
        }
        this.depot = depot;
    }

    /**
     * Charge et assemble toutes les données du tableau de bord.
     *
     * <p>Une erreur SQL remonte telle quelle : le contrôleur garde les valeurs
     * précédentes et affiche « Mise à jour impossible ».</p>
     */
    public DashboardData charger() {
        LocalDate aujourdHui = LocalDate.now();
        LocalDate debutMois = aujourdHui.withDayOfMonth(1);
        LocalDate debutMoisSuivant = debutMois.plusMonths(1);
        LocalDate debutMoisPrecedent = debutMois.minusMonths(1);

        int adherents = depot.compterAdherents();
        int inscriptionsMois = depot.compterInscriptions(debutMois, debutMoisSuivant);
        int inscriptionsPrecedent = depot.compterInscriptions(debutMoisPrecedent, debutMois);
        int seancesAujourdHui = depot.compterSeances(aujourdHui);
        List<DashboardData.SeanceJour> seances = depot.listerSeances(aujourdHui);
        DashboardData.ProchaineSeance prochaine =
                depot.prochaineSeance(LocalDateTime.now());
        int coachsTotal = depot.compterCoachs();
        int coachsDisponibles = depot.compterCoachsDisponibles();

        double revenusMois = depot.revenusPeriode(debutMois, debutMoisSuivant);
        double revenusPrecedent = depot.revenusPeriode(debutMoisPrecedent, debutMois);

        List<DashboardData.PointMois> evolution =
                evolutionAdherents(aujourdHui, adherents);
        List<Integer> serieAdherents = evolution.stream()
                .map(DashboardData.PointMois::adherents)
                .toList();
        List<Integer> serieSeances = seancesParJour(aujourdHui);
        List<Integer> serieCoachs = List.of(
                Math.max(0, coachsDisponibles), Math.max(0, coachsTotal));
        List<Double> serieRevenus = revenusParSemaine(
                aujourdHui, debutMois, debutMoisSuivant);

        List<DashboardData.RenouvellementAbonnement> expirants =
                depot.abonnementsARenouveler(LIGNES_RENOUVELLEMENT);
        List<DashboardData.PaiementRecent> paiements =
                depot.derniersPaiements(LIGNES_PAIEMENTS);
        List<DashboardData.AdherentRecent> adherentsRecents =
                depot.derniersAdherents(LIGNES_ADHERENTS);

        return new DashboardData(
                aujourdHui,
                adherents,
                inscriptionsMois,
                inscriptionsPrecedent,
                seancesAujourdHui,
                seances,
                prochaine,
                coachsTotal,
                coachsDisponibles,
                revenusMois,
                revenusPrecedent,
                evolution,
                serieAdherents,
                serieSeances,
                serieCoachs,
                serieRevenus,
                depot.repartitionAbonnements(),
                depot.statistiquesAbonnements(),
                expirants,
                notifications(expirants, paiements, adherentsRecents),
                depot.revenusParMode(),
                paiements,
                adherentsRecents);
    }

    /** Nombre de lignes affichées dans les cartes secondaires. */
    public static final int LIGNES_RENOUVELLEMENT = 5;
    public static final int LIGNES_PAIEMENTS = 5;
    public static final int LIGNES_ADHERENTS = 6;

    /**
     * Résumé d'une carte d'abonnements : « 2 à renouveler · 4 actifs · 1 expiré ».
     * Les abonnements suspendus ne comptent dans aucune des trois catégories.
     */
    public static String resumeAbonnements(DashboardData.StatistiquesAbonnements stats) {
        if (stats == null || stats.total() == 0) {
            return "Aucun abonnement";
        }
        StringBuilder resume = new StringBuilder();
        if (stats.aRenouveler() > 0) {
            resume.append(stats.aRenouveler()).append(" à renouveler · ");
        }
        resume.append(stats.actifs()).append(stats.actifs() > 1 ? " actifs" : " actif");
        if (stats.expires() > 0) {
            resume.append(" · ").append(stats.expires())
                    .append(stats.expires() > 1 ? " expirés" : " expiré");
        }
        return resume.toString();
    }

    /**
     * Trois notifications au plus : l'échéance la plus proche, le dernier
     * règlement et la dernière inscription. L'écran les reçoit déjà rédigées.
     */
    private static List<DashboardData.NotificationDashboard> notifications(
            List<DashboardData.RenouvellementAbonnement> expirants,
            List<DashboardData.PaiementRecent> paiements,
            List<DashboardData.AdherentRecent> adherents) {
        List<DashboardData.NotificationDashboard> liste = new ArrayList<>();

        if (!expirants.isEmpty()) {
            DashboardData.RenouvellementAbonnement urgent = expirants.get(0);
            String detail = urgent.joursRestants() < 0
                    ? "Abonnement expiré"
                    : urgent.joursRestants() == 0
                            ? "Expire aujourd'hui"
                            : urgent.joursRestants()
                                    + (urgent.joursRestants() > 1
                                            ? " jours restants" : " jour restant");
            liste.add(new DashboardData.NotificationDashboard(
                    "fa-clock-o", "alerte",
                    "Abonnement bientôt expiré : " + urgent.nomComplet(),
                    detail));
        }

        if (!paiements.isEmpty()) {
            DashboardData.PaiementRecent dernier = paiements.get(0);
            liste.add(new DashboardData.NotificationDashboard(
                    "fa-money", "succes",
                    "Paiement reçu : " + Formats.montant(dernier.montant()),
                    modeLisible(dernier.mode())));
        }

        if (!adherents.isEmpty()) {
            DashboardData.AdherentRecent nouveau = adherents.get(0);
            liste.add(new DashboardData.NotificationDashboard(
                    "fa-user", "primaire",
                    "Nouvelle inscription : " + nouveau.nomComplet(),
                    nouveau.dateInscription() == null
                            ? Formats.VIDE : Formats.date(nouveau.dateInscription())));
        }
        return liste;
    }

    private static String modeLisible(String code) {
        String libelle = Formats.modePaiement(code);
        return libelle.isBlank() ? Formats.VIDE : libelle;
    }

    /** Variation d'un effectif ou d'un montant, avec l'icône à afficher. */
    public record Variation(String texte, String icone) {
    }

    /**
     * Compare deux mois.
     *
     * <p>Quand le mois précédent est à zéro, aucun pourcentage n'a de sens :
     * l'écran dit « Nouveau » (ou « Aucune évolution » si les deux sont à
     * zéro). L'icône reste grise dans tous les cas, la couleur ne porte pas
     * seule l'information.</p>
     */
    public static Variation variation(long courant, long precedent) {
        if (precedent == 0) {
            if (courant == 0) {
                return new Variation("Aucune évolution", "fa-minus");
            }
            return new Variation("Nouveau", "fa-arrow-up");
        }
        if (courant == precedent) {
            return new Variation("Stable vs mois dernier", "fa-minus");
        }
        long ecart = courant - precedent;
        long pourcentage = Math.round(ecart * 100.0 / precedent);
        if (pourcentage == 0) {
            return new Variation("Stable vs mois dernier", "fa-minus");
        }
        String signe = pourcentage > 0 ? "+" : "";
        return new Variation(
                signe + pourcentage + " % vs mois dernier",
                pourcentage > 0 ? "fa-arrow-up" : "fa-arrow-down");
    }

    /** Même règle pour un montant, arrondi au franc. */
    public static Variation variationMonetaire(double courant, double precedent) {
        return variation(Math.round(courant), Math.round(precedent));
    }

    /** Revenu net : factures payées moins avoirs. */
    public static double revenuNet(double factures, double avoirs) {
        return factures - avoirs;
    }

    /** Montant complet, espace insécable comprise : « 15 000 FCFA ». */
    public static String formaterRevenus(double valeur) {
        return Formats.montant(valeur);
    }

    /**
     * Borne haute de l'axe des ordonnées : multiple de 5, au moins 5.
     * Un effectif de 18 donne 20, un effectif de 21 donne 25.
     */
    public static int borneMaxAxeY(int maximum) {
        if (maximum <= 0) {
            return 5;
        }
        return Math.max(5, ((maximum + 4) / 5) * 5);
    }

    private List<DashboardData.PointMois> evolutionAdherents(
            LocalDate aujourdHui, int totalActuel) {
        YearMonth courant = YearMonth.from(aujourdHui);
        int[] inscriptions = new int[MOIS_EVOLUTION];
        List<YearMonth> mois = new ArrayList<>(MOIS_EVOLUTION);

        for (int i = 0; i < MOIS_EVOLUTION; i++) {
            YearMonth moisCourant = courant.minusMonths(MOIS_EVOLUTION - 1 - i);
            mois.add(moisCourant);
            inscriptions[i] = depot.compterInscriptions(
                    moisCourant.atDay(1), moisCourant.plusMonths(1).atDay(1));
        }

        // Le dernier point vaut exactement le compteur affiché, y compris si
        // des dates d'inscription sont incomplètes. On remonte ensuite le
        // temps en retirant les inscriptions de chaque mois.
        int[] cumul = new int[MOIS_EVOLUTION];
        int valeur = totalActuel;
        for (int i = MOIS_EVOLUTION - 1; i >= 0; i--) {
            cumul[i] = Math.max(0, valeur);
            valeur -= inscriptions[i];
        }

        List<DashboardData.PointMois> points = new ArrayList<>(MOIS_EVOLUTION);
        for (int i = 0; i < MOIS_EVOLUTION; i++) {
            points.add(new DashboardData.PointMois(mois.get(i), cumul[i]));
        }
        return points;
    }

    private List<Integer> seancesParJour(LocalDate aujourdHui) {
        List<Integer> valeurs = new ArrayList<>(JOURS_SEANCES);
        for (int i = JOURS_SEANCES - 1; i >= 0; i--) {
            valeurs.add(depot.compterSeances(aujourdHui.minusDays(i)));
        }
        return valeurs;
    }

    private List<Double> revenusParSemaine(
            LocalDate aujourdHui, LocalDate debutMois, LocalDate debutMoisSuivant) {
        int semaines = (int) Math.ceil(aujourdHui.lengthOfMonth() / 7.0);
        List<Double> valeurs = new ArrayList<>(semaines);
        for (int i = 0; i < semaines; i++) {
            LocalDate debut = debutMois.plusDays(i * 7L);
            LocalDate fin = debut.plusDays(7);
            if (fin.isAfter(debutMoisSuivant)) {
                fin = debutMoisSuivant;
            }
            valeurs.add(debut.isBefore(fin)
                    ? depot.revenusPeriode(debut, fin)
                    : 0d);
        }
        return valeurs;
    }
}
