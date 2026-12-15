package com.sallesport.controller;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.util.Comparator;
import java.util.ArrayList;
import java.util.Map;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

import com.sallesport.dao.MemberAccountService;
import com.sallesport.dao.MemberNotificationsService;
import com.sallesport.dao.MemberParcoursService;
import com.sallesport.dao.MemberProfileService;
import com.sallesport.dao.ParcoursMembreService;
import com.sallesport.dao.SeanceDAO;
import com.sallesport.model.LigneSeance;
import com.sallesport.model.Abonnement;
import com.sallesport.model.Metrique;
import com.sallesport.model.ObjectifAdherent;
import com.sallesport.model.ParcoursMembre;
import com.sallesport.model.Paiement;
import com.sallesport.model.ProfilMembre;
import com.sallesport.model.ProgressionCalculateur;
import com.sallesport.model.ProgressionService;
import com.sallesport.model.Seance;
import com.sallesport.exception.AppException;
import com.sallesport.shell.ShellController;
import com.sallesport.shell.VueGymFit;
import com.sallesport.ui.data.Avatar;
import com.sallesport.ui.data.BadgeStatut;
import com.sallesport.ui.data.CarteStat;
import com.sallesport.ui.data.EtatVide;
import com.sallesport.ui.data.Statuts;
import com.sallesport.ui.format.Formats;
import com.sallesport.ui.overlay.BoutonsDialogue;

import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.TextField;
import javafx.scene.control.TextArea;
import javafx.scene.control.DatePicker;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;
import org.kordamp.ikonli.javafx.FontIcon;

public class DashboardMembreController implements VueGymFit {

    private static final java.util.logging.Logger JOURNAL =
            java.util.logging.Logger.getLogger(DashboardMembreController.class.getName());

    @FXML
    private Label nomMembre;
    @FXML
    private Label typeAbonnement;
    @FXML
    private Label finAbonnement;
    @FXML
    private Label badgeJoursRestants;
    @FXML
    private Label statutAbonnement;
    @FXML
    private VBox blocSeances;
    @FXML
    private VBox blocPaiements;
    @FXML
    private VBox blocHistoriqueAbonnements;
    @FXML
    private VBox sectionHistoriqueAbonnements;
    @FXML
    private Label notePresences;
    @FXML
    private VBox blocPlanningSeances;
    @FXML
    private VBox listePlanningSeances;
    @FXML
    private VBox vueDecouvrirSeances;
    @FXML
    private VBox vueReservationsSeances;
    @FXML
    private VBox listeReservationsSeances;
    @FXML
    private ToggleGroup groupeOngletsSeance;
    @FXML
    private ToggleGroup groupeJoursSeance;
    @FXML
    private ToggleButton ongletDecouvrir;
    @FXML
    private ToggleButton ongletReservations;
    @FXML
    private TextField rechercheSeances;
    @FXML
    private ComboBox<String> filtreTypeSeance;
    @FXML
    private ComboBox<String> filtrePlacesSeance;
    @FXML
    private ComboBox<String> filtreReservationsSeances;
    @FXML
    private FlowPane joursSemaineSeances;
    @FXML
    private Label semaineSeances;
    @FXML
    private Label resumeCatalogueSeances;
    @FXML
    private Label resumeReservationsSeances;
    @FXML
    private VBox carteAbonnement;
    @FXML
    private HBox carteAccueil;
    @FXML
    private GridPane ligneIndicateurs;
    @FXML
    private VBox carteSeances;
    @FXML
    private VBox cartePaiements;
    @FXML
    private VBox carteProgramme;
    @FXML
    private VBox carteProgression;
    @FXML
    private VBox carteObjectifs;
    @FXML
    private VBox carteNotifications;
    @FXML
    private Label titrePage;
    @FXML
    private Label descriptionPage;
    @FXML
    private Label titreSeances;
    @FXML
    private Label titrePaiements;
    @FXML
    private StackPane emplacementAvatarAccueil;
    @FXML
    private Label statJoursRestants;
    @FXML
    private Label statJoursRestantsMeta;
    @FXML
    private Label statProchaineSeance;
    @FXML
    private Label statProchaineSeanceMeta;
    @FXML
    private Label statNotificationsNonLues;
    @FXML
    private Label statNotificationsMeta;
    @FXML
    private VBox carteProchaineSeance;
    @FXML
    private VBox blocProchaineSeance;
    @FXML
    private VBox blocJaugeAbonnement;
    @FXML
    private StackPane pisteJaugeAbonnement;
    @FXML
    private Region jaugeAbonnement;
    @FXML
    private Label texteJaugeAbonnement;
    @FXML
    private Label legendeJaugeAbonnement;
    @FXML
    private VBox contenuProgramme;
    @FXML
    private VBox contenuProgression;
    @FXML
    private VBox syntheseProgression;
    @FXML
    private ComboBox<OptionAutoSaisie> exerciceAutoSaisie;
    @FXML
    private TextField metriqueAutoSaisie;
    @FXML
    private TextField uniteAutoSaisie;
    @FXML
    private DatePicker dateAutoSaisie;
    @FXML
    private ComboBox<String> typeValeurAutoSaisie;
    @FXML
    private TextField valeurAutoSaisie;
    @FXML
    private ComboBox<String> valeurBinaireAutoSaisie;
    @FXML
    private Label messageAutoSaisie;
    @FXML
    private VBox contenuObjectifs;
    @FXML
    private Label objectifProfilMembre;
    @FXML
    private TextField titrePropositionObjectif;
    @FXML
    private TextArea descriptionPropositionObjectif;
    @FXML
    private DatePicker echeancePropositionObjectif;
    @FXML
    private VBox listePropositionsObjectifs;
    @FXML
    private VBox contenuNotifications;
    @FXML
    private Button boutonToutLire;
    @FXML
    private VBox cartePresences;
    @FXML
    private VBox contenuPresences;
    @FXML
    private Label resumePresences;
    @FXML
    private VBox carteQrPresence;
    @FXML
    private Button boutonVoirCarte;

    private ShellController shell;

    private final MemberAccountService compteMembreService = new MemberAccountService();
    private final MemberNotificationsService notificationsService = new MemberNotificationsService();
    private final MemberParcoursService parcoursService = new MemberParcoursService();
    private final MemberProfileService profilService = new MemberProfileService();
    private final ParcoursMembreService progressionService = new ParcoursMembreService();
    private final SeanceDAO seanceDAO = new SeanceDAO();

    private record OptionAutoSaisie(
            int entrainementExerciceId,
            String libelle,
            String codeMetrique,
            String uniteMetrique
    ) {
        @Override
        public String toString() {
            return libelle;
        }
    }

    private static final DateTimeFormatter FORMAT_LONG = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter FORMAT_HEURE = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter JOUR_SEMAINE = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.FRENCH);
    private static final DateTimeFormatter DATE_SEMAINE = DateTimeFormatter.ofPattern("d MMM", Locale.FRENCH);
    private static final DateTimeFormatter JOUR_COURT = DateTimeFormatter.ofPattern("EEE", Locale.FRENCH);

    private static final javafx.css.PseudoClass SEMAINE_EN_COURS =
            javafx.css.PseudoClass.getPseudoClass("courante");

    private String cleNavigation = "accueil";
    private String ongletSeances = "decouvrir";
    private LocalDate debutSemaineSeances = LocalDate.now().with(DayOfWeek.MONDAY);
    private Integer jourChoisiSeances;
    private boolean filtresSeancesInitialises;
    private List<LigneSeance> catalogueSeances = List.of();
    private List<MemberAccountService.Reservation> reservationsCourantes = List.of();

    @Override
    public void setNavigationKey(String cle) {
        cleNavigation = cle == null ? "accueil" : cle;
    }

    @Override
    public void setShell(ShellController shell) {
        this.shell = shell;
        configurerFiltresSeances();
        configurerAutoSaisie();
        charger();
    }

    private void charger() {
        try {
            ProfilMembre membre = profilService.lireMonProfil();
            String nomComplet = membre.prenom() + " " + membre.nom();
            nomMembre.setText(nomComplet);
            emplacementAvatarAccueil.getChildren().setAll(
                    new Avatar(nomComplet, Avatar.Taille.GRAND, membre.photo()));
            List<Abonnement> abonnements = compteMembreService.lireMesAbonnements();
            List<MemberAccountService.Reservation> seances =
                    compteMembreService.lireMesSeances();
            chargerAbonnement(abonnements);
            chargerSeances(seances);
            chargerPaiements(compteMembreService.lireMesPaiements());
            ParcoursMembre.Dossier dossier = parcoursService.lireMonParcours();
            chargerParcours(dossier);
            chargerPresences(dossier.presences());
            List<ParcoursMembre.Notification> notifications =
                    notificationsService.listerMesNotifications();
            if ("notifications".equals(cleNavigation)
                    && notifications.stream().anyMatch(n -> !n.lue())) {
                try {
                    notificationsService.marquerToutesCommeLues();
                    notifications = notificationsService.listerMesNotifications();
                } catch (AppException e) {
                    // L'affichage reste possible même si l'acquittement échoue.
                }
            }
            chargerNotifications(notifications);
            chargerIndicateurs(abonnements, seances, notifications);
            afficherPageCourante();
        } catch (AppException erreur) {
            if (erreur instanceof com.sallesport.exception.DatabaseException) {
                JOURNAL.log(java.util.logging.Level.SEVERE,
                        "Échec de lecture des données du compte membre", erreur);
            }
            Alert alerte = new Alert(Alert.AlertType.ERROR);
            alerte.setTitle("Espace membre indisponible");
            alerte.setHeaderText("Impossible de charger votre espace membre");
            alerte.setContentText(erreur.getMessage());
            BoutonsDialogue.thematiser(alerte, blocSeances).show();
        } catch (RuntimeException erreur) {
            // Une erreur inattendue ne doit jamais laisser un écran vide sans
            // explication : on journalise la cause et on affiche un message
            // compréhensible, sans exposer de détail technique au membre.
            JOURNAL.log(java.util.logging.Level.SEVERE,
                    "Échec inattendu du chargement de l'espace membre", erreur);
            Alert alerte = new Alert(Alert.AlertType.ERROR);
            alerte.setTitle("Espace membre indisponible");
            alerte.setHeaderText("Une erreur inattendue est survenue");
            alerte.setContentText("Réessayez dans un instant. Si le problème persiste, "
                    + "contactez l'accueil de la salle.");
            BoutonsDialogue.thematiser(alerte, blocSeances).show();
        }
    }

    private void afficherPageCourante() {
        boolean accueil = "accueil".equals(cleNavigation);
        String titre;
        String description;
        switch (cleNavigation) {
            case "programme" -> {
                titre = "Mon programme";
                description = "Consultez le programme préparé pour vous par votre coach.";
            }
            case "seances" -> {
                titre = "Mes séances";
                description = "Retrouvez vos prochaines séances et votre historique.";
            }
            case "progression" -> {
                titre = "Ma progression";
                description = "Suivez l’évolution de vos performances et de vos objectifs.";
            }
            case "objectifs" -> {
                titre = "Mes objectifs";
                description = "Retrouvez les objectifs définis avec votre coach.";
            }
            case "abonnement" -> {
                titre = "Mon abonnement";
                description = "Consultez votre formule, sa période de validité et son historique.";
            }
            case "paiements" -> {
                titre = "Mes paiements";
                description = "Consultez l’historique et le statut de vos paiements.";
            }
            case "notifications" -> {
                titre = "Mes notifications";
                description = "Retrouvez les informations concernant votre parcours à la salle.";
            }
            case "presences" -> {
                titre = "Mes présences";
                description = "Retrouvez les passages enregistrés à l'accueil de la salle.";
            }
            default -> {
                titre = "Mon espace";
                description = "Votre parcours à la salle de sport.";
            }
        }

        titrePage.setText(titre);
        descriptionPage.setText(description);
        titreSeances.setText("seances".equals(cleNavigation)
                ? "Mes inscriptions aux séances"
                : "Mes prochaines séances");
        titrePaiements.setText("paiements".equals(cleNavigation)
                ? "Historique des paiements"
                : "Mes derniers paiements");
        afficher(carteAccueil, accueil);
        afficher(ligneIndicateurs, accueil);
        afficher(carteQrPresence, accueil);
        afficher(carteAbonnement, accueil || "abonnement".equals(cleNavigation));
        afficher(carteSeances, accueil || "seances".equals(cleNavigation));
        afficher(cartePaiements, accueil || "paiements".equals(cleNavigation));
        afficher(sectionHistoriqueAbonnements, "abonnement".equals(cleNavigation));
        afficher(carteProgramme, "programme".equals(cleNavigation));
        afficher(carteProgression, "progression".equals(cleNavigation));
        afficher(carteObjectifs, "objectifs".equals(cleNavigation));
        afficher(cartePresences, "presences".equals(cleNavigation));
        afficher(carteNotifications, "notifications".equals(cleNavigation));
    }

    private static void afficher(Node zone, boolean visible) {
        zone.setVisible(visible);
        zone.setManaged(visible);
    }


    @FXML
    private void onVoirCarte() {
        if (shell == null) {
            return;
        }
        shell.ouvrirEcran("carte-adherent", "Ma carte");
    }

    private void chargerPresences(List<ParcoursMembre.Presence> presences) {
        contenuPresences.getChildren().clear();
        resumePresences.setText(presences.isEmpty()
                ? ""
                : presences.size() + (presences.size() > 1 ? " passages" : " passage"));
        if (presences.isEmpty()) {
            contenuPresences.getChildren().add(etatVide(
                    "Aucun passage enregistré pour le moment.", "fa-calendar-check-o"));
            return;
        }
        LocalDate aujourdHui = LocalDate.now();
        long ceMois = presences.stream()
                .filter(p -> p.presentLe() != null
                        && p.presentLe().getYear() == aujourdHui.getYear()
                        && p.presentLe().getMonth() == aujourdHui.getMonth())
                .count();
        if (ceMois > 0) {
            Label resumeMois = new Label(ceMois + (ceMois > 1
                    ? " passages ce mois-ci" : " passage ce mois-ci"));
            resumeMois.getStyleClass().add("ligne-liste__meta");
            contenuPresences.getChildren().add(resumeMois);
        }
        for (ParcoursMembre.Presence presence : presences) {
            HBox ligne = new HBox(10);
            ligne.setAlignment(Pos.CENTER_LEFT);
            ligne.getStyleClass().add("ligne-liste");

            VBox informations = new VBox(3);
            informations.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(informations, Priority.ALWAYS);
            Label date = new Label(dateHeure(presence.presentLe()));
            date.getStyleClass().add("ligne-liste__titre");
            informations.getChildren().add(date);
            String detail = "Source : " + valeurOuTiret(joliType(presence.source()));
            if (presence.note() != null && !presence.note().isBlank()) {
                detail = detail + " · " + presence.note();
            }
            Label meta = new Label(detail);
            meta.setWrapText(true);
            meta.getStyleClass().add("ligne-liste__meta");
            informations.getChildren().add(meta);

            ligne.getChildren().add(informations);
            contenuPresences.getChildren().add(ligne);
        }
    }

    private void chargerIndicateurs(List<Abonnement> abonnements,
                                    List<MemberAccountService.Reservation> seances,
                                    List<ParcoursMembre.Notification> notifications) {
        chargerIndicateurAbonnement(abonnements);
        chargerProchaineSeance(seances);
        long nonLues = notifications.stream().filter(n -> !n.lue()).count();
        statNotificationsNonLues.setText(String.valueOf(nonLues));
        statNotificationsMeta.setText(nonLues > 0 ? "À consulter" : "Tout est lu");
    }

    private void chargerIndicateurAbonnement(List<Abonnement> abonnements) {
        LocalDate aujourdHui = LocalDate.now();
        Abonnement courant = abonnementCourant(abonnements, aujourdHui);
        if (courant == null || courant.getDateFin() == null) {
            statJoursRestants.setText("—");
            statJoursRestantsMeta.setText("Aucun abonnement");
            return;
        }
        long jours = ChronoUnit.DAYS.between(aujourdHui, courant.getDateFin());
        statJoursRestants.setText(jours >= 0 ? "J-" + jours : "Expiré");
        statJoursRestantsMeta.setText(jours < 0 ? "Abonnement échu"
                : jours <= 7 ? "Échéance proche" : "Jours restants");
    }

    private void chargerProchaineSeance(List<MemberAccountService.Reservation> seances) {
        LocalDate aujourdHui = LocalDate.now();
        MemberAccountService.Reservation suivante = seances.stream()
                .filter(r -> "CONFIRMEE".equalsIgnoreCase(r.statut())
                        && r.seance().getDateSeance() != null
                        && !r.seance().getDateSeance().isBefore(aujourdHui))
                .min(Comparator.comparing(r -> r.seance().getDateSeance()))
                .orElse(null);
        if (suivante == null) {
            statProchaineSeance.setText("—");
            statProchaineSeanceMeta.setText("Aucune séance inscrite");
            afficher(carteProchaineSeance, false);
            return;
        }
        Seance s = suivante.seance();
        long jours = ChronoUnit.DAYS.between(aujourdHui, s.getDateSeance());
        statProchaineSeance.setText(jours == 0 ? "Aujourd'hui" : "J-" + jours);
        statProchaineSeanceMeta.setText(s.getNom());

        blocProchaineSeance.getChildren().clear();
        blocProchaineSeance.getChildren().add(ligneSeance(s, suivante.statut()));
        afficher(carteProchaineSeance, true);
    }

    private HBox ligneSeance(Seance s, String statut) {
        HBox ligne = new HBox(10);
        ligne.setAlignment(Pos.CENTER_LEFT);
        ligne.getStyleClass().add("ligne-liste");

        Region barre = new Region();
        barre.getStyleClass().add("barre-accent");

        VBox infos = new VBox(2);
        infos.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(infos, Priority.ALWAYS);
        Label nom = new Label(s.getNom());
        nom.getStyleClass().add("ligne-liste__titre");
        String plage = s.getDateSeance() == null ? "Date non précisée"
                : s.getDateSeance().format(FORMAT_LONG)
                + (s.getHeureDebut() == null ? "" : " · " + s.getHeureDebut().format(FORMAT_HEURE))
                + (s.getHeureFin() == null ? "" : "–" + s.getHeureFin().format(FORMAT_HEURE));
        String detail = plage
                + (s.getSalle() == null || s.getSalle().isBlank() ? "" : " · " + s.getSalle())
                + (s.getNomCoach() == null || s.getNomCoach().isBlank()
                ? "" : "  ·  Coach " + s.getNomCoach());
        Label meta = new Label(detail);
        meta.getStyleClass().add("ligne-liste__meta");
        infos.getChildren().addAll(nom, meta);
        ligne.getChildren().addAll(barre, infos);
        if (statut != null && !statut.isBlank()) {
            ligne.getChildren().add(new BadgeStatut(statut));
        }
        return ligne;
    }

    private static Abonnement abonnementCourant(List<Abonnement> abonnements, LocalDate ref) {
        return abonnements.stream()
                .filter(a -> "ACTIF".equalsIgnoreCase(a.getStatut())
                        && a.getDateDebut() != null && !a.getDateDebut().isAfter(ref)
                        && a.getDateFin() != null && !a.getDateFin().isBefore(ref))
                .findFirst()
                .orElse(abonnements.isEmpty() ? null : abonnements.get(0));
    }

    private void chargerAbonnement(List<Abonnement> abonnements) {
        blocHistoriqueAbonnements.getChildren().clear();
        if (abonnements.isEmpty()) {
            typeAbonnement.setText("Aucun abonnement");
            finAbonnement.setText("—");
            statutAbonnement.setText("Rapprochez-vous de l'accueil");
            badgeJoursRestants.setText("—");
            afficher(blocJaugeAbonnement, false);
            blocHistoriqueAbonnements.getChildren().add(etatVide(
                    "Aucun abonnement dans votre historique.", "fa-id-card"));
            return;
        }

        LocalDate aujourdHui = LocalDate.now();
        Abonnement courant = abonnementCourant(abonnements, aujourdHui);
        typeAbonnement.setText(joliType(courant.getType()));

        long jours = courant.getDateFin() == null
                ? 0
                : ChronoUnit.DAYS.between(aujourdHui, courant.getDateFin());

        finAbonnement.setText(courant.getDateFin() == null
                ? "—" : courant.getDateFin().format(FORMAT_LONG));
        statutAbonnement.setText(joliType(courant.getStatut()));

        badgeJoursRestants.setText(jours >= 0 ? "J-" + jours : "Expiré");
        badgeJoursRestants.getStyleClass().setAll("badge",
                jours < 0 ? "badge--erreur" : jours <= 7 ? "badge--alerte" : "badge--succes");

        chargerJaugeAbonnement(courant, aujourdHui);

        blocHistoriqueAbonnements.getChildren().clear();
        for (Abonnement abonnement : abonnements) {
            blocHistoriqueAbonnements.getChildren().add(ligneAbonnement(abonnement));
        }
    }

    private void chargerJaugeAbonnement(Abonnement courant, LocalDate aujourdHui) {
        LocalDate debut = courant.getDateDebut();
        LocalDate fin = courant.getDateFin();
        if (debut == null || fin == null || !fin.isAfter(debut)) {
            afficher(blocJaugeAbonnement, false);
            return;
        }

        double total = ChronoUnit.DAYS.between(debut, fin);
        double ecoule = ChronoUnit.DAYS.between(debut, aujourdHui);
        double ratio = Math.max(0, Math.min(1, total <= 0 ? 0 : ecoule / total));

        String ton = aujourdHui.isAfter(fin) ? "erreur"
                : ChronoUnit.DAYS.between(aujourdHui, fin) <= 7 ? "alerte" : "succes";
        jaugeAbonnement.getStyleClass().setAll("jauge__remplissage", "jauge__remplissage--" + ton);
        jaugeAbonnement.setMaxWidth(Region.USE_PREF_SIZE);
        jaugeAbonnement.setPrefWidth(200);

        texteJaugeAbonnement.setText(Math.round(ratio * 100) + " %");
        legendeJaugeAbonnement.setText("Du " + debut.format(FORMAT_LONG)
                + " au " + fin.format(FORMAT_LONG));
        afficher(blocJaugeAbonnement, true);

        // La largeur de la piste n'est connue qu'apres la pose dans la scene :
        // on relie la barre a la largeur reelle une fois le layout calcule.
        pisteJaugeAbonnement.widthProperty().addListener((o, ancien, largeur) -> {
            jaugeAbonnement.setPrefWidth(Math.max(0, largeur.doubleValue() * ratio));
        });
    }

    private void chargerSeances(List<MemberAccountService.Reservation> inscriptions) {
        reservationsCourantes = inscriptions;
        boolean pageSeances = "seances".equals(cleNavigation);
        List<MemberAccountService.Reservation> mesSeances = inscriptions.stream()
                .filter(r -> ("CONFIRMEE".equalsIgnoreCase(r.statut())
                        || "ATTENTE".equalsIgnoreCase(r.statut()))
                        && r.seance().getDateSeance() != null
                        && debutSeance(r.seance()).isAfter(LocalDateTime.now()))
                .filter(r -> !r.seance().isAnnulee())
                .toList();

        blocSeances.getChildren().clear();
        if (mesSeances.isEmpty()) {
            blocSeances.getChildren().add(etatVide(
                    pageSeances ? "Vous n'avez pas encore de réservation."
                            : "Aucune séance inscrite à afficher pour le moment.",
                    "fa-calendar"));
        } else {
            List<MemberAccountService.Reservation> affichees = mesSeances.stream().limit(5).toList();
            for (MemberAccountService.Reservation reservation : affichees) {
                Seance seance = reservation.seance();
                blocSeances.getChildren().add(ligneSeance(seance,
                        libelleStatutReservation(reservation)));
            }
        }
        afficher(blocSeances, !pageSeances);
        blocPlanningSeances.setVisible(pageSeances);
        blocPlanningSeances.setManaged(pageSeances);
        if (pageSeances) {
            catalogueSeances = compteMembreService.listerSeancesAReserver();
            List<String> types = catalogueSeances.stream()
                    .map(LigneSeance::getType)
                    .filter(type -> type != null && !type.isBlank())
                    .distinct()
                    .sorted(String.CASE_INSENSITIVE_ORDER)
                    .toList();
            filtreTypeSeance.getItems().setAll("Tous les types");
            filtreTypeSeance.getItems().addAll(types);
            if (filtreTypeSeance.getValue() == null || !filtreTypeSeance.getItems()
                    .contains(filtreTypeSeance.getValue())) {
                filtreTypeSeance.setValue("Tous les types");
            }
            construireJoursSeances();
            afficherOngletSeances();
            rafraichirDecouverteSeances();
            rafraichirReservationsSeances();
        } else {
            listePlanningSeances.getChildren().clear();
            listeReservationsSeances.getChildren().clear();
        }
    }

    private void configurerFiltresSeances() {
        if (filtresSeancesInitialises) {
            return;
        }
        filtreTypeSeance.getItems().setAll("Tous les types");
        filtreTypeSeance.setValue("Tous les types");
        filtrePlacesSeance.getItems().setAll("Toutes les disponibilités", "Places disponibles",
                "Liste d’attente possible");
        filtrePlacesSeance.setValue("Toutes les disponibilités");
        filtreReservationsSeances.getItems().setAll("À venir", "Tout l’historique",
                "En liste d’attente", "Annulées");
        filtreReservationsSeances.setValue("À venir");

        rechercheSeances.textProperty().addListener((obs, ancien, nouveau) -> rafraichirDecouverteSeances());
        filtreTypeSeance.valueProperty().addListener((obs, ancien, nouveau) -> rafraichirDecouverteSeances());
        filtrePlacesSeance.valueProperty().addListener((obs, ancien, nouveau) -> rafraichirDecouverteSeances());
        filtreReservationsSeances.valueProperty().addListener(
                (obs, ancien, nouveau) -> rafraichirReservationsSeances());
        filtresSeancesInitialises = true;
    }

    private void configurerAutoSaisie() {
        typeValeurAutoSaisie.getItems().setAll("Numérique", "Oui / Non");
        typeValeurAutoSaisie.setValue("Numérique");
        valeurBinaireAutoSaisie.getItems().setAll("Oui", "Non");
        valeurBinaireAutoSaisie.setDisable(true);
        typeValeurAutoSaisie.valueProperty().addListener((obs, ancien, type) -> {
            boolean binaire = "Oui / Non".equals(type);
            valeurAutoSaisie.setDisable(binaire);
            valeurBinaireAutoSaisie.setDisable(!binaire);
        });
        dateAutoSaisie.setValue(LocalDate.now());
        exerciceAutoSaisie.setCellFactory(liste -> new ListCell<>() {
            @Override
            protected void updateItem(OptionAutoSaisie option, boolean vide) {
                super.updateItem(option, vide);
                setText(vide || option == null ? null : option.libelle());
            }
        });
        exerciceAutoSaisie.setButtonCell(new ListCell<>() {
            @Override
            protected void updateItem(OptionAutoSaisie option, boolean vide) {
                super.updateItem(option, vide);
                setText(vide || option == null ? null : option.libelle());
            }
        });
        exerciceAutoSaisie.valueProperty().addListener((obs, ancien, option) -> {
            metriqueAutoSaisie.setText(option == null ? "" : Metrique.libelleDe(option.codeMetrique()));
            uniteAutoSaisie.setText(option == null ? "" : Metrique.uniteLisible(
                    option.codeMetrique(), option.uniteMetrique()));
        });
    }

    private void chargerOptionsAutoSaisie(ParcoursMembre.Dossier dossier) {
        List<OptionAutoSaisie> options = new ArrayList<>();
        for (ParcoursMembre.Entrainement entrainement : dossier.entrainements()) {
            if (entrainement.statut() != com.sallesport.shared.enums.StatutEntrainement.COMPLETED) {
                continue;
            }
            String quand = entrainement.termineLe() == null
                    ? "" : entrainement.termineLe().toLocalDate().format(FORMAT_LONG);
            for (ParcoursMembre.ExerciceEffectue exercice : entrainement.exercices()) {
                if (exercice.codeMetrique() == null || exercice.codeMetrique().isBlank()) {
                    continue;
                }
                String libelle = entrainement.programme() + " · " + exercice.exercice()
                        + (quand.isEmpty() ? "" : " · " + quand);
                options.add(new OptionAutoSaisie(exercice.id(), libelle,
                        exercice.codeMetrique().trim().toUpperCase(Locale.ROOT),
                        exercice.uniteMetrique()));
            }
        }
        exerciceAutoSaisie.setItems(FXCollections.observableArrayList(options));
        if (options.isEmpty()) {
            messageAutoSaisie.setText(
                    "Aucun exercice terminé avec une métrique prescrite n'est disponible.");
        } else {
            messageAutoSaisie.setText(
                    "La mesure restera en attente de validation par votre coach.");
            exerciceAutoSaisie.getSelectionModel().selectFirst();
        }
    }

    @FXML
    private void onSoumettrePerformance() {
        OptionAutoSaisie option = exerciceAutoSaisie.getValue();
        if (option == null) {
            messageAutoSaisie.setText("Choisissez un exercice terminé avec une métrique prescrite.");
            return;
        }
        try {
            boolean binaire = "Oui / Non".equals(typeValeurAutoSaisie.getValue());
            BigDecimal valeur = binaire ? null : decimalMesure(valeurAutoSaisie.getText());
            if (binaire && valeurBinaireAutoSaisie.getValue() == null) {
                throw new IllegalArgumentException("Choisissez le résultat de la mesure.");
            }
            Boolean valeurBinaire = binaire
                    ? "Oui".equals(valeurBinaireAutoSaisie.getValue()) : null;
            LocalDate mesureLe = dateAutoSaisie.getValue();
            if (mesureLe == null) {
                throw new IllegalArgumentException("Choisissez la date de la mesure.");
            }
            progressionService.soumettrePerformance(new ParcoursMembre.AutoSaisiePerformance(
                    option.entrainementExerciceId(), option.codeMetrique(), valeur, valeurBinaire,
                    option.uniteMetrique(), mesureLe.atStartOfDay()));
            valeurAutoSaisie.clear();
            valeurBinaireAutoSaisie.setValue(null);
            charger();
            // Le rechargement réinitialise le message d'aide : la confirmation
            // doit rester visible après la mise à jour de la timeline.
            messageAutoSaisie.setText("Mesure soumise : elle ne comptera dans votre progression "
                    + "qu'après validation de votre coach.");
        } catch (AppException | IllegalArgumentException erreur) {
            messageAutoSaisie.setText(erreur.getMessage());
        }
    }

    private static BigDecimal decimalMesure(String texte) {
        if (texte == null || texte.isBlank()) {
            throw new IllegalArgumentException("Indiquez la valeur numérique de la mesure.");
        }
        try {
            return new BigDecimal(texte.trim().replace(',', '.'));
        } catch (NumberFormatException erreur) {
            throw new IllegalArgumentException("Saisissez une valeur numérique valide.", erreur);
        }
    }

    @FXML
    private void onOngletDecouvrir() {
        ongletSeances = "decouvrir";
        afficherOngletSeances();
    }

    @FXML
    private void onOngletReservations() {
        ongletSeances = "reservations";
        afficherOngletSeances();
    }

    private void afficherOngletSeances() {
        boolean decouvrir = "decouvrir".equals(ongletSeances);
        afficher(vueDecouvrirSeances, decouvrir);
        afficher(vueReservationsSeances, !decouvrir);
        ongletDecouvrir.setSelected(decouvrir);
        ongletReservations.setSelected(!decouvrir);
    }

    @FXML
    private void onSemaineSeancesPrecedente() {
        debutSemaineSeances = debutSemaineSeances.minusWeeks(1);
        construireJoursSeances();
        rafraichirDecouverteSeances();
    }

    @FXML
    private void onSemaineSeancesCourante() {
        debutSemaineSeances = LocalDate.now().with(DayOfWeek.MONDAY);
        jourChoisiSeances = null;
        construireJoursSeances();
        rafraichirDecouverteSeances();
    }

    @FXML
    private void onSemaineSeancesSuivante() {
        debutSemaineSeances = debutSemaineSeances.plusWeeks(1);
        construireJoursSeances();
        rafraichirDecouverteSeances();
    }

    private void construireJoursSeances() {
        LocalDate finSemaine = debutSemaineSeances.plusDays(6);
        semaineSeances.setText("Du " + debutSemaineSeances.format(DATE_SEMAINE)
                + " au " + finSemaine.format(DATE_SEMAINE));
        groupeJoursSeance.getToggles().clear();
        joursSemaineSeances.getChildren().clear();
        ajouterFiltreJour(null, "Toute la semaine", "Toute la semaine");
        for (int i = 0; i < 7; i++) {
            LocalDate jour = debutSemaineSeances.plusDays(i);
            String libelle = capitalize(jour.format(JOUR_COURT)) + " " + jour.getDayOfMonth();
            ajouterFiltreJour(i, libelle, jour.format(JOUR_SEMAINE));
        }
    }

    private void ajouterFiltreJour(Integer jour, String libelle, String description) {
        ToggleButton bouton = new ToggleButton(libelle);
        bouton.setToggleGroup(groupeJoursSeance);
        bouton.setAccessibleText("Afficher les séances : " + description);
        bouton.getStyleClass().addAll("btn", "btn--secondaire", "booking-day");
        bouton.setSelected(jour == null ? jourChoisiSeances == null : jour.equals(jourChoisiSeances));
        bouton.setOnAction(event -> {
            jourChoisiSeances = jour;
            rafraichirDecouverteSeances();
        });
        joursSemaineSeances.getChildren().add(bouton);
    }

    private static String capitalize(String texte) {
        if (texte == null || texte.isEmpty()) {
            return texte;
        }
        return texte.substring(0, 1).toUpperCase(Locale.FRENCH) + texte.substring(1);
    }

    private void rafraichirDecouverteSeances() {
        listePlanningSeances.getChildren().clear();
        Set<Integer> inscrites = reservationsCourantes.stream()
                .filter(r -> !"ANNULEE".equalsIgnoreCase(r.statut()))
                .map(r -> r.seance().getId())
                .collect(Collectors.toSet());
        String recherche = rechercheSeances.getText() == null
                ? "" : rechercheSeances.getText().trim().toLowerCase(Locale.FRENCH);
        String type = filtreTypeSeance.getValue();
        String disponibilite = filtrePlacesSeance.getValue();
        List<LigneSeance> disponibles = catalogueSeances.stream()
                .filter(s -> !inscrites.contains(s.getId()))
                .filter(s -> type == null || type.equals("Tous les types") || type.equals(s.getType()))
                .filter(s -> recherche.isEmpty() || texteRecherche(s).contains(recherche))
                .filter(s -> !"Places disponibles".equals(disponibilite) || s.getPlacesLibres() > 0)
                .filter(s -> !"Liste d’attente possible".equals(disponibilite) || s.getPlacesLibres() == 0)
                .filter(s -> jourChoisiSeances == null
                        ? !s.getDateSeance().isBefore(debutSemaineSeances)
                                && !s.getDateSeance().isAfter(debutSemaineSeances.plusDays(6))
                        : s.getDateSeance().equals(debutSemaineSeances.plusDays(jourChoisiSeances)))
                .toList();
        resumeCatalogueSeances.setText(disponibles.size() + (disponibles.size() == 1
                ? " cours disponible" : " cours disponibles")
                + (jourChoisiSeances == null ? " cette semaine" : " le "
                        + debutSemaineSeances.plusDays(jourChoisiSeances).format(JOUR_SEMAINE)));
        if (disponibles.isEmpty()) {
            LocalDate debutPeriode = jourChoisiSeances == null
                    ? debutSemaineSeances : debutSemaineSeances.plusDays(jourChoisiSeances);
            LocalDate finPeriode = jourChoisiSeances == null
                    ? debutSemaineSeances.plusDays(6) : debutPeriode;
            boolean coursDansPeriode = catalogueSeances.stream().anyMatch(seance ->
                    !seance.getDateSeance().isBefore(debutPeriode)
                            && !seance.getDateSeance().isAfter(finPeriode));
            String message = coursDansPeriode
                    ? "Aucun cours ne correspond à ces filtres."
                    : jourChoisiSeances == null
                            ? "Aucun cours n’est programmé cette semaine."
                            : "Aucun cours n’est programmé ce jour-là.";
            listePlanningSeances.getChildren().add(etatVide(message, "fa-calendar"));
            return;
        }
        Map<LocalDate, List<LigneSeance>> parJour = new TreeMap<>();
        disponibles.forEach(seance -> parJour.computeIfAbsent(seance.getDateSeance(),
                jour -> new ArrayList<>()).add(seance));
        parJour.forEach((jour, seances) -> {
            VBox groupe = groupeJour(jour);
            for (LigneSeance seance : seances) {
                boolean complet = seance.getPlacesLibres() == 0;
                Button reserver = new Button(complet
                        ? "Rejoindre la liste d’attente" : "Réserver ma place");
                reserver.getStyleClass().addAll("btn", "btn--primaire");
                reserver.setOnAction(e -> reserverSeance(seance));
                groupe.getChildren().add(carteSeance(seance, complet ? "COMPLET" : "DISPONIBLE",
                        null, reserver, null));
            }
            listePlanningSeances.getChildren().add(groupe);
        });
    }

    private String texteRecherche(LigneSeance seance) {
        return (seance.getNom() + " " + seance.getType() + " " + seance.getNiveau() + " "
                + seance.getNomCoach() + " " + seance.getSalle()).toLowerCase(Locale.FRENCH);
    }

    private void rafraichirReservationsSeances() {
        listeReservationsSeances.getChildren().clear();
        long confirmees = reservationsCourantes.stream()
                .filter(r -> "CONFIRMEE".equalsIgnoreCase(r.statut()) && !r.seance().isAnnulee()).count();
        long attente = reservationsCourantes.stream()
                .filter(r -> "ATTENTE".equalsIgnoreCase(r.statut()) && !r.seance().isAnnulee()).count();
        resumeReservationsSeances.setText(confirmees + " place(s) confirmée(s) · "
                + attente + " en liste d’attente");

        String choix = filtreReservationsSeances.getValue();
        LocalDateTime maintenant = LocalDateTime.now();
        List<MemberAccountService.Reservation> resultat = reservationsCourantes.stream()
                .filter(r -> switch (choix == null ? "À venir" : choix) {
                    case "Tout l’historique" -> true;
                    case "En liste d’attente" -> "ATTENTE".equalsIgnoreCase(r.statut())
                            && !r.seance().isAnnulee() && debutSeance(r.seance()).isAfter(maintenant);
                    case "Annulées" -> "ANNULEE".equalsIgnoreCase(r.statut()) || r.seance().isAnnulee();
                    default -> !r.seance().isAnnulee()
                            && ("CONFIRMEE".equalsIgnoreCase(r.statut())
                                    || "ATTENTE".equalsIgnoreCase(r.statut()))
                            && !debutSeance(r.seance()).isBefore(maintenant);
                })
                .sorted(Comparator.comparing(r -> r.seance().getDateSeance()))
                .toList();
        if (resultat.isEmpty()) {
            String message = "Tout l’historique".equals(choix)
                    ? "Aucune réservation enregistrée pour le moment."
                    : "Aucune séance dans cette catégorie.";
            listeReservationsSeances.getChildren().add(etatVide(message, "fa-calendar"));
            return;
        }
        Map<LocalDate, List<MemberAccountService.Reservation>> parJour = new TreeMap<>();
        resultat.forEach(reservation -> parJour.computeIfAbsent(
                reservation.seance().getDateSeance(), jour -> new ArrayList<>()).add(reservation));
        parJour.forEach((jour, reservations) -> {
            VBox groupe = groupeJour(jour);
            for (MemberAccountService.Reservation reservation : reservations) {
                Seance seance = reservation.seance();
                boolean seanceAnnulee = seance.isAnnulee()
                        || "ANNULEE".equalsIgnoreCase(reservation.statut());
                String statut = seanceAnnulee ? "Séance annulée"
                        : libelleStatutReservation(reservation);
                Button annuler = null;
                if (!seanceAnnulee && peutAnnuler(reservation)) {
                    annuler = new Button("Annuler ma réservation");
                    annuler.getStyleClass().addAll("btn", "btn--secondaire");
                    annuler.setOnAction(e -> annulerReservation(reservation));
                }
                groupe.getChildren().add(carteSeance(seance,
                        seanceAnnulee ? "ANNULEE" : reservation.statut(),
                        seanceAnnulee ? "Cette séance a été annulée par la salle." : null,
                        null, annuler));
            }
            listeReservationsSeances.getChildren().add(groupe);
        });
    }

    private VBox groupeJour(LocalDate jour) {
        VBox groupe = new VBox(8);
        Label titre = new Label(jour.equals(LocalDate.now())
                ? "Aujourd’hui · " + capitalize(jour.format(JOUR_SEMAINE))
                : capitalize(jour.format(JOUR_SEMAINE)));
        titre.getStyleClass().add("groupe-liste__titre");
        groupe.getChildren().add(titre);
        return groupe;
    }

    private VBox carteSeance(LigneSeance seance, String statut, String sousStatut,
                             Button actionPrincipale, Button actionSecondaire) {
        Seance modele = new Seance();
        modele.setId(seance.getId());
        modele.setCoachId(seance.getCoachId());
        modele.setNom(seance.getNom());
        modele.setType(seance.getType());
        modele.setNiveau(seance.getNiveau());
        modele.setNomCoach(seance.getNomCoach());
        modele.setDateSeance(seance.getDateSeance());
        modele.setHeureDebut(seance.getHeureDebut());
        modele.setHeureFin(seance.getHeureFin());
        modele.setSalle(seance.getSalle());
        modele.setCapacite(seance.getCapacite());
        modele.setInscrits(seance.getInscrits());
        modele.setEnAttente(seance.getEnAttente());
        modele.setAnnulee(seance.isAnnulee());
        return carteSeance(modele, statut, sousStatut, actionPrincipale, actionSecondaire);
    }

    private VBox carteSeance(Seance seance, String statut, String sousStatut,
                             Button actionPrincipale, Button actionSecondaire) {
        VBox carte = new VBox(12);
        carte.getStyleClass().add("booking-card");
        HBox entete = new HBox(14);
        entete.setAlignment(Pos.CENTER_LEFT);

        VBox date = new VBox(1);
        date.setAlignment(Pos.CENTER);
        date.getStyleClass().add("booking-card__date");
        Label jour = new Label(capitalize(seance.getDateSeance().format(JOUR_COURT)));
        jour.getStyleClass().add("booking-card__weekday");
        Label numeroJour = new Label(String.valueOf(seance.getDateSeance().getDayOfMonth()));
        numeroJour.getStyleClass().add("booking-card__day");
        Label mois = new Label(capitalize(seance.getDateSeance()
                .format(DateTimeFormatter.ofPattern("MMM", Locale.FRENCH))));
        mois.getStyleClass().add("booking-card__month");
        date.getChildren().addAll(jour, numeroJour, mois);

        VBox details = new VBox(4);
        details.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(details, Priority.ALWAYS);
        HBox titreLigne = new HBox(8);
        titreLigne.setAlignment(Pos.CENTER_LEFT);
        Label nom = new Label(seance.getNom());
        nom.getStyleClass().add("booking-card__title");
        nom.setWrapText(true);
        Label badge = badgeStatut(statut);
        titreLigne.getChildren().addAll(nom, badge);
        Label horaire = new Label(seance.getHoraire());
        horaire.getStyleClass().add("booking-card__time");
        String coachNom = ((seance.getPrenomCoach() == null ? "" : seance.getPrenomCoach()) + " "
                + (seance.getNomCoach() == null ? "" : seance.getNomCoach())).trim();
        String coach = coachNom.isBlank() ? "Coach à confirmer" : "Coach " + coachNom;
        String lieu = seance.getSalle() == null || seance.getSalle().isBlank()
                ? "Salle à confirmer" : seance.getSalle();
        Label meta = new Label(coach + " · " + lieu
                + (seance.getNiveau() == null || seance.getNiveau().isBlank()
                        ? "" : " · " + seance.getNiveau()));
        meta.setWrapText(true);
        meta.getStyleClass().add("booking-card__meta");
        Label type = new Label(seance.getType() == null ? "Cours collectif" : seance.getType());
        type.getStyleClass().add("booking-card__type");
        details.getChildren().addAll(titreLigne, horaire, meta, type);
        entete.getChildren().addAll(date, details);

        HBox pied = new HBox(12);
        pied.setAlignment(Pos.CENTER_LEFT);
        ProgressBar progression = new ProgressBar(seance.getCapacite() <= 0 ? 0
                : Math.min(1, (double) seance.getInscrits() / seance.getCapacite()));
        progression.getStyleClass().add("booking-card__progress");
        progression.setPrefWidth(110);
        int placesLibres = Math.max(0, seance.getCapacite() - seance.getInscrits());
        Label places = new Label(placesLibres > 0
                ? placesLibres + " place(s) disponible(s) sur " + seance.getCapacite()
                : "Complet" + (seance.getEnAttente() > 0
                        ? " · " + seance.getEnAttente() + " en attente" : " · liste d’attente ouverte"));
        places.getStyleClass().add("booking-card__availability");
        places.setWrapText(true);
        pied.getChildren().addAll(progression, places);
        Region espace = new Region();
        HBox.setHgrow(espace, Priority.ALWAYS);
        pied.getChildren().add(espace);
        if (actionPrincipale != null) {
            pied.getChildren().add(actionPrincipale);
        }
        if (actionSecondaire != null) {
            pied.getChildren().add(actionSecondaire);
        }
        carte.getChildren().addAll(entete, pied);
        if (sousStatut != null && !sousStatut.isBlank()) {
            Label note = new Label(sousStatut);
            note.setWrapText(true);
            note.getStyleClass().add("booking-card__notice");
            carte.getChildren().add(note);
        }
        return carte;
    }

    private Label badgeStatut(String statut) {
        return switch (statut == null ? "" : statut.toUpperCase(Locale.ROOT)) {
            case "DISPONIBLE" -> badgePersonnalise("Places disponibles", "badge--succes");
            case "COMPLET", "ATTENTE" -> badgePersonnalise(
                    "COMPLET".equalsIgnoreCase(statut) ? "Complet" : "Liste d’attente", "badge--alerte");
            case "ANNULEE" -> badgePersonnalise("Séance annulée", "badge--neutre");
            case "PRESENT" -> badgePersonnalise("Présent", "badge--succes");
            case "ABSENT" -> badgePersonnalise("Absent", "badge--erreur");
            case "CONFIRMEE" -> new BadgeStatut("CONFIRMEE");
            default -> badgePersonnalise(statut, "badge--neutre");
        };
    }

    private Label badgePersonnalise(String libelle, String classe) {
        Label badge = new Label(libelle == null ? "" : libelle);
        badge.getStyleClass().addAll("badge", classe);
        return badge;
    }

    private String libelleStatutReservation(MemberAccountService.Reservation reservation) {
        if (reservation.seance().isAnnulee()) {
            return "Séance annulée";
        }
        return switch (reservation.statut() == null ? "" : reservation.statut().toUpperCase(Locale.ROOT)) {
            case "ATTENTE" -> "Liste d’attente";
            case "PRESENT" -> "Présent";
            case "ABSENT" -> "Absent";
            case "ANNULEE" -> "Annulée";
            default -> "Confirmée";
        };
    }

    private LocalDateTime debutSeance(Seance seance) {
        if (seance.getDateSeance() == null || seance.getHeureDebut() == null) {
            return LocalDateTime.MIN;
        }
        return LocalDateTime.of(seance.getDateSeance(), seance.getHeureDebut());
    }

    private boolean peutAnnuler(MemberAccountService.Reservation reservation) {
        String statut = reservation.statut();
        Seance seance = reservation.seance();
        return ("CONFIRMEE".equalsIgnoreCase(statut) || "ATTENTE".equalsIgnoreCase(statut))
                && !seance.isAnnulee()
                && seance.getDateSeance() != null
                && seance.getHeureDebut() != null
                && LocalDateTime.now().isBefore(LocalDateTime.of(
                        seance.getDateSeance(), seance.getHeureDebut()));
    }

    private void reserverSeance(LigneSeance seance) {
        try {
            SeanceDAO.ResultatInscription resultat = compteMembreService.reserverSeance(seance.getId());
            afficherMessageSeance(resultat.message(), !resultat.succes());
            if (resultat.succes()) {
                charger();
            }
        } catch (AppException erreur) {
            afficherMessageSeance(erreur.getMessage(), true);
        }
    }

    private void annulerReservation(MemberAccountService.Reservation reservation) {
        Alert confirmation = new Alert(Alert.AlertType.CONFIRMATION,
                "Annuler votre réservation pour « " + reservation.seance().getNom() + " » ?");
        confirmation.setTitle("Annuler la réservation");
        confirmation.setHeaderText(null);
        BoutonsDialogue.thematiser(confirmation, blocSeances);
        if (confirmation.showAndWait().filter(ButtonType.OK::equals).isEmpty()) {
            return;
        }
        try {
            SeanceDAO.Retrait retrait = compteMembreService.annulerMaReservation(reservation.inscriptionId());
            if (!retrait.succes()) {
                afficherMessageSeance("La réservation n'a pas pu être annulée.", true);
                return;
            }
            String message = retrait.promu() == null
                    ? "Votre réservation a été annulée."
                    : "Votre réservation a été annulée. " + retrait.promu()
                    + " a été promu depuis la liste d'attente.";
            afficherMessageSeance(message, false);
            charger();
        } catch (AppException erreur) {
            afficherMessageSeance(erreur.getMessage(), true);
        }
    }

    private void afficherMessageSeance(String message, boolean erreur) {
        Alert alerte = new Alert(erreur ? Alert.AlertType.ERROR : Alert.AlertType.INFORMATION, message);
        alerte.setTitle(erreur ? "Action impossible" : "Séances");
        alerte.setHeaderText(null);
        BoutonsDialogue.thematiser(alerte, blocSeances).showAndWait();
    }

    private void chargerPaiements(List<Paiement> tousLesPaiements) {
        List<Paiement> paiements = "paiements".equals(cleNavigation)
                ? tousLesPaiements : tousLesPaiements.stream().limit(5).toList();
        blocPaiements.getChildren().clear();
        if (paiements.isEmpty()) {
            blocPaiements.getChildren().add(etatVide("Aucun paiement enregistré", "fa-money"));
            return;
        }

        for (Paiement p : paiements) {
            HBox ligne = new HBox(10);
            ligne.setAlignment(Pos.CENTER_LEFT);
            ligne.getStyleClass().add("ligne-liste");

            String codeStatut = p.getStatut() == null ? "" : p.getStatut().toUpperCase(Locale.ROOT);
            String ton = switch (codeStatut) {
                case "VALIDE", "PAYE", "SUCCESS" -> "succes";
                case "EN_ATTENTE", "PENDING" -> "alerte";
                case "ECHOUE", "REFUSE", "FAILED" -> "erreur";
                case "INITIATED", "REFUNDED" -> "info";
                case "ANNULE", "CANCELLED", "EXPIRED" -> "neutre";
                default -> "info";
            };
            String icone = switch (ton) {
                case "succes" -> "fa-check-circle";
                case "alerte" -> "fa-clock-o";
                case "erreur" -> "fa-times-circle";
                case "neutre" -> "fa-minus-circle";
                default -> "fa-question-circle";
            };
            StackPane pave = new StackPane();
            pave.getStyleClass().addAll("ligne-liste__pave", "ligne-liste__pave--" + ton);
            FontIcon glyphe = new FontIcon(icone);
            glyphe.getStyleClass().addAll("ligne-liste__glyphe", "ligne-liste__glyphe--" + ton);
            pave.getChildren().add(glyphe);

            VBox infos = new VBox(2);
            infos.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(infos, Priority.ALWAYS);
            Label montant = new Label(formaterMontant(p.getMontant()));
            montant.getStyleClass().add("ligne-liste__titre");
            Label mode = new Label(joliType(p.getModePaiement()));
            mode.getStyleClass().add("ligne-liste__meta");
            BadgeStatut statut = new BadgeStatut(p.getStatut());
            infos.getChildren().addAll(montant, mode, statut);

            Label date = new Label(p.getDatePaiement() == null
                    ? "—" : p.getDatePaiement().toLocalDate().format(FORMAT_LONG));
            date.getStyleClass().add("ligne-liste__heure");

            ligne.getChildren().addAll(pave, infos, date);
            blocPaiements.getChildren().add(ligne);
        }
    }

    private void chargerParcours(ParcoursMembre.Dossier dossier) {
        contenuProgramme.getChildren().clear();
        contenuProgression.getChildren().clear();
        contenuObjectifs.getChildren().clear();
        syntheseProgression.getChildren().clear();
        String objectifProfil = ObjectifAdherent.libelle(dossier.objectifProfil());
        objectifProfilMembre.setText(objectifProfil.isBlank()
                ? "Aucun objectif principal n’est renseigné dans votre profil."
                : "Votre objectif principal : " + objectifProfil);

        afficherSyntheseProgression(dossier);
        chargerOptionsAutoSaisie(dossier);

        ParcoursMembre.Programme programme = dossier.programmeActuel();
        if (programme == null) {
            contenuProgramme.getChildren().add(etatVide(
                    "Votre coach ne vous a pas encore attribué de programme.", "fa-list"));
        } else {
            ajouterLigneParcours(contenuProgramme, programme.titre(),
                    "Version " + programme.version() + " · Coach " + valeurOuTiret(programme.nomCoach())
                            + (programme.publieLe() == null ? ""
                            : " · Publié le " + programme.publieLe().toLocalDate().format(FORMAT_LONG)),
                    programme.statut().name());
            if (programme.description() != null && !programme.description().isBlank()) {
                contenuProgramme.getChildren().add(texteDetail(programme.description()));
            }
            afficherEntrainementsProgrammes(programme, dossier.entrainements());
        }

        if (dossier.performances().isEmpty() && dossier.entrainements().isEmpty()) {
            contenuProgression.getChildren().add(etatVide(
                    "Aucune séance ni performance enregistrée. Dès que votre coach "
                            + "valide une mesure, elle apparaîtra ici.",
                    "fa-line-chart"));
        } else {
            // Une seule timeline, du plus récent au plus ancien : performances
            // officielles et séances ne sont plus deux listes déconnectées.
            record Evenement(LocalDateTime quand, ParcoursMembre.Performance performance,
                             ParcoursMembre.Entrainement entrainement) {
            }
            List<Evenement> evenements = new ArrayList<>();
            for (ParcoursMembre.Performance performance : dossier.performances()) {
                evenements.add(new Evenement(performance.enregistreLe(), performance, null));
            }
            for (ParcoursMembre.Entrainement entrainement : dossier.entrainements()) {
                LocalDateTime quand = entrainement.termineLe() != null
                        ? entrainement.termineLe() : entrainement.commenceLe();
                evenements.add(new Evenement(quand, null, entrainement));
            }
            evenements.sort(Comparator.comparing(Evenement::quand,
                    Comparator.nullsLast(Comparator.reverseOrder())));
            for (Evenement evenement : evenements) {
                if (evenement.performance() != null) {
                    afficherPerformance(evenement.performance());
                } else {
                    afficherEntrainement(evenement.entrainement());
                }
            }
        }

        if (dossier.objectifs().isEmpty()) {
            contenuObjectifs.getChildren().add(etatVide(
                    "Aucun objectif actif pour le moment. Vous pouvez proposer une idée à votre coach.",
                    "fa-check-circle"));
        } else {
            for (ParcoursMembre.Objectif objectif : dossier.objectifs()) {
                String cible = objectif.mesurable()
                        ? "Cible : " + valeur(objectif.cible()) + " "
                        + Metrique.uniteLisible(objectif.codeMetrique(), objectif.unite())
                        : "Cible : " + (Boolean.TRUE.equals(objectif.cibleBinaire())
                        ? "Oui" : "Non");
                String actuelle;
                if (!objectif.mesurable()) {
                    actuelle = "Valeur actuelle : " + (objectif.valeurBinaireActuelle() == null
                            ? "—" : objectif.valeurBinaireActuelle() ? "Oui" : "Non");
                } else if (objectif.valeurActuelle() == null) {
                    actuelle = "Aucune mesure depuis le début de l'objectif";
                } else {
                    actuelle = "Départ " + valeur(objectif.valeurInitiale())
                            + " → actuel " + valeur(objectif.valeurActuelle())
                            + " " + Metrique.uniteLisible(objectif.codeMetrique(), objectif.unite());
                }
                String periode = (objectif.debut() == null ? "—"
                        : objectif.debut().format(FORMAT_LONG)) + " – "
                        + (objectif.echeance() == null ? "—"
                        : objectif.echeance().format(FORMAT_LONG));
                String progressionMesure;
                if (objectif.valeurActuelle() == null && objectif.valeurBinaireActuelle() == null) {
                    progressionMesure = "Mesure physique : 0 % (aucune mesure validée)";
                } else {
                    progressionMesure = objectif.progressionPourcent() == null
                            ? "Mesure physique : progression indisponible"
                            : "Mesure physique : " + formaterPourcentage(objectif.progressionPourcent());
                }
                String assiduite = "Présences : " + objectif.presences() + " / "
                        + objectif.ciblePresences() + " attendues ("
                        + formaterPourcentage(objectif.progressionPresencePourcent()) + ")";
                HBox ligne = new HBox(10);
                ligne.setAlignment(Pos.CENTER_LEFT);
                ligne.getStyleClass().add("ligne-liste");
                VBox informations = new VBox(3);
                informations.setMaxWidth(Double.MAX_VALUE);
                HBox.setHgrow(informations, Priority.ALWAYS);
                Label libelle = new Label(valeurOuTiret(objectif.titre()));
                libelle.getStyleClass().add("ligne-liste__titre");
                String libelleProgramme = objectif.programme() == null
                        ? "Programme non associé" : "Programme : " + objectif.programme();
                Label detail = new Label(cible + " · " + actuelle + " · " + periode
                        + " · " + progressionMesure + " · " + assiduite + " · " + libelleProgramme);
                detail.setWrapText(true);
                detail.getStyleClass().add("ligne-liste__meta");
                informations.getChildren().addAll(libelle, detail);
                ligne.getChildren().add(informations);
                if (objectif.aValider()) {
                    ligne.getChildren().add(new BadgeStatut(
                            "Cible atteinte — à valider", Statuts.Ton.ALERTE));
                } else {
                    ligne.getChildren().add(new BadgeStatut(objectif.statut().name()));
                }
                contenuObjectifs.getChildren().add(ligne);
                contenuObjectifs.getChildren().add(jaugeObjectif(objectif));
                if (objectif.description() != null && !objectif.description().isBlank()) {
                    contenuObjectifs.getChildren().add(texteDetail(objectif.description()));
                }
            }
        }

        afficherPropositionsObjectifs(parcoursService.lireMesPropositionsObjectifs());
        chargerHistoriqueObjectifs(dossier.historiqueObjectifs());
    }

    private void afficherEntrainementsProgrammes(ParcoursMembre.Programme programme,
                                                  List<ParcoursMembre.Entrainement> executions) {
        Set<Integer> enCours = executions.stream()
                .filter(entrainement -> entrainement.statut() == com.sallesport.shared.enums.StatutEntrainement.IN_PROGRESS)
                .map(ParcoursMembre.Entrainement::programmeEntrainementId)
                .filter(id -> id > 0)
                .collect(Collectors.toSet());
        Label titreListe = new Label("Entraînements prévus");
        titreListe.getStyleClass().add("carte__sous");
        contenuProgramme.getChildren().add(titreListe);
        for (ParcoursMembre.EntrainementPlan entrainement : programme.entrainements()) {
            VBox carte = new VBox(6);
            carte.getStyleClass().add("ligne-liste");
            Label titre = new Label("Entraînement " + entrainement.ordre() + " · " + entrainement.titre());
            titre.getStyleClass().add("ligne-liste__titre");
            carte.getChildren().add(titre);
            for (ParcoursMembre.Prescription prescription : entrainement.prescriptions()) {
                List<String> details = new ArrayList<>();
                if (prescription.series() != null) {
                    details.add(prescription.series() + " séries");
                }
                if (prescription.repetitions() != null) {
                    details.add(prescription.repetitions() + " répétitions");
                }
                if (prescription.charge() != null) {
                    details.add(valeur(prescription.charge()) + " "
                            + valeurOuTiret(prescription.uniteCharge()));
                }
                if (prescription.reposSecondes() != null) {
                    details.add(prescription.reposSecondes() + " s de repos");
                }
                ajouterLigneParcours(carte, prescription.exercice(), String.join(" · ", details), null);
                if (prescription.consigne() != null && !prescription.consigne().isBlank()) {
                    carte.getChildren().add(texteDetail(prescription.consigne()));
                }
            }
            Button demarrer = new Button(enCours.contains(entrainement.id())
                    ? "Entraînement en cours" : "Démarrer cet entraînement");
            demarrer.getStyleClass().addAll("btn", "btn--primaire");
            demarrer.setDisable(enCours.contains(entrainement.id()));
            demarrer.setOnAction(event -> demarrerEntrainement(programme, entrainement));
            carte.getChildren().add(demarrer);
            contenuProgramme.getChildren().add(carte);
        }

        List<ParcoursMembre.Entrainement> enregistrements = executions.stream()
                .filter(entrainement -> entrainement.statut()
                        == com.sallesport.shared.enums.StatutEntrainement.IN_PROGRESS)
                .toList();
        if (!enregistrements.isEmpty()) {
            Label titreCours = new Label("À terminer");
            titreCours.getStyleClass().add("carte__sous");
            contenuProgramme.getChildren().add(titreCours);
            enregistrements.forEach(entrainement -> afficherEntrainementEnCours(entrainement));
        }
    }

    private void afficherEntrainementEnCours(ParcoursMembre.Entrainement entrainement) {
        VBox carte = new VBox(8);
        carte.getStyleClass().add("booking-card");
        Label titre = new Label(entrainement.titreEntrainement() == null
                ? entrainement.programme() : entrainement.titreEntrainement());
        titre.getStyleClass().add("booking-card__title");
        carte.getChildren().add(titre);
        for (ParcoursMembre.ExerciceEffectue exercice : entrainement.exercices()) {
            VBox exerciceCard = new VBox(5);
            exerciceCard.getStyleClass().add("ligne-liste");
            Label nom = new Label(exercice.exercice());
            nom.getStyleClass().add("ligne-liste__titre");
            Label prescription = new Label(resumePrescriptionSnapshot(exercice.prescriptionSnapshot()));
            prescription.setWrapText(true);
            prescription.getStyleClass().add("ligne-liste__meta");
            TextField repetitions = new TextField(exercice.repetitionsEffectuees() == null
                    ? "" : exercice.repetitionsEffectuees().toString());
            repetitions.setPromptText("Répétitions effectuées");
            repetitions.getStyleClass().add("champ");
            TextField charge = new TextField(exercice.chargeEffectuee() == null
                    ? "" : exercice.chargeEffectuee().toPlainString());
            charge.setPromptText("Charge effectuée");
            charge.getStyleClass().add("champ");
            TextField note = new TextField(exercice.note());
            note.setPromptText("Note (facultative)");
            note.getStyleClass().add("champ");
            Button enregistrer = new Button("Enregistrer");
            enregistrer.getStyleClass().addAll("btn", "btn--secondaire", "btn--sm");
            enregistrer.setOnAction(event -> enregistrerExercice(
                    exercice.id(), repetitions.getText(), charge.getText(), note.getText()));
            exerciceCard.getChildren().addAll(nom, prescription,
                    new HBox(8, repetitions, charge), note, enregistrer);
            carte.getChildren().add(exerciceCard);
        }
        TextField noteEntrainement = new TextField(entrainement.note());
        noteEntrainement.setPromptText("Comment s’est passé l’entraînement ? (facultatif)");
        noteEntrainement.getStyleClass().add("champ");
        Button terminer = new Button("Terminer l’entraînement");
        terminer.getStyleClass().addAll("btn", "btn--primaire");
        terminer.setOnAction(event -> terminerEntrainement(entrainement.id(), noteEntrainement.getText()));
        carte.getChildren().addAll(noteEntrainement, terminer);
        contenuProgramme.getChildren().add(carte);
    }

    private void demarrerEntrainement(ParcoursMembre.Programme programme,
                                      ParcoursMembre.EntrainementPlan entrainement) {
        try {
            parcoursService.demarrerEntrainement(programme.versionId(), entrainement.id());
            afficherMessageParcours("Entraînement démarré. Vous pouvez renseigner vos résultats.",
                    false);
            charger();
        } catch (AppException erreur) {
            afficherMessageParcours(erreur.getMessage(), true);
        }
    }

    private void enregistrerExercice(int exerciceId, String repetitions, String charge, String note) {
        try {
            Integer repetitionsEffectuees = entierOptionnel(repetitions);
            BigDecimal chargeEffectuee = decimalOptionnel(charge);
            parcoursService.declarerExerciceEffectue(exerciceId,
                    repetitionsEffectuees, chargeEffectuee, texteOptionnel(note));
            afficherMessageParcours("Résultats enregistrés.", false);
            charger();
        } catch (AppException | IllegalArgumentException erreur) {
            afficherMessageParcours(erreur.getMessage(), true);
        }
    }

    private void terminerEntrainement(int entrainementId, String note) {
        try {
            parcoursService.terminerEntrainement(entrainementId,
                    com.sallesport.shared.enums.StatutEntrainement.COMPLETED, texteOptionnel(note));
            afficherMessageParcours("Entraînement terminé. Il apparaît dans votre historique.", false);
            charger();
        } catch (AppException erreur) {
            afficherMessageParcours(erreur.getMessage(), true);
        }
    }

    private Integer entierOptionnel(String texte) {
        String valeur = texteOptionnel(texte);
        if (valeur == null) {
            return null;
        }
        try {
            return Integer.valueOf(valeur);
        } catch (NumberFormatException erreur) {
            throw new IllegalArgumentException("Saisissez un nombre entier de répétitions.", erreur);
        }
    }

    private BigDecimal decimalOptionnel(String texte) {
        String valeur = texteOptionnel(texte);
        if (valeur == null) {
            return null;
        }
        try {
            return new BigDecimal(valeur.replace(',', '.'));
        } catch (NumberFormatException erreur) {
            throw new IllegalArgumentException("Saisissez une charge numérique valide.", erreur);
        }
    }

    private String texteOptionnel(String texte) {
        return texte == null || texte.isBlank() ? null : texte.trim();
    }

    private void soumettrePropositionObjectif() {
        try {
            parcoursService.proposerObjectif(titrePropositionObjectif.getText(),
                    texteOptionnel(descriptionPropositionObjectif.getText()),
                    echeancePropositionObjectif.getValue());
            titrePropositionObjectif.clear();
            descriptionPropositionObjectif.clear();
            echeancePropositionObjectif.setValue(null);
            afficherMessageParcours("Proposition envoyée à votre coach.", false);
            charger();
        } catch (AppException erreur) {
            afficherMessageParcours(erreur.getMessage(), true);
        }
    }

    private void afficherPropositionsObjectifs(List<ParcoursMembre.PropositionObjectif> propositions) {
        listePropositionsObjectifs.getChildren().clear();
        if (propositions.isEmpty()) {
            listePropositionsObjectifs.getChildren().add(new Label("Aucune proposition envoyée."));
            return;
        }
        for (ParcoursMembre.PropositionObjectif proposition : propositions) {
            String statut = switch (proposition.statut()) {
                case "PENDING" -> "En attente de votre coach";
                case "ACCEPTED" -> "Formalisé avec votre coach";
                case "DECLINED" -> "Examiné par votre coach";
                default -> proposition.statut();
            };
            String objectifProfil = ObjectifAdherent.libelle(proposition.objectifProfil());
            String detail = (objectifProfil.isBlank() ? ""
                    : "Profil : " + objectifProfil + " · ") + statut
                    + (proposition.echeance() == null ? ""
                    : " · Échéance souhaitée : " + proposition.echeance().format(FORMAT_LONG));
            ajouterLigneParcours(listePropositionsObjectifs, proposition.titre(), detail,
                    proposition.statut());
            if (proposition.commentaireCoach() != null && !proposition.commentaireCoach().isBlank()) {
                listePropositionsObjectifs.getChildren().add(texteDetail(proposition.commentaireCoach()));
            }
        }
    }

    @FXML
    private void onProposerObjectif() {
        soumettrePropositionObjectif();
    }

    private void afficherMessageParcours(String message, boolean erreur) {
        Alert alerte = new Alert(erreur ? Alert.AlertType.ERROR : Alert.AlertType.INFORMATION, message);
        alerte.setTitle(erreur ? "Action impossible" : "Mon parcours");
        alerte.setHeaderText(null);
        BoutonsDialogue.thematiser(alerte, carteObjectifs).showAndWait();
    }

    private String resumePrescriptionSnapshot(String snapshot) {
        if (snapshot == null || snapshot.isBlank()) {
            return "Aucune prescription enregistrée.";
        }
        JsonObject prescription = JsonParser.parseString(snapshot).getAsJsonObject();
        List<String> details = new ArrayList<>();
        ajouterDetailPrescription(details, prescription, "series", "séries");
        ajouterDetailPrescription(details, prescription, "repetitions", "répétitions");
        ajouterDetailPrescription(details, prescription, "charge", valeurJson(prescription, "uniteCharge"));
        ajouterDetailPrescription(details, prescription, "reposSecondes", "s de repos");
        String consigne = valeurJson(prescription, "consigne");
        if (consigne != null && !consigne.isBlank()) {
            details.add(consigne);
        }
        return details.isEmpty() ? "Prescription de l’entraînement enregistrée."
                : String.join(" · ", details);
    }

    private void ajouterDetailPrescription(List<String> details, JsonObject prescription,
                                           String champ, String unite) {
        String valeur = valeurJson(prescription, champ);
        if (valeur != null && !valeur.isBlank()) {
            details.add(unite == null || unite.isBlank() ? valeur : valeur + " " + unite);
        }
    }

    private String valeurJson(JsonObject objet, String champ) {
        JsonElement element = objet.get(champ);
        return element == null || element.isJsonNull() ? null : element.getAsString();
    }

    private void chargerHistoriqueObjectifs(List<ParcoursMembre.HistoriqueObjectif> historique) {
        if (historique.isEmpty()) {
            return;
        }
        Label titre = new Label("Historique des objectifs");
        titre.getStyleClass().add("carte__titre");
        contenuObjectifs.getChildren().add(titre);
        for (ParcoursMembre.HistoriqueObjectif entree : historique) {
            String detail = valeurOuTiret(entree.ancienStatut() == null ? "—"
                    : entree.ancienStatut().name())
                    + " → " + valeurOuTiret(entree.nouveauStatut() == null ? "—"
                    : entree.nouveauStatut().name())
                    + " · " + dateHeure(entree.modifieLe())
                    + " · par " + valeurOuTiret(entree.modifiePar());
            ajouterLigneParcours(contenuObjectifs, entree.titreObjectif(), detail, null);
            if (entree.commentaire() != null && !entree.commentaire().isBlank()) {
                contenuObjectifs.getChildren().add(texteDetail(entree.commentaire()));
            }
        }
    }

    private void chargerNotifications(List<ParcoursMembre.Notification> notifications) {
        contenuNotifications.getChildren().clear();
        long nonLues = notifications.stream().filter(n -> !n.lue()).count();
        statNotificationsNonLues.setText(String.valueOf(nonLues));
        statNotificationsMeta.setText(nonLues > 0 ? "À consulter" : "Tout est lu");
        boutonToutLire.setVisible(nonLues > 0);
        boutonToutLire.setManaged(nonLues > 0);
        if (notifications.isEmpty()) {
            contenuNotifications.getChildren().add(etatVide(
                    "Vous n’avez aucune notification.", "fa-bell"));
            return;
        }
        for (ParcoursMembre.Notification notification : notifications) {
            contenuNotifications.getChildren().add(ligneNotification(notification));
        }
    }

    private HBox ligneNotification(ParcoursMembre.Notification notification) {
        HBox ligne = new HBox(10);
        ligne.setAlignment(Pos.CENTER_LEFT);
        ligne.getStyleClass().add("ligne-liste");

        VBox informations = new VBox(3);
        informations.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(informations, Priority.ALWAYS);
        Label libelle = new Label(valeurOuTiret(notification.titre()));
        libelle.getStyleClass().add("ligne-liste__titre");
        informations.getChildren().add(libelle);
        String detail = valeurOuTiret(notification.message()) + " · "
                + dateHeure(notification.creeLe());
        Label description = new Label(detail);
        description.setWrapText(true);
        description.getStyleClass().add("ligne-liste__meta");
        informations.getChildren().add(description);
        ligne.getChildren().add(informations);

        if (notification.lue()) {
            ligne.getChildren().add(new BadgeStatut("LUE"));
        } else {
            Button acquitter = new Button("Marquer comme lue");
            acquitter.getStyleClass().addAll("btn", "btn--secondaire", "btn--xs");
            acquitter.setOnAction(e -> marquerCommeLue(notification.id()));
            ligne.getChildren().add(acquitter);
        }
        return ligne;
    }

    @FXML
    private void onToutMarquerCommeLu() {
        try {
            int nombre = notificationsService.marquerToutesCommeLues();
            if (nombre > 0) {
                chargerNotifications(notificationsService.listerMesNotifications());
            }
        } catch (AppException erreur) {
            afficherErreurLecture("Impossible d'acquitter vos notifications",
                    erreur.getMessage());
        }
    }

    private void marquerCommeLue(int notificationId) {
        try {
            notificationsService.marquerCommeLue(notificationId);
            chargerNotifications(notificationsService.listerMesNotifications());
        } catch (AppException erreur) {
            afficherErreurLecture("Impossible d'acquitter la notification",
                    erreur.getMessage());
        }
    }

    private void afficherErreurLecture(String titre, String detail) {
        Alert alerte = new Alert(Alert.AlertType.WARNING);
        alerte.setTitle(titre);
        alerte.setHeaderText(titre);
        alerte.setContentText(detail);
        BoutonsDialogue.thematiser(alerte, blocSeances).show();
    }

    private void afficherSyntheseProgression(ParcoursMembre.Dossier dossier) {
        ProgressionService.Progression progression = new ProgressionService()
                .analyser(dossier.entrainements(), dossier.performances(), LocalDate.now());

        FlowPane cartes = new FlowPane(12, 12);
        cartes.setPrefWrapLength(1100);
        cartes.getChildren().addAll(
                carteSeances(progression),
                carteVolume(progression),
                carteRegularite(progression),
                carteRecords(progression));
        syntheseProgression.getChildren().add(cartes);
        syntheseProgression.getChildren().add(graphiquePerformance(progression));
        syntheseProgression.getChildren().add(graphiqueVolume(progression));
        syntheseProgression.getChildren().add(listeRecords(progression));
    }

    private CarteStat carteSeances(ProgressionService.Progression progression) {
        int seances = progression.seancesTerminees30Jours();
        String meta = seances == 0
                ? "Aucune séance terminée sur les 30 derniers jours"
                : "sur les 30 derniers jours";
        double[] tendance = progression.aUneTendanceDeSeances()
                ? progression.seancesParSemaine12().stream().mapToDouble(Integer::doubleValue).toArray()
                : new double[0];
        return new CarteStat("Séances terminées", String.valueOf(seances), meta,
                "fa-check-circle-o", CarteStat.Ton.PRIMAIRE, tendance).largeur(260);
    }

    private CarteStat carteVolume(ProgressionService.Progression progression) {
        BigDecimal volume = progression.volumeSemaineCourante();
        BigDecimal variation = ProgressionService.variationVolume(progression);
        String meta;
        CarteStat.Ton tonMeta = null;
        if (volume.signum() == 0) {
            meta = "Aucune charge déclarée cette semaine";
        } else if (variation == null) {
            meta = "cette semaine · hors poids du corps";
        } else {
            meta = "cette semaine · " + (variation.signum() > 0 ? "+" : "") + valeur(variation)
                    + " % vs semaine dernière";
            tonMeta = variation.signum() >= 0 ? CarteStat.Ton.SUCCES : CarteStat.Ton.ERREUR;
        }
        CarteStat carte = new CarteStat("Volume déclaré", formaterVolume(volume), meta,
                "fa-bar-chart", CarteStat.Ton.PRIMAIRE).largeur(260);
        return tonMeta == null ? carte : carte.tonMeta(tonMeta);
    }

    private CarteStat carteRegularite(ProgressionService.Progression progression) {
        int actives = progression.semainesActives8();
        return new CarteStat("Régularité",
                actives + "/" + ProgressionService.SEMAINES_REGULARITE,
                actives == 0 ? "pas encore assez de recul sur 8 semaines"
                        : "semaines actives sur 8", "fa-calendar-check-o",
                CarteStat.Ton.INFO).largeur(260);
    }

    private CarteStat carteRecords(ProgressionService.Progression progression) {
        int records = progression.nombreRecords();
        return new CarteStat("Records personnels", String.valueOf(records),
                records == 0 ? "Aucun record tant qu'une performance n'est pas validée"
                        : records > 1 ? "meilleures performances validées"
                        : "meilleure performance validée",
                "fa-trophy", CarteStat.Ton.SUCCES).largeur(260);
    }

    /**
     * Volume déclaré par semaine sur huit semaines.
     *
     * <p>Barres, jamais un camembert : la question est une comparaison de
     * volumes dans le temps (Cleveland &amp; McGill). L'axe part de zéro, la
     * barre de la semaine en cours est mise en avant, et chaque barre porte sa
     * date et sa valeur en infobulle.</p>
     */
    private VBox graphiqueVolume(ProgressionService.Progression progression) {
        VBox bloc = new VBox(6);
        Label titre = new Label("Volume d'entraînement — 8 semaines");
        titre.getStyleClass().add("carte__sous");
        bloc.getChildren().add(titre);

        boolean aucuneCharge = progression.volumes8().stream()
                .allMatch(semaine -> semaine.volume().signum() == 0);
        if (aucuneCharge) {
            bloc.getChildren().add(etatVide(
                    "Aucune charge déclarée sur les 8 dernières semaines.",
                    "fa-bar-chart"));
            return bloc;
        }

        CategoryAxis semaines = new CategoryAxis();
        semaines.setLabel("Semaine");
        NumberAxis charges = new NumberAxis();
        charges.setLabel("kg");
        charges.setForceZeroInRange(true);
        charges.setMinorTickVisible(false);

        BarChart<String, Number> graphique = new BarChart<>(semaines, charges);
        graphique.getStyleClass().add("graphique");
        graphique.setLegendVisible(false);
        graphique.setAnimated(false);
        graphique.setPrefHeight(240);
        graphique.setCategoryGap(12);
        graphique.setBarGap(0);
        graphique.setAccessibleText("Volume d'entraînement déclaré sur les 8 dernières semaines");

        DateTimeFormatter etiquette = DateTimeFormatter.ofPattern("d MMM", Locale.FRENCH);
        XYChart.Series<String, Number> serie = new XYChart.Series<>();
        List<ProgressionService.VolumeHebdomadaire> semaines8 = progression.volumes8();
        for (int index = 0; index < semaines8.size(); index++) {
            ProgressionService.VolumeHebdomadaire semaine = semaines8.get(index);
            String libelle = semaine.lundi().format(etiquette);
            XYChart.Data<String, Number> donnee = new XYChart.Data<>(libelle, semaine.volume());
            boolean courante = index == semaines8.size() - 1;
            Tooltip infobulle = new Tooltip("Semaine du " + libelle + " — "
                    + formaterVolume(semaine.volume()));
            donnee.nodeProperty().addListener((observable, avant, noeud) -> {
                if (noeud != null) {
                    Tooltip.install(noeud, infobulle);
                    noeud.pseudoClassStateChanged(SEMAINE_EN_COURS, courante);
                }
            });
            serie.getData().add(donnee);
        }
        graphique.getData().add(serie);
        bloc.getChildren().add(graphique);
        Label definition = new Label(
                "Volume = répétitions × charge déclarée ; le poids du corps est exclu.");
        definition.setWrapText(true);
        definition.getStyleClass().add("carte__sous");
        bloc.getChildren().add(definition);
        return bloc;
    }

    private VBox graphiquePerformance(ProgressionService.Progression progression) {
        VBox bloc = new VBox(8);
        Label titre = new Label("Évolution d'un exercice");
        titre.getStyleClass().add("carte__sous");
        bloc.getChildren().add(titre);

        if (progression.seriesPerformance().isEmpty()) {
            bloc.getChildren().add(etatVide(
                    "Deux mesures validées sur un même exercice sont nécessaires "
                            + "pour afficher une courbe.",
                    "fa-line-chart"));
            return bloc;
        }

        ComboBox<ProgressionService.SeriePerformance> choix = new ComboBox<>();
        choix.getItems().setAll(progression.seriesPerformance());
        choix.setConverter(new StringConverter<>() {
            @Override
            public String toString(ProgressionService.SeriePerformance serie) {
                return serie == null ? ""
                        : serie.exercice() + " — " + Metrique.libelleDe(serie.codeMetrique());
            }

            @Override
            public ProgressionService.SeriePerformance fromString(String texte) {
                return null;
            }
        });
        choix.setMaxWidth(420);
        choix.setAccessibleText("Exercice dont afficher l'évolution");

        VBox zone = new VBox();
        // La première série est dessinée tout de suite, sans dépendre de
        // l'ordre d'initialisation du sélecteur : l'écran montre une courbe
        // dès l'ouverture, puis le listener ne gère que les changements.
        ProgressionService.SeriePerformance premiere = choix.getItems().get(0);
        zone.getChildren().setAll(courbePerformance(premiere));
        choix.getSelectionModel().selectFirst();
        choix.valueProperty().addListener((observable, avant, serie) -> {
            if (serie == null) {
                zone.getChildren().clear();
            } else {
                zone.getChildren().setAll(courbePerformance(serie));
            }
        });

        Label source = new Label("Mesures officielles validées par le coach.");
        source.setWrapText(true);
        source.getStyleClass().add("carte__sous");

        bloc.getChildren().addAll(choix, zone, source);
        return bloc;
    }

    private Node courbePerformance(ProgressionService.SeriePerformance serie) {
        DateTimeFormatter jour = DateTimeFormatter.ofPattern("d MMM", Locale.FRENCH);
        DateTimeFormatter jourComplet = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.FRENCH);

        NumberAxis temps = new NumberAxis();
        temps.setMinorTickVisible(false);
        temps.setForceZeroInRange(false);
        long premier = serie.points().get(0).quand().toLocalDate().toEpochDay();
        long dernier = serie.derniereMesure().toLocalDate().toEpochDay();
        long etendue = Math.max(1, dernier - premier);
        temps.setTickUnit(etendue <= 14 ? 2 : etendue <= 70 ? 7 : 30);
        temps.setTickLabelFormatter(new StringConverter<>() {
            @Override
            public String toString(Number valeur) {
                return LocalDate.ofEpochDay(valeur.longValue()).format(jour);
            }

            @Override
            public Number fromString(String texte) {
                return null;
            }
        });

        NumberAxis mesures = new NumberAxis();
        mesures.setLabel(serie.unite().isBlank() ? "valeur" : serie.unite());
        mesures.setMinorTickVisible(false);
        // Une performance n'est jamais négative : partir de zéro évite une
        // échelle tronquée qui exagérerait une variation minime.
        mesures.setForceZeroInRange(true);

        LineChart<Number, Number> graphique = new LineChart<>(temps, mesures);
        graphique.getStyleClass().add("graphique");
        graphique.setLegendVisible(false);
        graphique.setAnimated(false);
        graphique.setPrefHeight(240);
        graphique.setCreateSymbols(true);
        graphique.setAccessibleText("Évolution de " + serie.exercice() + ", "
                + Metrique.libelleDe(serie.codeMetrique()) + ", "
                + serie.points().size() + " mesures officielles");

        XYChart.Series<Number, Number> donnees = new XYChart.Series<>();
        for (ProgressionService.PointPerformance point : serie.points()) {
            double abscisse = point.quand().toLocalDate().toEpochDay();
            XYChart.Data<Number, Number> donnee = new XYChart.Data<>(abscisse, point.valeur());
            String valeur = valeur(point.valeur())
                    + (serie.unite().isBlank() ? "" : " " + serie.unite());
            Tooltip infobulle = new Tooltip(
                    point.quand().toLocalDate().format(jourComplet) + " — " + valeur);
            donnee.nodeProperty().addListener((observable, avant, noeud) -> {
                if (noeud != null) {
                    Tooltip.install(noeud, infobulle);
                }
            });
            donnees.getData().add(donnee);
        }
        graphique.getData().add(donnees);

        VBox conteneur = new VBox(4, graphique);
        if (serie.tronquee()) {
            Label partiel = new Label("Les " + serie.points().size()
                    + " mesures les plus récentes sont affichées.");
            partiel.setWrapText(true);
            partiel.getStyleClass().add("carte__sous");
            conteneur.getChildren().add(partiel);
        }
        return conteneur;
    }

    private VBox listeRecords(ProgressionService.Progression progression) {
        VBox bloc = new VBox(6);
        Label titre = new Label("Records personnels");
        titre.getStyleClass().add("carte__sous");
        bloc.getChildren().add(titre);

        if (progression.records().isEmpty()) {
            bloc.getChildren().add(etatVide(
                    "Aucun record tant qu'une performance n'est pas validée par votre coach.",
                    "fa-trophy"));
            return bloc;
        }
        for (ProgressionService.RecordPersonnel record : progression.records()) {
            HBox ligne = new HBox(10);
            ligne.setAlignment(Pos.CENTER_LEFT);
            ligne.getStyleClass().add("ligne-liste");

            VBox informations = new VBox(2);
            informations.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(informations, Priority.ALWAYS);
            Label exercice = new Label(valeurOuTiret(record.exercice()));
            exercice.getStyleClass().add("ligne-liste__titre");
            String mesure = Metrique.libelleDe(record.codeMetrique()) + " : "
                    + valeur(record.valeur()) + " "
                    + Metrique.uniteLisible(record.codeMetrique(), record.unite());
            Label detail = new Label(mesure.trim() + " · "
                    + (record.quand() == null ? "date inconnue"
                    : dateHeure(record.quand())));
            detail.setWrapText(true);
            detail.getStyleClass().add("ligne-liste__meta");
            informations.getChildren().addAll(exercice, detail);

            ligne.getChildren().addAll(informations,
                    new BadgeStatut("Record", Statuts.Ton.SUCCES));
            bloc.getChildren().add(ligne);
        }
        return bloc;
    }

    private static String formaterVolume(BigDecimal volume) {
        long arrondi = (volume == null ? BigDecimal.ZERO : volume)
                .setScale(0, java.math.RoundingMode.HALF_UP).longValue();
        return Formats.nombre(arrondi) + " kg";
    }

    private void afficherPerformance(ParcoursMembre.Performance performance) {
        String unite = Metrique.uniteLisible(performance.codeMetrique(), performance.unite());
        String mesure = performance.valeurBinaire() != null
                ? (performance.valeurBinaire() ? "Réalisé" : "Non réalisé")
                : unite.isEmpty() ? valeur(performance.valeur())
                : valeur(performance.valeur()) + " " + unite;
        String statut = performance.statutValidation() == null
                ? "VALIDE" : performance.statutValidation().name();
        String prefixe = performance.estOfficielle() ? "Mesure validée"
                : "Mesure " + (performance.statutValidation() == null ? "en attente"
                : performance.statutValidation().libelle().toLowerCase(Locale.ROOT));
        String auteur = performance.nomCoach() == null || performance.nomCoach().isBlank()
                ? "Saisie par le membre" : "Coach " + performance.nomCoach();
        String motif = "REFUSEE".equals(statut) && performance.commentaireValidation() != null
                ? " · Motif : " + performance.commentaireValidation() : "";
        String description = prefixe + " · " + Metrique.libelleDe(performance.codeMetrique())
                + " : " + mesure
                + " · " + dateHeure(performance.enregistreLe())
                + " · " + auteur + motif;
        ajouterLigneParcours(contenuProgression, performance.exercice(), description, statut);
    }

    private void afficherEntrainement(ParcoursMembre.Entrainement entrainement) {
        String titre = entrainement.titreEntrainement() != null
                && !entrainement.titreEntrainement().isBlank()
                ? entrainement.titreEntrainement()
                : "Séance " + valeurOuTiret(entrainement.programme());
        String quand = entrainement.termineLe() != null
                ? "Terminée le " + dateHeure(entrainement.termineLe())
                : "Commencée le " + dateHeure(entrainement.commenceLe());
        ajouterLigneParcours(contenuProgression, titre, quand, entrainement.statut().name());
        for (ParcoursMembre.ExerciceEffectue exercice : entrainement.exercices()) {
            String detail = resumePrescriptionSnapshot(exercice.prescriptionSnapshot());
            if (exercice.repetitionsEffectuees() != null) {
                detail = concatener(detail,
                        "Effectué : " + exercice.repetitionsEffectuees() + " répétitions");
            }
            if (exercice.chargeEffectuee() != null) {
                detail = concatener(detail,
                        "charge effectuée " + valeur(exercice.chargeEffectuee()));
            }
            ajouterLigneParcours(contenuProgression, exercice.exercice(), detail, null);
        }
        if (entrainement.note() != null && !entrainement.note().isBlank()) {
            contenuProgression.getChildren().add(texteDetail(entrainement.note()));
        }
    }

    private VBox jaugeObjectif(ParcoursMembre.Objectif objectif) {
        VBox bloc = new VBox(6);
        bloc.setMaxWidth(Double.MAX_VALUE);
        if (!objectif.mesurable()) {
            bloc.getChildren().add(legendeJauge(
                    "Objectif qualitatif : seul le coach peut le valider."));
            return bloc;
        }
        if (objectif.progressionGlobalePourcent() == null) {
            bloc.getChildren().add(legendeJauge(
                    "Progression globale indisponible pour cet objectif."));
            return bloc;
        }
        double ratio = Math.max(0, Math.min(1,
                objectif.progressionGlobalePourcent().doubleValue() / 100.0));
        StackPane piste = new StackPane();
        piste.getStyleClass().add("jauge");
        piste.setAlignment(Pos.CENTER_LEFT);
        piste.setMaxWidth(Double.MAX_VALUE);
        Region remplissage = new Region();
        remplissage.getStyleClass().add("jauge__remplissage");
        if (objectif.atteint()) {
            remplissage.getStyleClass().add("jauge__remplissage--succes");
        }
        remplissage.setMinHeight(6);
        remplissage.setMaxWidth(Region.USE_PREF_SIZE);
        piste.getChildren().add(remplissage);
        piste.widthProperty().addListener((observable, ancienne, largeur) ->
                remplissage.setPrefWidth(Math.max(0, largeur.doubleValue() * ratio)));
        HBox.setHgrow(piste, Priority.ALWAYS);
        Label pourcentage = new Label("Global " + formaterPourcentage(objectif.progressionGlobalePourcent()));
        pourcentage.getStyleClass().add("jauge__legende");
        HBox ligne = new HBox(10, piste, pourcentage);
        ligne.setAlignment(Pos.CENTER_LEFT);
        ligne.setMaxWidth(Double.MAX_VALUE);
        bloc.getChildren().addAll(ligne, legendeJauge(
                "Score combiné : 70 % mesure physique validée et 30 % assiduité, "
                        + ProgressionCalculateur.PRESENCES_CIBLE_PAR_SEMAINE
                        + " présences visées par semaine."));
        return bloc;
    }

    private Label legendeJauge(String texte) {
        Label legende = new Label(texte);
        legende.setWrapText(true);
        legende.getStyleClass().add("jauge__legende");
        return legende;
    }

    private static String formaterPourcentage(BigDecimal pourcentage) {
        if (pourcentage == null) {
            return "—";
        }
        return pourcentage.stripTrailingZeros().toPlainString().replace('.', ',') + " %";
    }

    private void ajouterLigneParcours(VBox cible, String titre, String description, String statut) {
        HBox ligne = new HBox(10);
        ligne.setAlignment(Pos.CENTER_LEFT);
        ligne.getStyleClass().add("ligne-liste");
        VBox informations = new VBox(3);
        informations.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(informations, Priority.ALWAYS);
        Label libelle = new Label(valeurOuTiret(titre));
        libelle.getStyleClass().add("ligne-liste__titre");
        informations.getChildren().add(libelle);
        if (description != null && !description.isBlank()) {
            Label detail = new Label(description);
            detail.setWrapText(true);
            detail.getStyleClass().add("ligne-liste__meta");
            informations.getChildren().add(detail);
        }
        ligne.getChildren().add(informations);
        if (statut != null && !statut.isBlank()) {
            ligne.getChildren().add(new BadgeStatut(statut));
        }
        cible.getChildren().add(ligne);
    }

    private Label texteDetail(String texte) {
        Label detail = new Label(texte);
        detail.setWrapText(true);
        detail.getStyleClass().add("ligne-liste__meta");
        return detail;
    }

    private static String valeur(BigDecimal valeur) {
        return valeur == null ? "—"
                : valeur.stripTrailingZeros().toPlainString().replace('.', ',');
    }

    private static String dateHeure(java.time.LocalDateTime valeur) {
        return valeur == null ? "—" : valeur.format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"));
    }

    private static String concatener(String precedent, String ajout) {
        return precedent == null || precedent.isBlank() ? ajout : precedent + " · " + ajout;
    }

    private HBox ligneAbonnement(Abonnement abonnement) {
        HBox ligne = new HBox(12);
        ligne.setAlignment(Pos.CENTER_LEFT);
        ligne.getStyleClass().add("ligne-liste");

        VBox infos = new VBox(2);
        infos.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(infos, Priority.ALWAYS);
        Label formule = new Label(joliType(abonnement.getType()));
        formule.getStyleClass().add("ligne-liste__titre");
        String periode = abonnement.getDateDebut() == null || abonnement.getDateFin() == null
                ? "Période non précisée"
                : abonnement.getDateDebut().format(FORMAT_LONG) + " – "
                + abonnement.getDateFin().format(FORMAT_LONG);
        Label dates = new Label(periode);
        dates.getStyleClass().add("ligne-liste__meta");
        infos.getChildren().addAll(formule, dates);

        Label montant = new Label(formaterMontant(abonnement.getPrix()));
        montant.getStyleClass().add("ligne-liste__heure");
        BadgeStatut statut = new BadgeStatut(abonnement.getStatut());
        ligne.getChildren().addAll(infos, montant, statut);
        return ligne;
    }

    private VBox etatVide(String texte, String icone) {
        VBox zone = new VBox(6);
        zone.setAlignment(Pos.CENTER);
        zone.getStyleClass().add("etat");
        FontIcon glyphe = new FontIcon(icone);
        glyphe.getStyleClass().add("etat__icone");
        Label libelle = new Label(texte);
        libelle.getStyleClass().add("etat__texte");
        zone.getChildren().addAll(glyphe, libelle);
        return zone;
    }

    private String joliType(String brut) {
        if (brut == null || brut.isBlank()) {
            return "—";
        }
        String minuscules = brut.toLowerCase(Locale.ROOT).replace('_', ' ');
        return Character.toUpperCase(minuscules.charAt(0)) + minuscules.substring(1);
    }

    private static String tonStatut(String statut) {
        String code = statut == null ? "" : statut.toUpperCase(Locale.ROOT);
        return switch (code) {
            case "ACTIF", "ACTIVE" -> "badge--succes";
            case "SUSPENDU", "SUSPENDED" -> "badge--alerte";
            case "EXPIRE", "EXPIRED", "ARCHIVE" -> "badge--erreur";
            default -> "badge--neutre";
        };
    }

    private String formaterMontant(double montant) {
        return String.format("%,.0f", montant).replace(',', ' ') + " FCFA";
    }

    private static String valeurOuTiret(String valeur) {
        return valeur == null || valeur.isBlank() ? "—" : valeur;
    }

}
