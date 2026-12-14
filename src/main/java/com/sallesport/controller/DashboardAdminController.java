package com.sallesport.controller;

import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.kordamp.ikonli.javafx.FontIcon;

import com.sallesport.model.DashboardData;
import com.sallesport.security.SessionManager;
import com.sallesport.service.DashboardService;
import com.sallesport.shell.ShellController;
import com.sallesport.shell.VueGymFit;
import com.sallesport.shared.enums.Role;
import com.sallesport.ui.data.Avatar;
import com.sallesport.ui.data.BadgeStatut;
import com.sallesport.ui.data.LogoGymFit;
import com.sallesport.ui.format.Formats;

import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.FXCollections;
import javafx.concurrent.Task;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.chart.AreaChart;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.PieChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.Tooltip;
import javafx.scene.effect.ColorAdjust;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

/**
 * Tableau de bord de l'espace administrateur.
 *
 * <p>L'écran ne lit aucune liste métier : il affiche la photographie
 * assemblée par {@link DashboardService}. Le chargement se fait dans un
 * {@link Task} pour ne jamais bloquer le fil JavaFX, puis il est rejoué
 * toutes les 60 secondes. En cas d'échec, les dernières valeurs restent à
 * l'écran et le pied de page signale « Mise à jour impossible ».</p>
 */
public class DashboardAdminController implements VueGymFit {

    private static final int SEUIL_QUATRE_COLONNES = 1100;
    private static final int SEUIL_DEUX_COLONNES = 700;
    private static final int SEUIL_GRAPHIQUES_EMPILES = 900;
    private static final double LARGEUR_MIN_QUATRE_CARTES = 952;
    private static final double LARGEUR_PAR_DEFAUT = 1280;

    private static final DateTimeFormatter FORMAT_MOIS =
            DateTimeFormatter.ofPattern("MMM", Locale.FRENCH);
    private static final DateTimeFormatter FORMAT_JOUR_ENTIER =
            DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.FRENCH);
    private static final DateTimeFormatter FORMAT_JOUR_COURT =
            DateTimeFormatter.ofPattern("EEE", Locale.FRENCH);
    private static final DateTimeFormatter FORMAT_HEURE =
            DateTimeFormatter.ofPattern("HH:mm", Locale.FRENCH);
    private static final DateTimeFormatter FORMAT_JOUR =
            DateTimeFormatter.ofPattern("dd/MM", Locale.FRENCH);

    private static final String TEXTE_ERREUR = "tableau-bord__pied-texte--erreur";
    private static final int ALERTE_JOURS_ABONNEMENT = 7;
    private static final int NB_COULEURS_SERIE = 12;

    @FXML
    private GridPane grilleIndicateurs;
    @FXML
    private GridPane grilleGraphiques;
    @FXML
    private VBox carteEvolution;
    @FXML
    private VBox carteSeances;
    @FXML
    private VBox conteneurSeances;
    @FXML
    private Label dateSeances;
    @FXML
    private Label etatRafraichissement;
    @FXML
    private StackPane marqueLogo;
    @FXML
    private AreaChart<String, Number> graphiqueEvolution;
    @FXML
    private NumberAxis axeYEvolution;
    @FXML
    private GridPane grilleAbonnements;
    @FXML
    private GridPane grillePaiements;
    @FXML
    private PieChart graphiqueAbonnements;
    @FXML
    private VBox legendeAbonnements;
    @FXML
    private Label totalAbonnements;
    @FXML
    private Label resumeAbonnements;
    @FXML
    private VBox listeAbonnementsExpirants;
    @FXML
    private VBox listeNotifications;
    @FXML
    private Label revenusMoisTotal;
    @FXML
    private BarChart<String, Number> graphiqueRevenusMois;
    @FXML
    private VBox legendeRevenusModes;
    @FXML
    private Label resumeRevenusModes;
    @FXML
    private VBox listeDerniersPaiements;
    @FXML
    private TableView<DashboardData.AdherentRecent> tableAdherentsRecents;
    @FXML
    private TableColumn<DashboardData.AdherentRecent, String> colRecentIdentite;
    @FXML
    private TableColumn<DashboardData.AdherentRecent, DashboardData.AdherentRecent> colRecentContact;
    @FXML
    private TableColumn<DashboardData.AdherentRecent, LocalDate> colRecentAbonnement;
    @FXML
    private TableColumn<DashboardData.AdherentRecent, LocalDate> colRecentInscription;
    @FXML
    private TableColumn<DashboardData.AdherentRecent, String> colRecentStatut;
    @FXML
    private Label sousTitreAdherentsRecents;

    private final DashboardService service = new DashboardService();
    private final List<Carte> cartes = new ArrayList<>();

    private ShellController shell;
    private Timeline actualisationAutomatique;
    private Task<DashboardData> tache;
    private int colonnesCourantes = -1;
    private int colonnesSecondairesCourantes = -1;
    private boolean graphiquesEmpiles;
    private boolean ferme;

    private record Carte(HBox racine, CarteIndicateurController controleur) {
    }

    @Override
    public void setShell(ShellController shell) {
        this.shell = shell;
    }

    @FXML
    public void initialize() {
        if (!estAdministrateur()) {
            afficherEtat("Accès réservé à l'administrateur.", true);
            return;
        }
        poserLogo();
        normaliserClassesGraphiques();
        construireCartes();
        configurerColonnesRecents();
        configurerResponsive();
        demarrerActualisation();
        // La coquille pose le shell juste après le chargement du FXML :
        // on attend le tour suivant pour que le premier succès puisse
        // rafraîchir le pied de page.
        Platform.runLater(this::chargerDonnees);
    }

    private static boolean estAdministrateur() {
        try {
            return SessionManager.estConnecte()
                    && SessionManager.getRole() == Role.ADMINISTRATEUR;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private void poserLogo() {
        if (marqueLogo == null) {
            return;
        }
        Image logo = LogoGymFit.image();
        if (logo == null) {
            return;
        }
        ImageView vue = new ImageView(logo);
        vue.setFitHeight(30);
        vue.setPreserveRatio(true);
        vue.setSmooth(true);
        // Le carré de marque est bleu : le logo existant est rendu blanc
        // sans perdre ses contours.
        ColorAdjust blanc = new ColorAdjust();
        blanc.setBrightness(1);
        vue.setEffect(blanc);
        marqueLogo.getChildren().setAll(vue);
    }

    /**
     * Le chargeur FXML ne découpe pas toujours « a, b » en deux classes pour
     * les graphiques. On normalise ici pour que les feuilles du tableau de
     * bord s'appliquent réellement (courbe bleue, barres et camembert bleus).
     */
    private void normaliserClassesGraphiques() {
        normaliserClasses(graphiqueEvolution, "graphique", "tableau-bord__area");
        normaliserClasses(graphiqueRevenusMois, "graphique", "tableau-bord__bar");
        normaliserClasses(graphiqueAbonnements, "graphique", "tableau-bord__pie");
    }

    private static void normaliserClasses(Node noeud, String... classes) {
        if (noeud == null) {
            return;
        }
        noeud.getStyleClass().removeIf(classe -> classe.contains(","));
        for (String classe : classes) {
            if (!noeud.getStyleClass().contains(classe)) {
                noeud.getStyleClass().add(classe);
            }
        }
    }

    private void construireCartes() {
        if (grilleIndicateurs == null) {
            return;
        }
        cartes.clear();
        cartes.add(creerCarte("Adhérents inscrits", "fa-users", "info"));
        cartes.add(creerCarte("Séances aujourd'hui", "fa-calendar", "succes"));
        cartes.add(creerCarte("Coachs", "fa-user-md", "alerte"));
        cartes.add(creerCarte("Revenus du mois", "fa-money", "dore"));

        for (Carte carte : cartes) {
            carte.racine().setMaxWidth(Double.MAX_VALUE);
            GridPane.setFillWidth(carte.racine(), true);
        }
        disposerCartes(4);
    }

    private Carte creerCarte(String libelle, String icone, String ton) {
        FXMLLoader loader = new FXMLLoader(
                getClass().getResource("/fxml/carte-indicateur.fxml"));
        try {
            HBox racine = loader.load();
            CarteIndicateurController controleur = loader.getController();
            controleur.configurer(libelle, icone, ton);
            return new Carte(racine, controleur);
        } catch (IOException e) {
            throw new IllegalStateException(
                    "Impossible de charger la carte d'indicateur.", e);
        }
    }

    private void configurerResponsive() {
        if (grilleIndicateurs == null) {
            return;
        }
        grilleIndicateurs.sceneProperty().addListener((obs, avant, scene) -> {
            if (scene != null) {
                scene.widthProperty().addListener(
                        (o, ancienne, largeur) -> appliquerLargeur(largeur.doubleValue()));
                appliquerLargeur(scene.getWidth());
            }
        });
        if (grilleIndicateurs.getScene() != null) {
            grilleIndicateurs.getScene().widthProperty().addListener(
                    (o, ancienne, largeur) -> appliquerLargeur(largeur.doubleValue()));
            appliquerLargeur(grilleIndicateurs.getScene().getWidth());
        }
        // La largeur de la grille n'est connue qu'après la première passe de
        // mise en page : on réévalue alors le nombre de colonnes.
        grilleIndicateurs.widthProperty().addListener((o, ancienne, largeur) -> {
            if (grilleIndicateurs.getScene() != null && largeur.doubleValue() > 0) {
                appliquerLargeur(grilleIndicateurs.getScene().getWidth());
            }
        });
    }

    /** Reflue les cartes selon la largeur réelle de la fenêtre. */
    private void appliquerLargeur(double largeur) {
        double l = largeur <= 0 ? LARGEUR_PAR_DEFAUT : largeur;
        int colonnes = l < SEUIL_DEUX_COLONNES ? 1
                : l < SEUIL_QUATRE_COLONNES ? 2 : 4;
        // Quatre cartes ne tiennent que si la grille dispose réellement de la
        // largeur nécessaire (barre latérale déduite) : sinon on passe à deux
        // colonnes plutôt que de laisser la carte des revenus déborder.
        if (colonnes == 4 && grilleIndicateurs.getWidth() > 0
                && grilleIndicateurs.getWidth() < LARGEUR_MIN_QUATRE_CARTES) {
            colonnes = 2;
        }
        if (colonnes != colonnesCourantes) {
            disposerCartes(colonnes);
            colonnesCourantes = colonnes;
        }
        boolean empiles = l < SEUIL_GRAPHIQUES_EMPILES;
        if (empiles != graphiquesEmpiles) {
            disposerGraphiques(empiles);
            graphiquesEmpiles = empiles;
        }
        int colonnesSecondaires = l < SEUIL_DEUX_COLONNES ? 1
                : l < SEUIL_QUATRE_COLONNES ? 2 : 3;
        if (colonnesSecondaires != colonnesSecondairesCourantes) {
            disposerGrilleSecondaire(grilleAbonnements, colonnesSecondaires);
            disposerGrilleSecondaire(grillePaiements, colonnesSecondaires);
            colonnesSecondairesCourantes = colonnesSecondaires;
        }
    }

    private void disposerGrilleSecondaire(GridPane grille, int colonnes) {
        if (grille == null || grille.getChildren().isEmpty()) {
            return;
        }
        List<Node> cartesGrille = new ArrayList<>(grille.getChildren());
        grille.getChildren().clear();
        grille.getColumnConstraints().clear();
        grille.getRowConstraints().clear();

        for (int i = 0; i < colonnes; i++) {
            ColumnConstraints contrainte = new ColumnConstraints();
            contrainte.setPercentWidth(100.0 / colonnes);
            contrainte.setHgrow(Priority.ALWAYS);
            contrainte.setFillWidth(true);
            grille.getColumnConstraints().add(contrainte);
        }
        for (int i = 0; i < cartesGrille.size(); i++) {
            Node carte = cartesGrille.get(i);
            GridPane.setColumnIndex(carte, i % colonnes);
            GridPane.setRowIndex(carte, i / colonnes);
            grille.getChildren().add(carte);
        }
    }

    private void disposerCartes(int colonnes) {
        if (grilleIndicateurs == null) {
            return;
        }
        grilleIndicateurs.getChildren().clear();
        grilleIndicateurs.getColumnConstraints().clear();
        grilleIndicateurs.getRowConstraints().clear();

        for (int i = 0; i < colonnes; i++) {
            ColumnConstraints contrainte = new ColumnConstraints();
            contrainte.setPercentWidth(100.0 / colonnes);
            contrainte.setHgrow(Priority.ALWAYS);
            contrainte.setFillWidth(true);
            grilleIndicateurs.getColumnConstraints().add(contrainte);
        }

        for (int i = 0; i < cartes.size(); i++) {
            HBox racine = cartes.get(i).racine();
            GridPane.setColumnIndex(racine, i % colonnes);
            GridPane.setRowIndex(racine, i / colonnes);
            grilleIndicateurs.getChildren().add(racine);
        }
    }

    private void disposerGraphiques(boolean empiles) {
        if (grilleGraphiques == null || carteEvolution == null || carteSeances == null) {
            return;
        }
        grilleGraphiques.getColumnConstraints().clear();
        grilleGraphiques.getRowConstraints().clear();

        if (empiles) {
            ColumnConstraints pleine = new ColumnConstraints();
            pleine.setPercentWidth(100);
            pleine.setHgrow(Priority.ALWAYS);
            pleine.setFillWidth(true);
            grilleGraphiques.getColumnConstraints().add(pleine);

            GridPane.setColumnIndex(carteEvolution, 0);
            GridPane.setRowIndex(carteEvolution, 0);
            GridPane.setColumnIndex(carteSeances, 0);
            GridPane.setRowIndex(carteSeances, 1);
            VBox.setVgrow(carteSeances, Priority.ALWAYS);
        } else {
            ColumnConstraints gauche = new ColumnConstraints();
            gauche.setPercentWidth(58);
            gauche.setHgrow(Priority.ALWAYS);
            gauche.setFillWidth(true);
            ColumnConstraints droite = new ColumnConstraints();
            droite.setPercentWidth(42);
            droite.setHgrow(Priority.ALWAYS);
            droite.setFillWidth(true);
            grilleGraphiques.getColumnConstraints().addAll(gauche, droite);

            GridPane.setColumnIndex(carteEvolution, 0);
            GridPane.setRowIndex(carteEvolution, 0);
            GridPane.setColumnIndex(carteSeances, 1);
            GridPane.setRowIndex(carteSeances, 0);
            VBox.setVgrow(carteSeances, Priority.SOMETIMES);
        }
    }

    private void demarrerActualisation() {
        actualisationAutomatique = new Timeline(
                new KeyFrame(Duration.seconds(60), e -> chargerDonnees()));
        actualisationAutomatique.setCycleCount(Timeline.INDEFINITE);
        actualisationAutomatique.play();
    }

    /** Charge toutes les données hors du fil JavaFX. */
    private void chargerDonnees() {
        if (ferme || (tache != null && tache.isRunning())) {
            return;
        }
        afficherEtat("Mise à jour en cours…", false);

        Task<DashboardData> nouvelle = new Task<>() {
            @Override
            protected DashboardData call() {
                return service.charger();
            }
        };
        tache = nouvelle;

        nouvelle.setOnSucceeded(e -> {
            DashboardData donnees = nouvelle.getValue();
            if (donnees != null) {
                appliquer(donnees);
            }
            afficherEtat("Actualisation automatique toutes les 60 secondes", false);
            if (shell != null) {
                shell.rafraichirPiedDePage();
            }
        });
        nouvelle.setOnFailed(e -> {
            Throwable erreur = nouvelle.getException();
            System.err.println("Tableau de bord : mise à jour impossible"
                    + (erreur == null ? "" : " (" + erreur.getMessage() + ")"));
            afficherEtat("Mise à jour impossible", true);
            if (shell != null) {
                shell.signalerMiseAJourImpossible();
            }
        });

        Thread fil = new Thread(nouvelle, "dashboard-admin-refresh");
        fil.setDaemon(true);
        fil.start();
    }

    private void appliquer(DashboardData donnees) {
        afficherAdherents(donnees);
        afficherSeancesIndicateur(donnees);
        afficherCoachs(donnees);
        afficherRevenus(donnees);
        remplirGraphique(donnees.evolutionAdherents());
        afficherListeSeances(donnees);
        afficherRepartitionAbonnements(donnees);
        afficherRenouvellements(donnees);
        afficherNotifications(donnees);
        afficherRevenusSemaine(donnees);
        afficherModesPaiement(donnees);
        afficherDerniersPaiements(donnees);
        afficherDerniersAdherents(donnees);
    }

    private void afficherAdherents(DashboardData donnees) {
        Carte carte = carte(0);
        if (carte == null) {
            return;
        }
        carte.controleur().afficherValeur(Formats.nombre(donnees.adherents()));
        carte.controleur().afficherVariation(DashboardService.variation(
                donnees.inscriptionsMois(), donnees.inscriptionsMoisPrecedent()));
        carte.controleur().poserMiniCourbe(donnees.serieAdherents());
    }

    private void afficherSeancesIndicateur(DashboardData donnees) {
        Carte carte = carte(1);
        if (carte == null) {
            return;
        }
        carte.controleur().afficherValeur(
                String.valueOf(donnees.seancesAujourdHui()));
        carte.controleur().afficherMeta(
                texteProchaineSeance(donnees.prochaineSeance()));
        carte.controleur().poserMiniCourbe(donnees.serieSeances());
    }

    private void afficherCoachs(DashboardData donnees) {
        Carte carte = carte(2);
        if (carte == null) {
            return;
        }
        carte.controleur().afficherValeur(String.valueOf(donnees.coachsTotal()));
        int disponibles = donnees.coachsDisponibles();
        String texte = disponibles + (disponibles > 1 ? " disponibles" : " disponible")
                + " sur " + donnees.coachsTotal();
        carte.controleur().afficherMeta(texte);
        carte.controleur().poserMiniCourbe(donnees.serieCoachs());
    }

    private void afficherRevenus(DashboardData donnees) {
        Carte carte = carte(3);
        if (carte == null) {
            return;
        }
        carte.controleur().afficherRevenus(donnees.revenusMois());
        carte.controleur().afficherVariation(DashboardService.variationMonetaire(
                donnees.revenusMois(), donnees.revenusMoisPrecedent()));
        carte.controleur().poserMiniCourbe(donnees.serieRevenus());
    }

    // ------------------------------------------------------------------
    // Cartes secondaires restaurées dans le nouveau design bleu et blanc.
    // ------------------------------------------------------------------

    private void afficherRepartitionAbonnements(DashboardData donnees) {
        if (graphiqueAbonnements != null) {
            List<PieChart.Data> parts = new ArrayList<>();
            for (DashboardData.RepartitionAbonnement ligne : donnees.repartitionAbonnements()) {
                parts.add(new PieChart.Data(
                        joliType(ligne.type()), Math.max(0, ligne.nombre())));
            }
            graphiqueAbonnements.setData(FXCollections.observableArrayList(parts));
        }

        if (totalAbonnements != null) {
            totalAbonnements.setText(String.valueOf(donnees.abonnements().total()));
        }
        if (resumeAbonnements != null) {
            resumeAbonnements.setText(
                    DashboardService.resumeAbonnements(donnees.abonnements()));
        }
        if (legendeAbonnements == null) {
            return;
        }

        legendeAbonnements.getChildren().clear();
        int total = donnees.abonnements().total();
        if (total == 0) {
            legendeAbonnements.getChildren().add(
                    etatVideSimple("Aucun abonnement", "fa-id-card"));
            return;
        }

        int index = 0;
        for (DashboardData.RepartitionAbonnement ligne : donnees.repartitionAbonnements()) {
            int part = total > 0
                    ? (int) Math.round(ligne.nombre() * 100.0 / total) : 0;
            legendeAbonnements.getChildren().add(ligneLegende(
                    index, joliType(ligne.type()),
                    ligne.nombre() + " · " + part + " %"));
            index++;
        }
    }

    private void afficherRenouvellements(DashboardData donnees) {
        if (listeAbonnementsExpirants == null) {
            return;
        }
        listeAbonnementsExpirants.getChildren().clear();
        if (donnees.abonnementsExpirants().isEmpty()) {
            listeAbonnementsExpirants.getChildren().add(
                    etatVideSimple("Aucun renouvellement proche", "fa-check-circle"));
            return;
        }

        for (DashboardData.RenouvellementAbonnement renouvellement
                : donnees.abonnementsExpirants()) {
            int jours = renouvellement.joursRestants();

            HBox ligne = new HBox(10);
            ligne.setAlignment(Pos.CENTER_LEFT);
            ligne.getStyleClass().add("ligne-liste");
            ligne.setFocusTraversable(true);
            ligne.setOnMouseClicked(e -> ouvrir("abonnements"));
            ligne.setOnKeyPressed(e -> {
                if (e.getCode() == javafx.scene.input.KeyCode.ENTER) {
                    ouvrir("abonnements");
                }
            });

            VBox infos = new VBox(2);
            infos.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(infos, Priority.ALWAYS);
            Label nom = new Label(renouvellement.nomComplet());
            nom.getStyleClass().add("ligne-liste__titre");
            Label detail = new Label(joliType(renouvellement.type())
                    + " · échéance " + (renouvellement.dateFin() == null
                            ? "—" : renouvellement.dateFin().format(FORMAT_JOUR)));
            detail.getStyleClass().add("ligne-liste__meta");
            infos.getChildren().addAll(nom, detail);

            String texte = jours < 0 ? "Expiré"
                    : jours == 0 ? "Aujourd'hui"
                            : jours + (jours > 1 ? " jours" : " jour");
            Label badge = new Label(texte);
            badge.getStyleClass().setAll("badge",
                    jours <= 3 ? "badge--erreur" : "badge--alerte");
            ligne.setAccessibleText(nom.getText() + ", " + detail.getText()
                    + ", " + texte);

            ligne.getChildren().addAll(infos, badge);
            listeAbonnementsExpirants.getChildren().add(ligne);
        }
    }

    private void afficherNotifications(DashboardData donnees) {
        if (listeNotifications == null) {
            return;
        }
        listeNotifications.getChildren().clear();
        if (donnees.notifications().isEmpty()) {
            listeNotifications.getChildren().add(
                    etatVideSimple("Rien à signaler", "fa-bell"));
            return;
        }
        for (DashboardData.NotificationDashboard notification : donnees.notifications()) {
            listeNotifications.getChildren().add(ligneNotification(notification));
        }
    }

    private void afficherRevenusSemaine(DashboardData donnees) {
        if (revenusMoisTotal != null) {
            revenusMoisTotal.setText(Formats.montant(donnees.revenusMois()));
        }
        if (graphiqueRevenusMois == null) {
            return;
        }
        XYChart.Series<String, Number> serie = new XYChart.Series<>();
        List<Double> valeurs = donnees.serieRevenus();
        for (int i = 0; i < valeurs.size(); i++) {
            double montant = valeurs.get(i) == null ? 0 : valeurs.get(i);
            String etiquette = "S" + (i + 1);
            XYChart.Data<String, Number> point = new XYChart.Data<>(etiquette, montant);
            serie.getData().add(point);
            point.nodeProperty().addListener((obs, avant, noeud) -> {
                if (noeud != null) {
                    Tooltip.install(noeud, new Tooltip(
                            etiquette + " : " + Formats.montant(montant)));
                }
            });
        }
        graphiqueRevenusMois.getData().setAll(serie);
    }

    private void afficherModesPaiement(DashboardData donnees) {
        if (legendeRevenusModes == null) {
            return;
        }
        legendeRevenusModes.getChildren().clear();

        List<DashboardData.RevenuParMode> modes = donnees.revenusParMode();
        if (modes.isEmpty()) {
            legendeRevenusModes.getChildren().add(
                    etatVideSimple("Aucun revenu encaissé", "fa-credit-card"));
            if (resumeRevenusModes != null) {
                resumeRevenusModes.setText("—");
            }
            return;
        }

        double total = 0;
        long reglements = 0;
        for (DashboardData.RevenuParMode mode : modes) {
            total += mode.montant();
            reglements += mode.nombre();
        }

        int index = 0;
        for (DashboardData.RevenuParMode mode : modes) {
            int part = total > 0 ? (int) Math.round(mode.montant() * 100.0 / total) : 0;
            legendeRevenusModes.getChildren().add(ligneLegende(
                    index, modeLisible(mode.mode()),
                    mode.nombre() + " · " + part + " %"));
            index++;
        }

        if (resumeRevenusModes != null) {
            resumeRevenusModes.setText(Formats.montant(total)
                    + " · " + reglements
                    + (reglements > 1 ? " règlements" : " règlement")
                    + " · " + modes.size()
                    + (modes.size() > 1 ? " modes de paiement" : " mode de paiement"));
        }
    }

    private void afficherDerniersPaiements(DashboardData donnees) {
        if (listeDerniersPaiements == null) {
            return;
        }
        listeDerniersPaiements.getChildren().clear();
        if (donnees.derniersPaiements().isEmpty()) {
            listeDerniersPaiements.getChildren().add(
                    etatVideSimple("Aucun règlement enregistré", "fa-money"));
            return;
        }
        for (DashboardData.PaiementRecent paiement : donnees.derniersPaiements()) {
            listeDerniersPaiements.getChildren().add(lignePaiement(paiement));
        }
    }

    private void afficherDerniersAdherents(DashboardData donnees) {
        if (tableAdherentsRecents == null) {
            return;
        }
        tableAdherentsRecents.setItems(
                FXCollections.observableArrayList(donnees.derniersAdherents()));
        if (sousTitreAdherentsRecents != null) {
            int nombre = donnees.derniersAdherents().size();
            sousTitreAdherentsRecents.setText(nombre == 0
                    ? "Aucun adhérent enregistré"
                    : nombre + (nombre > 1
                            ? " derniers adhérents" : " dernier adhérent"));
        }
    }

    private HBox ligneLegende(int index, String libelle, String valeurTexte) {
        HBox ligne = new HBox(8);
        ligne.setAlignment(Pos.CENTER_LEFT);

        Region pastille = new Region();
        pastille.getStyleClass().addAll("pastille",
                "pastille--serie-" + (index % NB_COULEURS_SERIE));

        Label libelleLabel = new Label(libelle);
        libelleLabel.getStyleClass().add("t-legende");
        libelleLabel.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(libelleLabel, Priority.ALWAYS);

        Label valeur = new Label(valeurTexte);
        valeur.getStyleClass().addAll("t-legende", "t-secondaire");
        valeur.setMinWidth(72);
        valeur.setAlignment(Pos.CENTER_RIGHT);

        ligne.getChildren().addAll(pastille, libelleLabel, valeur);
        return ligne;
    }

    private HBox ligneNotification(DashboardData.NotificationDashboard notification) {
        HBox ligne = new HBox(10);
        ligne.setAlignment(Pos.CENTER_LEFT);
        ligne.getStyleClass().add("ligne-liste");

        StackPane pave = new StackPane();
        pave.getStyleClass().addAll("ligne-liste__pave",
                "ligne-liste__pave--" + notification.ton());
        FontIcon glyphe = new FontIcon(notification.icone());
        glyphe.getStyleClass().addAll("ligne-liste__glyphe",
                "ligne-liste__glyphe--" + notification.ton());
        pave.getChildren().add(glyphe);

        VBox infos = new VBox(2);
        infos.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(infos, Priority.ALWAYS);
        Label titre = new Label(notification.titre());
        titre.setWrapText(true);
        titre.getStyleClass().add("ligne-liste__titre");
        infos.getChildren().add(titre);

        if (notification.detail() != null && !notification.detail().isBlank()) {
            Label detail = new Label(notification.detail());
            detail.getStyleClass().add("ligne-liste__meta");
            infos.getChildren().add(detail);
        }

        ligne.getChildren().addAll(pave, infos);
        return ligne;
    }

    private HBox lignePaiement(DashboardData.PaiementRecent paiement) {
        HBox ligne = new HBox(10);
        ligne.setAlignment(Pos.CENTER_LEFT);
        ligne.getStyleClass().add("ligne-liste");

        StackPane pave = new StackPane();
        pave.getStyleClass().addAll("ligne-liste__pave", "ligne-liste__pave--succes");
        FontIcon glyphe = new FontIcon("fa-money");
        glyphe.getStyleClass().addAll("ligne-liste__glyphe", "ligne-liste__glyphe--succes");
        pave.getChildren().add(glyphe);

        VBox infos = new VBox(2);
        infos.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(infos, Priority.ALWAYS);
        Label nom = new Label(paiement.nomComplet().isBlank()
                ? "Adhérent inconnu" : paiement.nomComplet());
        nom.getStyleClass().add("ligne-liste__titre");
        String meta = modeLisible(paiement.mode());
        if (paiement.date() != null) {
            meta += " · " + paiement.date().format(FORMAT_JOUR);
        }
        Label metaLabel = new Label(meta);
        metaLabel.getStyleClass().add("ligne-liste__meta");
        infos.getChildren().addAll(nom, metaLabel);

        VBox droite = new VBox(2);
        droite.setAlignment(Pos.CENTER_RIGHT);
        Label montant = new Label(Formats.montant(paiement.montant()));
        montant.getStyleClass().add("montant");
        droite.getChildren().add(montant);
        if (paiement.statut() != null && !paiement.statut().isBlank()) {
            droite.getChildren().add(new BadgeStatut(paiement.statut()));
        }

        ligne.getChildren().addAll(pave, infos, droite);
        ligne.setAccessibleText(nom.getText() + ", " + metaLabel.getText()
                + ", " + Formats.montant(paiement.montant()));
        return ligne;
    }

    private VBox etatVideSimple(String texte, String icone) {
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

    private void configurerColonnesRecents() {
        if (colRecentIdentite == null || tableAdherentsRecents == null) {
            return;
        }

        colRecentIdentite.setCellValueFactory(
                c -> new ReadOnlyObjectWrapper<>(c.getValue().nomComplet()));
        colRecentIdentite.setCellFactory(c -> celluleRecente(l -> {
            Label nom = new Label(l.nomComplet());
            nom.getStyleClass().add("cellule-identite__nom");
            Label numero = new Label(l.numeroMembre());
            numero.getStyleClass().add("cellule-identite__meta");
            VBox textes = new VBox(2, nom, numero);
            textes.setMinWidth(0);
            textes.setAlignment(Pos.CENTER_LEFT);
            HBox identite = new HBox(
                    new Avatar(l.nomComplet(), Avatar.Taille.NORMAL, l.photo()), textes);
            identite.getStyleClass().add("cellule-identite");
            return identite;
        }));

        colRecentContact.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue()));
        colRecentContact.setCellFactory(c -> celluleRecente(l -> deuxLignes(
                vide(l.telephone()) ? "Aucun téléphone" : l.telephone(),
                vide(l.email()) ? "Aucun e-mail" : l.email(), null)));

        colRecentAbonnement.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(
                c.getValue().dateFinAbonnement()));
        colRecentAbonnement.setComparator(Comparator.nullsLast(Comparator.naturalOrder()));
        colRecentAbonnement.setCellFactory(c -> celluleRecente(l -> {
            if (vide(l.typeAbonnement()) && l.dateFinAbonnement() == null) {
                return deuxLignes("Aucun abonnement", "À proposer à l'accueil", null);
            }
            LocalDate fin = l.dateFinAbonnement();
            long jours = fin == null ? Long.MAX_VALUE
                    : ChronoUnit.DAYS.between(LocalDate.now(), fin);
            String ton = jours < 0 ? "erreur"
                    : jours <= ALERTE_JOURS_ABONNEMENT ? "alerte" : null;
            return deuxLignes(joliType(l.typeAbonnement()),
                    Formats.echeance(fin, LocalDate.now()), ton);
        }));

        colRecentInscription.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(
                c.getValue().dateInscription()));
        colRecentInscription.setComparator(Comparator.nullsLast(Comparator.naturalOrder()));
        colRecentInscription.setCellFactory(c -> new TableCell<>() {
            @Override
            protected void updateItem(LocalDate date, boolean vide) {
                super.updateItem(date, vide);
                setText(vide ? null : Formats.date(date));
            }
        });

        colRecentStatut.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(
                c.getValue().statutCompte()));
        colRecentStatut.setCellFactory(c -> celluleRecente(
                l -> new BadgeStatut(l.statutCompte())));
    }

    private <T> TableCell<DashboardData.AdherentRecent, T> celluleRecente(
            Function<DashboardData.AdherentRecent, Node> rendu) {
        return new TableCell<>() {
            @Override
            protected void updateItem(T valeur, boolean vide) {
                super.updateItem(valeur, vide);
                setText(null);
                DashboardData.AdherentRecent ligne =
                        vide || getTableRow() == null ? null : getTableRow().getItem();
                setGraphic(ligne == null ? null : rendu.apply(ligne));
            }
        };
    }

    private static VBox deuxLignes(String valeur, String precision, String ton) {
        Label haut = new Label(valeur);
        haut.getStyleClass().add("cellule-double__valeur");
        Label bas = new Label(precision);
        bas.getStyleClass().add("cellule-double__precision");
        if (ton != null) {
            bas.getStyleClass().add("cellule-double__precision--" + ton);
        }
        VBox bloc = new VBox(haut, bas);
        bloc.getStyleClass().add("cellule-double");
        bloc.setMinWidth(0);
        return bloc;
    }

    private static String modeLisible(String code) {
        String libelle = Formats.modePaiement(code);
        return libelle.isBlank() ? Formats.VIDE : libelle;
    }

    private static String joliType(String brut) {
        return brut == null || brut.isBlank() ? "—" : Formats.capitaliser(brut);
    }

    private Carte carte(int index) {
        return index >= 0 && index < cartes.size() ? cartes.get(index) : null;
    }

    private void remplirGraphique(List<DashboardData.PointMois> points) {
        if (graphiqueEvolution == null) {
            return;
        }
        XYChart.Series<String, Number> serie = new XYChart.Series<>();
        int maximum = 0;
        for (DashboardData.PointMois point : points) {
            String etiquette = point.mois().atDay(1).format(FORMAT_MOIS);
            XYChart.Data<String, Number> donnee =
                    new XYChart.Data<>(etiquette, point.adherents());
            serie.getData().add(donnee);
            maximum = Math.max(maximum, point.adherents());
            donnee.nodeProperty().addListener((obs, avant, noeud) -> {
                if (noeud != null) {
                    Tooltip.install(noeud, new Tooltip(
                            etiquette + " : " + point.adherents() + " adhérents"));
                }
            });
        }
        graphiqueEvolution.getData().setAll(serie);

        if (axeYEvolution != null) {
            int borne = DashboardService.borneMaxAxeY(maximum);
            axeYEvolution.setLowerBound(0);
            axeYEvolution.setUpperBound(borne);
            axeYEvolution.setTickUnit(pasAxeY(borne));
            axeYEvolution.setMinorTickCount(0);
            axeYEvolution.setForceZeroInRange(true);
        }
    }

    /** Pas entier de l'axe : 5 pour les petits effectifs, puis multiple de 5. */
    private static int pasAxeY(int borne) {
        if (borne <= 25) {
            return 5;
        }
        int pas = (int) Math.ceil(borne / 20.0);
        return Math.max(5, ((pas + 4) / 5) * 5);
    }

    private void afficherListeSeances(DashboardData donnees) {
        if (conteneurSeances == null) {
            return;
        }
        conteneurSeances.getChildren().clear();
        if (dateSeances != null) {
            dateSeances.setText(majuscule(donnees.jour().format(FORMAT_JOUR_ENTIER)));
        }

        if (donnees.seancesJour().isEmpty()) {
            conteneurSeances.getChildren().add(etatVide(donnees.prochaineSeance()));
            return;
        }
        for (DashboardData.SeanceJour seance : donnees.seancesJour()) {
            conteneurSeances.getChildren().add(ligneSeance(seance));
        }
    }

    private HBox ligneSeance(DashboardData.SeanceJour seance) {
        HBox ligne = new HBox(10);
        ligne.setAlignment(Pos.CENTER_LEFT);
        ligne.getStyleClass().add("ligne-seance");

        Label heure = new Label(seance.heureDebut() == null
                ? "--:--" : seance.heureDebut().format(FORMAT_HEURE));
        heure.setMinWidth(44);
        heure.getStyleClass().add("ligne-seance__heure");

        VBox infos = new VBox(1);
        infos.setMinWidth(0);
        infos.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(infos, Priority.ALWAYS);

        Label nom = new Label(vide(seance.nom()) ? "Séance" : seance.nom());
        nom.setMaxWidth(Double.MAX_VALUE);
        nom.getStyleClass().add("ligne-seance__titre");

        Label coach = new Label(vide(seance.coach())
                ? "Coach non affecté" : seance.coach());
        coach.setMaxWidth(Double.MAX_VALUE);
        coach.getStyleClass().add("ligne-seance__meta");
        infos.getChildren().addAll(nom, coach);

        boolean complete = seance.capacite() > 0
                && seance.inscrits() >= seance.capacite();
        Label remplissage = new Label(seance.inscrits() + "/" + seance.capacite());
        remplissage.getStyleClass().setAll("badge",
                complete ? "badge--primaire" : "badge--neutre");

        ligne.getChildren().addAll(heure, infos, remplissage);
        return ligne;
    }

    private VBox etatVide(DashboardData.ProchaineSeance prochaine) {
        VBox zone = new VBox(8);
        zone.setAlignment(Pos.CENTER);
        zone.setMaxWidth(Double.MAX_VALUE);
        zone.getStyleClass().add("tableau-bord__etat-vide");
        VBox.setVgrow(zone, Priority.ALWAYS);

        StackPane pastille = new StackPane();
        pastille.setMinSize(44, 44);
        pastille.setMaxSize(44, 44);
        pastille.getStyleClass().add("tableau-bord__etat-pastille");
        FontIcon icone = new FontIcon("fa-calendar");
        icone.getStyleClass().add("tableau-bord__etat-icone");
        pastille.getChildren().add(icone);

        Label titre = new Label("Aucune séance aujourd'hui");
        titre.getStyleClass().add("tableau-bord__etat-titre");

        Label detail = new Label(texteDetailProchaine(prochaine));
        detail.setWrapText(true);
        detail.setTextAlignment(javafx.scene.text.TextAlignment.CENTER);
        detail.setMaxWidth(300);
        detail.getStyleClass().add("tableau-bord__etat-texte");

        Button planifier = new Button("Planifier une séance");
        planifier.getStyleClass().addAll("bouton-principal", "btn--icone-avant");
        FontIcon plus = new FontIcon("fa-plus");
        plus.getStyleClass().add("btn__icone");
        planifier.setGraphic(plus);
        planifier.setOnAction(e -> ouvrir("seances"));

        zone.getChildren().addAll(pastille, titre, detail, planifier);
        return zone;
    }

    private static String texteProchaineSeance(DashboardData.ProchaineSeance prochaine) {
        if (prochaine == null) {
            return "Aucune séance planifiée";
        }
        String jour = prochaine.date() == null
                ? "" : prochaine.date().format(FORMAT_JOUR_COURT);
        String heure = prochaine.heure() == null
                ? "" : prochaine.heure().format(FORMAT_HEURE);
        String quand = (jour + " " + heure).trim();
        return quand.isEmpty() ? "Aucune séance planifiée" : "Prochaine : " + quand;
    }

    private static String texteDetailProchaine(DashboardData.ProchaineSeance prochaine) {
        if (prochaine == null) {
            return "Aucune séance planifiée pour le moment.";
        }
        String jour = prochaine.date() == null
                ? "" : majuscule(prochaine.date().format(FORMAT_JOUR_ENTIER));
        String heure = prochaine.heure() == null
                ? "" : prochaine.heure().format(FORMAT_HEURE);
        String quand = (jour + (heure.isEmpty() ? "" : ", " + heure)).trim();
        return quand.isEmpty()
                ? "Aucune séance planifiée pour le moment."
                : "Prochaine séance : " + quand;
    }

    private static String majuscule(String texte) {
        if (texte == null || texte.isBlank()) {
            return texte;
        }
        return Character.toUpperCase(texte.charAt(0)) + texte.substring(1);
    }

    private static boolean vide(String texte) {
        return texte == null || texte.isBlank();
    }

    private void afficherEtat(String texte, boolean erreur) {
        if (etatRafraichissement == null) {
            return;
        }
        etatRafraichissement.setText(texte);
        etatRafraichissement.getStyleClass().remove(TEXTE_ERREUR);
        if (erreur) {
            etatRafraichissement.getStyleClass().add(TEXTE_ERREUR);
        }
    }

    @FXML
    private void onVoirUtilisateurs(ActionEvent event) {
        ouvrir("utilisateurs");
    }

    @FXML
    private void onGererComptes(ActionEvent event) {
        if (shell == null) {
            System.err.println("Navigation impossible : coquille absente.");
            return;
        }
        shell.ouvrirEcran("ajouter-utilisateur", "Nouveau compte");
    }

    @FXML
    private void onOuvrirParametres(ActionEvent event) {
        ouvrir("parametres");
    }

    @FXML
    private void onVoirDetailsAbonnements(ActionEvent event) {
        ouvrir("abonnements");
    }

    @FXML
    private void onVoirToutesNotifications(ActionEvent event) {
        ouvrir("rapports");
    }

    @FXML
    private void onVoirDetailsPaiements(ActionEvent event) {
        ouvrir("paiements");
    }

    @FXML
    private void onVoirTousAdherents(ActionEvent event) {
        ouvrir("membres");
    }

    @FXML
    private void onAjouterMembre(ActionEvent event) {
        if (shell == null) {
            System.err.println("Navigation impossible : coquille absente.");
            return;
        }
        shell.ouvrirEcran("ajouter-membre", "Nouvel adhérent");
    }

    private void ouvrir(String cle) {
        if (shell == null) {
            System.err.println("Navigation impossible : coquille absente.");
            return;
        }
        shell.ouvrir(cle);
    }

    @Override
    public void fermer() {
        ferme = true;
        if (actualisationAutomatique != null) {
            actualisationAutomatique.stop();
            actualisationAutomatique = null;
        }
        if (tache != null && tache.isRunning()) {
            tache.cancel();
        }
    }
}
