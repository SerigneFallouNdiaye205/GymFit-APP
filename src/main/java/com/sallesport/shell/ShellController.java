package com.sallesport.shell;

import java.io.IOException;
import java.net.URL;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.ResourceBundle;

import org.kordamp.ikonli.javafx.FontIcon;

import com.sallesport.dao.MembreDAO;
import com.sallesport.dao.NotificationCompteService;
import com.sallesport.dao.ProfilService;
import com.sallesport.dao.RapportDAO;
import com.sallesport.model.AbonnementExpirant;
import com.sallesport.model.Membre;
import com.sallesport.security.AuthorizationService;
import com.sallesport.security.MemberIdentity;
import com.sallesport.shared.enums.Permission;
import com.sallesport.ui.data.Avatar;
import com.sallesport.ui.data.LogoGymFit;
import com.sallesport.ui.data.PhotoFond;
import com.sallesport.ui.format.Formats;
import com.sallesport.ui.overlay.Dialogue;
import com.sallesport.ui.overlay.Flottant;
import com.sallesport.ui.overlay.PanneauLateral;
import com.sallesport.ui.overlay.Toast;

import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.fxml.Initializable;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Separator;
import javafx.scene.control.Tooltip;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Popup;
import javafx.stage.Stage;
import javafx.stage.Window;
import javafx.util.Duration;

public class ShellController extends BorderPane implements Initializable {

    private record Entree(String groupe, String cle, String libelle, String icone, String ecran) { }

    private static final DateTimeFormatter HEURE = DateTimeFormatter.ofPattern("HH:mm:ss");

    private static final DateTimeFormatter DATE_ENTETE =
            DateTimeFormatter.ofPattern("EEEE d MMMM", java.util.Locale.FRENCH);
    private static final String VERSION = "1.0.0";
    private static final String PREFIXE = "/fxml/";

    private static final double LARGEUR_SIDEBAR = 240;
    private static final double LARGEUR_RAIL = 72;
    private static final Duration REPLI = Duration.millis(240);

    private final List<Entree> entrees = new ArrayList<>();
    private final Deque<Entree> historique = new ArrayDeque<>();
    private final Map<String, Button> boutonsNav = new LinkedHashMap<>();
    private final RapportDAO rapportDAO = new RapportDAO();
    private final NotificationCompteService notificationService = new NotificationCompteService();

    @FXML
    private HBox header;
    @FXML
    private HBox zoneCentrale;
    @FXML
    private VBox sidebar;
    @FXML
    private StackPane contenu;
    @FXML
    private HBox footer;

    private String roleCourant = "MEMBRE";
    private String identifiant = "";
    private String nomAffiche = "";
    private String libelleCourant = "";
    private Entree entreeAffichee;
    private Object controleurCourant;
    private boolean sidebarReduite;

    private PhotoFond fondApplication;

    private Timeline animationRepli;

    private Label titreHeader;
    private HBox filAriane;
    private Label badgeNotif;
    private Button boutonNotif;
    private Button boutonProfil;
    private Button boutonRepli;
    private Button boutonIdentite;
    private Label cellHeure;
    private Label cellEtat;
    private Label enteteHeure;
    private Label enteteJour;
    private List<AbonnementExpirant> alertes = List.of();
    private List<NotificationCompteService.Notification> notificationsCompte = List.of();
    private int generationNotifications;
    private Runnable actionDeconnexion = () -> {
    };

    // ------------------------------------------------------------------ init

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        // Conteneur seul : tout est construit a la reception du contexte
        // (role + identifiant), jamais au chargement du FXML.
        appliquerFondApplication();
    }

    private void appliquerFondApplication() {
        fondApplication = null;
    }

    private void poserContenu(Node vue) {
        Node contenuDefilant = vue;
        if (!(vue instanceof ScrollPane)) {
            ScrollPane defilement = new ScrollPane(vue);
            defilement.setFitToWidth(true);
            defilement.setPannable(true);
            defilement.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
            defilement.getStyleClass().add("defilement-transparent");
            contenuDefilant = defilement;
        }
        if (fondApplication == null) {
            contenu.getChildren().setAll(contenuDefilant);
        } else {
            contenu.getChildren().setAll(fondApplication, contenuDefilant);
        }
    }

    public void setContexte(String role, String identifiant, String nomAffiche) {
        this.roleCourant = normaliser(role);
        this.identifiant = identifiant == null ? "" : identifiant;
        this.nomAffiche = (nomAffiche == null || nomAffiche.isBlank()) ? this.identifiant : nomAffiche;

        construireNavigation();
        construireSidebar();
        construireHeader();
        construireFooter();
        demarrerHorloge();
        ouvrirAccueil();
    }

    private void demarrerHorloge() {
        Timeline horloge = new Timeline(new KeyFrame(Duration.seconds(1), e -> {
            if (enteteHeure != null) {
                enteteHeure.setText(LocalTime.now().format(HEURE));
            }
            if (enteteJour != null && !enteteJour.getText().equals(LocalDate.now().format(DATE_ENTETE))) {
                enteteJour.setText(LocalDate.now().format(DATE_ENTETE));
            }
        }));
        horloge.setCycleCount(Timeline.INDEFINITE);
        horloge.play();
    }

    public void setActionDeconnexion(Runnable action) {
        if (action != null) {
            this.actionDeconnexion = action;
        }
    }

    private static String normaliser(String role) {
        if (role == null) {
            return "MEMBRE";
        }
        String r = role.trim().toUpperCase(Locale.ROOT);
        if (r.equals("ADMIN")) {
            return "ADMINISTRATEUR";
        }
        if (r.equals("RECEPTION")) {
            return "RECEPTIONNISTE";
        }
        return r;
    }

    // ------------------------------------------------------------ navigation

    private void construireNavigation() {
        entrees.clear();
        switch (roleCourant) {
            case "ADMINISTRATEUR" -> {

                ajouter("PILOTAGE", "accueil", "Tableau de bord", "fa-dashboard", "dashboard-admin");
                ajouter("GESTION", "membres", "Adhérents", "fa-users", "gestion-membres");
                ajouter("GESTION", "abonnements", "Abonnements", "fa-id-card", "gestion-abonnements");
                ajouter("GESTION", "seances", "Séances", "fa-calendar", "gestion-seances");
                ajouter("GESTION", "coachs", "Coachs", "fa-user-md", "gestion-coachs");
                ajouter("GESTION", "paiements", "Paiements", "fa-money", "gestion-paiements");
                ajouter("SYSTEME", "parametres", "Paramètres", "fa-cogs", "parametres");
                ajouter("SYSTEME", "utilisateurs", "Comptes", "fa-user-secret", "gestion-utilisateurs");
                ajouter("EXPLOITATION", "programme", "Programme", "fa-list", "Programme");
                ajouter("EXPLOITATION", "rapports", "Rapports", "fa-line-chart", "Rapports");
            }
            case "RECEPTIONNISTE" -> {
                ajouter("PILOTAGE", "accueil", "Tableau de bord", "fa-dashboard", "dashboard-receptionniste");
                ajouter("ACCUEIL", "presences", "Présences", "fa-check-circle", "presences-physiques");
                ajouter("GESTION", "membres", "Adhérents", "fa-users", "gestion-membres");
                ajouter("GESTION", "abonnements", "Abonnements", "fa-id-card", "gestion-abonnements");
                ajouter("GESTION", "seances", "Séances", "fa-calendar", "gestion-seances");
                ajouter("GESTION", "paiements", "Paiements", "fa-money", "gestion-paiements");
            }
            case "COACH" -> {
                ajouter("PILOTAGE", "accueil", "Séance du jour", "fa-calendar-check-o", "dashboard-coach");
                ajouter("EXPLOITATION", "seances", "Mes séances", "fa-calendar", "coach-seances");
                ajouter("EXPLOITATION", "programme", "Programme", "fa-list", "Programme");
                ajouter("SUIVI SPORTIF", "suivi", "Membres et progression", "fa-line-chart", "suivi-coach");
                ajouter("PILOTAGE", "honoraires", "Mes honoraires", "fa-money", "honoraires-coach");
            }
            case "MEMBRE" -> {
                ajouter("MON ESPACE", "accueil", "Accueil", "fa-home", "dashboard-membre");
                ajouter("MON ESPACE", "programme", "Mon programme", "fa-list", "dashboard-membre");
                ajouter("MON ESPACE", "seances", "Mes séances", "fa-calendar", "dashboard-membre");
                ajouter("MON ESPACE", "progression", "Ma progression", "fa-line-chart", "dashboard-membre");
                ajouter("MON ESPACE", "objectifs", "Mes objectifs", "fa-check-circle", "dashboard-membre");
                ajouter("MON ABONNEMENT", "abonnement", "Abonnement", "fa-id-card", "dashboard-membre");
                ajouter("MON ABONNEMENT", "paiements", "Paiements", "fa-money", "dashboard-membre");
                ajouter("AUTRES", "notifications", "Notifications", "fa-bell", "dashboard-membre");
                ajouter("AUTRES", "profil", "Mon profil", "fa-user", "profil");
            }
            default -> ajouter("MON ESPACE", "accueil", "Mon espace", "fa-id-card", "dashboard-membre");
        }
    }

    private void ajouter(String groupe, String cle, String libelle, String icone, String ecran) {
        entrees.add(new Entree(groupe, cle, libelle, icone, ecran));
    }

    public String getEcranAccueil() {
        return entrees.isEmpty() ? "dashboard-membre" : entrees.get(0).ecran();
    }

    public String getEspace() {
        return espace();
    }

    public String getIdentifiant() {
        return identifiant;
    }

    public void ouvrirAccueil() {
        if (!entrees.isEmpty()) {
            historique.clear();
            afficher(entrees.get(0));
        }
    }

    public void ouvrir(String cle) {
        for (Entree e : entrees) {
            if (e.cle().equals(cle)) {
                historique.clear();
                afficher(e);
                return;
            }
        }
        ouvrirAccueil();
    }

    public boolean possede(String cle) {
        return boutonsNav.containsKey(cle);
    }

    public void ouvrirFxml(String nomEcran) {
        if (nomEcran == null || nomEcran.isBlank()) {
            ouvrirAccueil();
            return;
        }
        String nom = nomEcran.endsWith(".fxml")
                ? nomEcran.substring(0, nomEcran.length() - ".fxml".length())
                : nomEcran;
        for (Entree e : entrees) {
            if (e.ecran().equalsIgnoreCase(nom)) {
                if (!autoriseEcran(nom, null)) {
                    signalerAccesRefuse();
                    return;
                }
                historique.clear();
                afficher(e);
                return;
            }
        }
        ouvrirEcran(nom, libelleLisible(nom));
    }

    /** "gestion-membres" -> "Gestion membres" : aucun code brut a l'ecran. */
    private static String libelleLisible(String nomEcran) {
        StringBuilder titre = new StringBuilder();
        for (String mot : nomEcran.split("-")) {
            if (mot.isEmpty()) {
                continue;
            }
            if (titre.length() > 0) {
                titre.append(' ');
            }
            titre.append(titre.length() == 0 ? Character.toUpperCase(mot.charAt(0)) + mot.substring(1) : mot);
        }
        return titre.isEmpty() ? nomEcran : titre.toString();
    }

    public void ouvrirEcran(String ecran, String libelle) {
        ouvrirEcran(ecran, libelle, null);
    }

    public void ouvrirEcran(String ecran, String libelle, Object donnee) {
        if (!autoriseEcran(ecran, donnee)) {
            signalerAccesRefuse();
            return;
        }
        if (donnee == null) {
            donnee = donneeParDefaut(ecran);
        }
        String cleParente = entreeAffichee == null ? "ponctuel" : entreeAffichee.cle();
        if (entreeAffichee != null) {
            historique.push(entreeAffichee);
        }
        afficher(new Entree("", cleParente, libelle, "fa-file-text-o", ecran), donnee);
    }

    private Object donneeParDefaut(String ecran) {
        if ("carte-adherent".equals(ecran) && "MEMBRE".equals(roleCourant)) {
            try {
                String numero = MemberIdentity.numeroMembreCourant();
                return new MembreDAO().rechercherParNumero(numero);
            } catch (Exception e) {
                return null;
            }
        }
        return null;
    }

    private boolean autoriseEcran(String ecran, Object donnee) {
        if (ecran == null) {
            return false;
        }
        return switch (ecran.toLowerCase(Locale.ROOT)) {
            case "gestion-abonnements" ->
                autorise(Permission.SUBSCRIPTION_READ) && autorise(Permission.MEMBER_READ);
            case "ajouter-abonnement" -> {
                com.sallesport.controller.AjouterAbonnementController.Mode mode =
                        donnee instanceof com.sallesport.controller.AjouterAbonnementController.Donnee demande
                                ? demande.mode()
                                : com.sallesport.controller.AjouterAbonnementController.Mode.NOUVEAU;
                yield switch (mode) {
                    case MODIFIER -> autorise(Permission.SUBSCRIPTION_UPDATE);
                    case NOUVEAU, RENOUVELER -> autorise(Permission.SUBSCRIPTION_CREATE);
                };
            }
            case "gestion-paiements" -> autorise(Permission.PAYMENT_READ);
            case "ajouter-paiement" -> autorise(Permission.PAYMENT_CREATE);
            case "gestion-membres" -> autorise(Permission.MEMBER_READ);
            case "carte-adherent" -> autorise(Permission.MEMBER_READ) || "MEMBRE".equals(roleCourant);
            case "presences-physiques" -> autorise(Permission.PRESENCE_READ);
            case "presences-historique" -> autorise(Permission.PRESENCE_READ);
            // Le tableau de bord administrateur expose les revenus de la salle :
            // il reste reserve au seul role administrateur.
            case "dashboard-admin" -> estAdministrateur();
            case "rapports" -> autorise(Permission.REPORT_READ);
            default -> true;
        };
    }

    private static boolean autorise(Permission permission) {
        return AuthorizationService.estAutorise(permission);
    }

    private void signalerAccesRefuse() {
        Toast.erreur(contenu, "Accès refusé : votre rôle ne permet pas d’ouvrir cet écran.");
    }

    public void retour() {
        retour(null);
    }

    public void retour(Object donnee) {
        if (!historique.isEmpty()) {
            afficher(historique.pop(), donnee);
        } else {
            ouvrirAccueil();
        }
    }

    public void afficherPanneau(PanneauLateral panneau) {
        panneau.ouvrir(contenu);
    }

    public void focaliserContenu() {
        contenu.requestFocus();
    }

    public StackPane getZoneContenu() {
        return contenu;
    }

    public void actualiserPhotoProfil(String photo) {
        if (boutonProfil != null && boutonProfil.getGraphic() instanceof HBox contenuProfil) {
            contenuProfil.getChildren().set(0,
                    new Avatar(nomAffiche, Avatar.Taille.NORMAL, photo));
        }
        if (boutonIdentite != null && boutonIdentite.getGraphic() instanceof HBox contenuIdentite) {
            contenuIdentite.getChildren().set(0,
                    new Avatar(nomAffiche, Avatar.Taille.NORMAL, photo));
        }
    }

    private boolean peutQuitterEcran() {
        if (controleurCourant instanceof VueAvecSaisie saisie && saisie.aDesModificationsNonEnregistrees()) {
            return Dialogue.confirmer(contenu, Dialogue.Ton.DANGER,
                    "Quitter sans enregistrer ?",
                    "Les modifications de cet écran n'ont pas été enregistrées. Elles seront perdues.",
                    "Quitter sans enregistrer", "Rester sur la page");
        }
        return true;
    }

    private void afficher(Entree entree) {
        afficher(entree, null);
    }

    private void afficher(Entree entree, Object donnee) {
        if (donnee == null) {
            donnee = donneeParDefaut(entree.ecran());
        }
        // L'écran sortant libère ses ressources (webcam, minuteries) avant
        // que le nouveau FXML ne soit chargé.
        if (controleurCourant instanceof VueGymFit vueSortante) {
            vueSortante.fermer();
        }
        entreeAffichee = entree;
        libelleCourant = entree.libelle();

        RuntimeException erreurDonnees = null;
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource(PREFIXE + entree.ecran() + ".fxml"));
            Parent vue = loader.load();
            controleurCourant = loader.getController();

            if (controleurCourant instanceof VueGymFit vueGymFit) {
                vueGymFit.setNavigationKey(entree.cle());
                vueGymFit.setShell(this);
            }
            // Les donnees viennent souvent de la base : une panne SQL ne doit
            // pas faire passer un FXML valide pour un ecran casse. On charge la
            // vue, puis on signale l'echec par un toast sans masquer l'ecran.
            try {
                if (donnee != null && controleurCourant instanceof VueParametre vueParametre) {
                    vueParametre.setDonnee(donnee);
                }
            } catch (RuntimeException e) {
                erreurDonnees = e;
                journaliserErreurEcran("Donnees non chargees : " + entree.ecran(), e);
            }

            poserContenu(vue);
            marquerActif(entree.cle());
            majEntete();
            majTitreFenetre();
            rafraichirNotifications();
            rafraichirHorloge();
            auditerEcran(roleCourant + "-" + entree.ecran());

            if (erreurDonnees != null) {
                String message = erreurDonnees instanceof com.sallesport.exception.DatabaseException
                        ? "La base de donnees ne repond pas : les donnees de cet ecran sont incompletes."
                        : "Les donnees de cet ecran n'ont pas pu etre chargees.";
                Toast.erreur(contenu, message);
            }
        } catch (Exception e) {
            // Un ecran casse ne doit pas laisser l'utilisateur devant un vide.
            controleurCourant = null;
            poserContenu(etatErreur(entree.libelle()));
            journaliserErreurEcran("Ecran indisponible : " + entree.ecran(), e);
        }
    }

    private void auditerEcran(String nomEcran) {
        if (System.getenv("GYMFIT_AUDIT") == null) {
            return;
        }

        javafx.animation.AnimationTimer[] minuteur = new javafx.animation.AnimationTimer[1];
        int[] images = {0};

        minuteur[0] = new javafx.animation.AnimationTimer() {
            @Override
            public void handle(long maintenant) {
                if (++images[0] < 3) {
                    return;
                }
                minuteur[0].stop();
                javafx.scene.Scene scene = contenu.getScene();
                if (scene != null && scene.getRoot() != null) {
                    scene.getRoot().applyCss();
                    scene.getRoot().layout();
                }
                contenu.applyCss();
                contenu.layout();
                AuditScene.auditer(contenu, nomEcran);
            }
        };
        minuteur[0].start();
    }

    private static void journaliserErreurEcran(String contexte, Throwable e) {
        System.err.println(contexte + " -> " + e);
        Throwable cause = e.getCause();
        while (cause != null) {
            System.err.println("  cause : " + cause);
            cause = cause.getCause();
        }
        if (e instanceof RuntimeException runtimeException) {
            runtimeException.printStackTrace();
        }
    }

    private Parent etatErreur(String libelle) {
        VBox zone = new VBox(12);
        zone.setAlignment(Pos.CENTER);
        zone.getStyleClass().add("etat");
        Label titre = new Label("Écran indisponible : " + libelle);
        titre.getStyleClass().add("t-carte");
        Label detail = new Label("Le fichier d'écran n'a pas pu être chargé. Utilisez le menu pour continuer.");
        detail.getStyleClass().add("t-legende");
        Button retour = new Button("Retour au tableau de bord");
        retour.getStyleClass().addAll("btn", "btn--secondaire");
        retour.setOnAction(e -> ouvrirAccueil());
        zone.getChildren().addAll(titre, detail, retour);
        return zone;
    }

    private void majTitreFenetre() {
        Window window = getScene() == null ? null : getScene().getWindow();
        if (window instanceof Stage stage) {
            stage.setTitle("GymFit - " + libelleCourant);
        }
    }

    // --------------------------------------------------------------- sidebar

    private void construireSidebar() {
        sidebar.getChildren().clear();
        boutonsNav.clear();
        sidebar.setMinHeight(0);
        sidebar.maxHeightProperty().bind(zoneCentrale.heightProperty());
        sidebar.setMinWidth(LARGEUR_SIDEBAR);
        sidebar.setPrefWidth(LARGEUR_SIDEBAR);
        sidebar.setMaxWidth(LARGEUR_SIDEBAR);

        VBox navigation = new VBox();
        navigation.getStyleClass().add("sidebar__navigation");
        navigation.getChildren().add(construireMarque());

        String groupePrecedent = null;
        for (Entree entree : entrees) {
            if (!entree.groupe().equals(groupePrecedent)) {
                Label titreGroupe = new Label(entree.groupe());
                titreGroupe.getStyleClass().add("nav-groupe");
                navigation.getChildren().add(titreGroupe);
                groupePrecedent = entree.groupe();
            }
            Button bouton = boutonNav(entree);
            navigation.getChildren().add(bouton);
            boutonsNav.put(entree.cle(), bouton);
        }

        boutonRepli = new Button("Réduire le menu");
        boutonRepli.getStyleClass().addAll("nav-item", "nav-item--discret", "sidebar__repli");
        boutonRepli.setMaxWidth(Double.MAX_VALUE);
        boutonRepli.setGraphic(glyph("fa-angle-double-left", "nav-item__icone"));
        boutonRepli.setOnAction(e -> basculerSidebar());
        VBox.setMargin(boutonRepli, new Insets(8, 0, 0, 0));
        navigation.getChildren().add(boutonRepli);

        Separator separateur = new Separator();
        separateur.getStyleClass().add("nav-separateur");
        VBox.setMargin(separateur, new Insets(12, 0, 4, 0));
        navigation.getChildren().add(separateur);

        construireIdentiteSidebar(navigation);

        Label slogan = new Label("Votre santé, notre priorité");
        slogan.getStyleClass().add("marque__slogan");
        slogan.setWrapText(true);
        navigation.getChildren().add(slogan);

        ScrollPane defilement = new ScrollPane(navigation);
        defilement.getStyleClass().add("sidebar__defilement");
        defilement.setFitToWidth(true);
        defilement.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        defilement.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        defilement.setMinHeight(0);
        VBox.setVgrow(defilement, Priority.ALWAYS);
        sidebar.getChildren().add(defilement);
    }

    private HBox construireMarque() {
        HBox marque = new HBox(10);
        marque.setAlignment(Pos.CENTER_LEFT);
        marque.getStyleClass().add("marque");

        ImageView logo = LogoGymFit.vue(34);
        logo.getStyleClass().add("marque__logo");
        StackPane embleme = new StackPane();
        embleme.getStyleClass().add("marque__signe");
        if (logo.getImage() != null && !logo.getImage().isError()) {
            embleme.getStyleClass().add("marque__signe--logo");
            embleme.getChildren().add(logo);
        } else {
            embleme.getChildren().add(glyph("fa-bolt", "marque__signe-icone"));
        }

        VBox noms = new VBox(0);
        noms.getStyleClass().add("marque__noms");
        HBox ligne = new HBox(0);
        Label gym = new Label("GYM");
        gym.getStyleClass().add("marque__nom-1");
        Label fit = new Label("FIT");
        fit.getStyleClass().add("marque__nom-2");
        ligne.getChildren().addAll(gym, fit);
        // Slogan de la maquette : il ne depend pas du role, contrairement au
        // titre du header qui, lui, nomme l'espace courant.
        Label tag = new Label("Plus fort ensemble");
        tag.getStyleClass().add("marque__tag");
        noms.getChildren().addAll(ligne, tag);

        marque.getChildren().addAll(embleme, noms);
        return marque;
    }

    private void construireIdentiteSidebar(VBox navigation) {
        Avatar avatar = new Avatar(nomAffiche, Avatar.Taille.NORMAL, photoDuCompte());

        Label nom = new Label(nomAffiche);
        nom.getStyleClass().add("sidebar-profil__nom");
        Label role = new Label(roleLisible());
        role.getStyleClass().add("sidebar-profil__role");
        VBox textes = new VBox(1, nom, role);
        textes.getStyleClass().add("sidebar-profil__textes");
        textes.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(textes, Priority.ALWAYS);

        HBox contenu = new HBox(10, avatar, textes, glyph("fa-angle-up", "sidebar-profil__chevron"));
        contenu.getStyleClass().add("sidebar-profil__contenu");
        contenu.setAlignment(Pos.CENTER_LEFT);

        boutonIdentite = new Button();
        boutonIdentite.getStyleClass().add("sidebar-profil");
        boutonIdentite.setGraphic(contenu);
        boutonIdentite.setMaxWidth(Double.MAX_VALUE);
        boutonIdentite.setAccessibleText("Menu du compte : " + nomAffiche);
        boutonIdentite.setOnAction(e -> ouvrirMenuCompte(boutonIdentite, Flottant.Alignement.GAUCHE));
        navigation.getChildren().add(boutonIdentite);
    }

    private static String photoDuCompte() {
        return new ProfilService().photoCourante();
    }

    private Button boutonNav(Entree entree) {
        Button bouton = new Button(entree.libelle());
        bouton.getStyleClass().add("nav-item");
        bouton.setMaxWidth(Double.MAX_VALUE);
        bouton.setGraphic(glyph(entree.icone(), "nav-item__icone"));
        bouton.setAccessibleText(entree.libelle());
        bouton.setOnAction(e -> {
            if (peutQuitterEcran()) {
                ouvrir(entree.cle());
            }
        });
        return bouton;
    }

    private void basculerSidebar() {
        sidebarReduite = !sidebarReduite;
        double cible = sidebarReduite ? LARGEUR_RAIL : LARGEUR_SIDEBAR;

        if (animationRepli != null) {
            animationRepli.setOnFinished(null);
            animationRepli.stop();
        }
        Timeline animation = new Timeline(new KeyFrame(REPLI,
                new KeyValue(sidebar.prefWidthProperty(), cible, Interpolator.EASE_BOTH),
                new KeyValue(sidebar.minWidthProperty(), cible, Interpolator.EASE_BOTH),
                new KeyValue(sidebar.maxWidthProperty(), cible, Interpolator.EASE_BOTH)));
        animationRepli = animation;

        boolean rail = sidebarReduite;
        if (rail) {
            appliquerModeSidebar(true);
        } else {
            animation.setOnFinished(e -> appliquerModeSidebar(false));
        }
        animation.play();
    }

    private void appliquerModeSidebar(boolean rail) {
        if (rail) {
            sidebar.getStyleClass().add("sidebar--rail");
        } else {
            sidebar.getStyleClass().remove("sidebar--rail");
        }
        List<Button> tous = new ArrayList<>(boutonsNav.values());
        tous.add(boutonRepli);
        for (Button b : tous) {
            if (rail) {
                Tooltip t = new Tooltip(b.getText());
                t.setShowDelay(Duration.millis(200));
                b.setTooltip(t);
            } else {
                b.setTooltip(null);
            }
        }
        boutonRepli.setText(rail ? "Déplier le menu" : "Réduire le menu");
        ((FontIcon) boutonRepli.getGraphic()).setIconLiteral(rail ? "fa-angle-double-right" : "fa-angle-double-left");
        if (rail) {
            boutonRepli.getTooltip().setText("Déplier le menu");
        }
        if (boutonIdentite != null) {
            if (rail) {
                Tooltip t = new Tooltip(nomAffiche + "\n" + roleLisible());
                t.setShowDelay(Duration.millis(200));
                boutonIdentite.setTooltip(t);
            } else {
                boutonIdentite.setTooltip(null);
            }
        }
    }

    private static FontIcon glyph(String literal, String classe) {
        FontIcon icone = new FontIcon(literal);
        icone.getStyleClass().add(classe);
        return icone;
    }

    private void marquerActif(String cle) {
        boutonsNav.forEach((cleBouton, bouton) -> {
            boolean actif = cleBouton.equals(cle);
            boolean present = bouton.getStyleClass().contains("nav-item--actif");
            if (actif && !present) {
                bouton.getStyleClass().add("nav-item--actif");
            } else if (!actif && present) {
                bouton.getStyleClass().remove("nav-item--actif");
            }
        });
    }

    // ---------------------------------------------------------------- header

    private void construireHeader() {
        header.getChildren().clear();

        // Gauche : ou suis-je. Fil d'Ariane (sous-ecran) + titre de l'ecran.
        filAriane = new HBox(6);
        filAriane.getStyleClass().add("fil-ariane-entete");
        filAriane.setAlignment(Pos.CENTER_LEFT);
        titreHeader = new Label(espace());
        titreHeader.getStyleClass().add("entete__titre");
        VBox reperes = new VBox(2, filAriane, titreHeader);
        reperes.setAlignment(Pos.CENTER_LEFT);
        reperes.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(reperes, Priority.ALWAYS);

        HBox gauche = new HBox(reperes);
        gauche.setAlignment(Pos.CENTER_LEFT);
        gauche.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(gauche, Priority.ALWAYS);

        // Droite : notifications + profil. Pas quinze icones.
        boutonNotif = new Button();
        boutonNotif.getStyleClass().add("bouton-icone");
        boutonNotif.setGraphic(glyph("fa-bell-o", "bouton-icone__icone"));
        boutonNotif.setAccessibleText("Notifications");
        boutonNotif.setOnAction(e -> ouvrirNotifications());
        boolean notificationsDisponibles = peutVoirAlertesAbonnement()
                || "MEMBRE".equals(roleCourant)
                || estAdministrateur();
        boutonNotif.setVisible(notificationsDisponibles);
        boutonNotif.setManaged(notificationsDisponibles);

        badgeNotif = new Label("0");
        badgeNotif.getStyleClass().add("pastille-compteur");
        badgeNotif.setVisible(false);
        badgeNotif.setMouseTransparent(true);
        StackPane.setAlignment(badgeNotif, Pos.TOP_RIGHT);
        badgeNotif.setTranslateX(6);
        badgeNotif.setTranslateY(-3);
        StackPane pileCloche = new StackPane(boutonNotif, badgeNotif);

        Region separation = new Region();
        separation.getStyleClass().add("entete__separateur");

        // Date et heure : la maquette les place dans l'en-tete, a cote du
        // profil. Elles donnent le contexte immediat de l'activite du jour.
        VBox horloge = new VBox(1);
        horloge.getStyleClass().add("entete__horloge");
        Label heure = new Label(LocalTime.now().format(HEURE));
        heure.getStyleClass().add("entete__heure");
        enteteHeure = heure;
        Label jour = new Label(LocalDate.now().format(DATE_ENTETE));
        jour.getStyleClass().add("entete__jour");
        enteteJour = jour;
        horloge.setAlignment(Pos.CENTER_RIGHT);
        horloge.getChildren().addAll(heure, jour);

        VBox identite = new VBox(1);
        Label nom = new Label(nomAffiche);
        nom.getStyleClass().add("entete__nom");
        Label fonction = new Label(roleLisible());
        fonction.getStyleClass().add("entete__role");
        identite.getChildren().addAll(nom, fonction);
        FontIcon chevron = glyph("fa-angle-down", "entete__chevron");
        HBox contenuProfil = new HBox(10,
                new Avatar(nomAffiche, Avatar.Taille.NORMAL, photoDuCompte()), identite, chevron);
        contenuProfil.setAlignment(Pos.CENTER_LEFT);

        boutonProfil = new Button();
        boutonProfil.getStyleClass().add("entete__profil");
        boutonProfil.setGraphic(contenuProfil);
        boutonProfil.setAccessibleText("Menu du compte de " + nomAffiche);
        boutonProfil.setOnAction(e -> ouvrirMenuProfil());

        HBox droite = new HBox(12, pileCloche, horloge, separation, boutonProfil);
        droite.setAlignment(Pos.CENTER_RIGHT);

        header.getChildren().addAll(gauche, droite);
    }

    private void majEntete() {
        if (titreHeader == null) {
            return;
        }
        titreHeader.setText(libelleCourant.isBlank() ? espace() : libelleCourant);

        // Fil d'Ariane : visible uniquement sur un sous-ecran. Chaque etape
        // precedente est cliquable et y ramene.
        filAriane.getChildren().clear();
        List<Entree> etapes = new ArrayList<>(historique);
        java.util.Collections.reverse(etapes);
        for (int i = 0; i < etapes.size(); i++) {
            Entree etape = etapes.get(i);
            int profondeur = etapes.size() - i;
            Button lien = new Button(etape.libelle());
            lien.getStyleClass().add("fil-ariane__lien");
            lien.setOnAction(e -> {
                if (peutQuitterEcran()) {
                    remonter(profondeur);
                }
            });
            Label sep = new Label("/");
            sep.getStyleClass().add("fil-ariane__separateur");
            filAriane.getChildren().addAll(lien, sep);
        }
        boolean visible = !etapes.isEmpty();
        filAriane.setVisible(visible);
        filAriane.setManaged(visible);

    }

    private void remonter(int n) {
        Entree cible = null;
        for (int i = 0; i < n && !historique.isEmpty(); i++) {
            cible = historique.pop();
        }
        if (cible != null) {
            afficher(cible);
        }
    }

    // --------------------------------------------------------- notifications

    private void ouvrirNotifications() {
        if ("MEMBRE".equals(roleCourant)) {
            if (possede("notifications") && peutQuitterEcran()) {
                ouvrir("notifications");
            }
            return;
        }
        if (!peutVoirAlertesAbonnement() && !estAdministrateur()) {
            return;
        }
        rafraichirNotifications();

        int total = notificationsCompte.size() + alertes.size();
        Label titre = new Label("Notifications");
        titre.getStyleClass().add("panneau-notifications__titre");
        Label compte = new Label(total == 0 ? "Rien à traiter" : total + " à traiter");
        compte.getStyleClass().add("panneau-notifications__compte");
        Region pousse = new Region();
        HBox.setHgrow(pousse, Priority.ALWAYS);
        HBox entete = new HBox(titre, pousse, compte);
        entete.getStyleClass().add("panneau-notifications__entete");

        VBox panneau = new VBox();
        panneau.getStyleClass().addAll("panneau-flottant", "panneau-notifications");
        panneau.getChildren().add(entete);
        Popup popup = Flottant.creer(panneau);

        if (total == 0) {
            FontIcon ok = glyph("fa-check-circle", "etat__icone");
            Label vide = new Label(peutVoirAlertesAbonnement()
                    ? "Aucun abonnement n'expire dans les 7 prochains jours et aucun pointage refusé."
                    : "Aucun pointage refusé depuis votre dernière visite.");
            vide.getStyleClass().add("notification__texte");
            vide.setWrapText(true);
            VBox zoneVide = new VBox(ok, vide);
            zoneVide.getStyleClass().add("panneau-notifications__vide");
            panneau.getChildren().add(zoneVide);
        } else {
            VBox liste = new VBox();
            liste.getStyleClass().add("panneau-notifications__liste");
            int visibles = 0;
            for (NotificationCompteService.Notification notification : notificationsCompte) {
                if (visibles >= 4) {
                    break;
                }
                liste.getChildren().add(notificationCompte(notification));
                visibles++;
            }
            for (AbonnementExpirant alerte : alertes) {
                if (visibles >= 4) {
                    break;
                }
                liste.getChildren().add(notification(alerte, popup));
                visibles++;
            }
            panneau.getChildren().add(liste);
            if (possede("abonnements") && !alertes.isEmpty()) {
                int reste = total - visibles;
                Button voirTout = new Button(reste > 0
                        ? "Voir les " + alertes.size() + " abonnements à renouveler"
                        : "Voir les abonnements");
                voirTout.getStyleClass().add("lien");
                voirTout.setOnAction(e -> {
                    popup.hide();
                    if (peutQuitterEcran()) {
                        ouvrir("abonnements");
                    }
                });
                HBox pied = new HBox(voirTout);
                pied.getStyleClass().add("panneau-notifications__pied");
                panneau.getChildren().add(pied);
            }
        }
        Flottant.afficherSous(popup, boutonNotif, Flottant.Alignement.DROITE);
        marquerNotificationsLues();
        // Les notifications personnelles viennent d'etre acquittees : le
        // compteur affiche ne doit plus les inclure. Seules les alertes
        // d'abonnement restent eventuellement a traiter.
        int restant = alertes.size();
        compte.setText(restant == 0 ? "Rien à traiter" : restant + " à traiter");
    }

    /** Ligne de la cloche pour un refus de pointage déposé par l'accueil. */
    private HBox notificationCompte(NotificationCompteService.Notification notification) {
        Region pastille = new Region();
        pastille.getStyleClass().add("notification__pastille");
        pastille.getStyleClass().add("notification__pastille--erreur");
        Label titre = new Label(notification.titre());
        titre.getStyleClass().add("notification__titre");
        Label texte = new Label(notification.message());
        texte.getStyleClass().add("notification__texte");
        texte.setWrapText(true);
        Label quand = new Label(Formats.echeance(
                notification.creeLe() == null ? null : notification.creeLe().toLocalDate(),
                LocalDate.now()));
        quand.getStyleClass().add("notification__heure");
        VBox textes = new VBox(2, titre, texte, quand);
        HBox.setHgrow(textes, Priority.ALWAYS);
        textes.setMaxWidth(Double.MAX_VALUE);

        HBox ligne = new HBox(pastille, textes);
        ligne.getStyleClass().add("notification");
        ligne.setAccessibleText(titre.getText() + ", " + texte.getText() + ", " + quand.getText());
        return ligne;
    }

    /** Après affichage, les notifications du compte ne comptent plus. */
    private void marquerNotificationsLues() {
        if (notificationsCompte.isEmpty() || identifiant.isBlank()) {
            return;
        }
        List<NotificationCompteService.Notification> lues = notificationsCompte;
        notificationsCompte = List.of();
        // Invalide la lecture asynchrone eventuellement lancee juste avant :
        // sans cela, elle pourrait reposer la liste non lue et faire
        // reapparaitre le compteur apres l'avoir fait disparaitre.
        int generation = ++generationNotifications;
        majBadgeNotifications();
        Task<Void> tache = new Task<>() {
            @Override
            protected Void call() {
                notificationService.marquerLues(identifiant);
                return null;
            }
        };
        tache.setOnFailed(e -> {
            // La lecture a échoué : on remet la liste pour ne pas perdre l'alerte.
            if (generation == generationNotifications) {
                notificationsCompte = lues;
                majBadgeNotifications();
            }
        });
        Thread fil = new Thread(tache, "gymfit-notifications-lues");
        fil.setDaemon(true);
        fil.start();
    }

    private HBox notification(AbonnementExpirant a, Popup popup) {
        boolean urgent = a.getJoursRestants() <= 3;
        Region pastille = new Region();
        pastille.getStyleClass().add("notification__pastille");
        if (urgent) {
            pastille.getStyleClass().add("notification__pastille--erreur");
        }
        Label titre = new Label(a.getJoursRestants() <= 0 ? "Abonnement expiré" : "Abonnement bientôt expiré");
        titre.getStyleClass().add("notification__titre");
        Label texte = new Label(Formats.nomComplet(a.getPrenom(), a.getNom())
                + " · " + Formats.capitaliser(a.getType()));
        texte.getStyleClass().add("notification__texte");
        Label quand = new Label(Formats.echeance(a.getDateFin(), java.time.LocalDate.now()));
        quand.getStyleClass().add("notification__heure");
        VBox textes = new VBox(2, titre, texte, quand);
        HBox.setHgrow(textes, Priority.ALWAYS);

        HBox ligne = new HBox(pastille, textes);
        ligne.getStyleClass().add("notification");
        ligne.setFocusTraversable(true);
        ligne.setAccessibleText(titre.getText() + ", " + texte.getText() + ", " + quand.getText());
        Runnable ouvrir = () -> {
            popup.hide();
            if (possede("membres") && peutQuitterEcran()) {
                historique.clear();
                for (Entree e : entrees) {
                    if (e.cle().equals("membres")) {
                        afficher(e, a.getNumeroMembre());
                    }
                }
            }
        };
        ligne.setOnMouseClicked(e -> ouvrir.run());
        ligne.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ENTER) {
                ouvrir.run();
            }
        });
        return ligne;
    }

    private void rafraichirNotifications() {
        if ("MEMBRE".equals(roleCourant)) {
            alertes = List.of();
            notificationsCompte = List.of();
            if (badgeNotif != null) {
                badgeNotif.setVisible(false);
            }
            if (boutonNotif != null) {
                boutonNotif.setAccessibleText("Notifications personnelles");
                boutonNotif.setTooltip(new Tooltip("Notifications personnelles"));
            }
            return;
        }
        if (!peutVoirAlertesAbonnement() && !estAdministrateur()) {
            alertes = List.of();
            notificationsCompte = List.of();
            if (badgeNotif != null) {
                badgeNotif.setVisible(false);
            }
            return;
        }

        if (peutVoirAlertesAbonnement()) {
            try {
                alertes = rapportDAO.listerAbonnementsExpirantBientot();
            } catch (RuntimeException e) {
                alertes = List.of();
            }
        } else {
            alertes = List.of();
        }

        chargerNotificationsCompte();
        majBadgeNotifications();
    }

    /**
     * Lit les notifications personnelles hors thread JavaFX : la cloche se met
     * à jour quand la lecture se termine, sans figer l'écran.
     */
    private void chargerNotificationsCompte() {
        if (identifiant.isBlank()) {
            notificationsCompte = List.of();
            return;
        }
        int generation = ++generationNotifications;
        Task<List<NotificationCompteService.Notification>> tache = new Task<>() {
            @Override
            protected List<NotificationCompteService.Notification> call() {
                return notificationService.listerNonLues(identifiant, 8);
            }
        };
        tache.setOnSucceeded(e -> {
            if (generation != generationNotifications) {
                return;
            }
            notificationsCompte = tache.getValue() == null ? List.of() : tache.getValue();
            majBadgeNotifications();
        });
        tache.setOnFailed(e -> {
            if (generation != generationNotifications) {
                return;
            }
            notificationsCompte = List.of();
            majBadgeNotifications();
        });
        Thread fil = new Thread(tache, "gymfit-notifications-compte");
        fil.setDaemon(true);
        fil.start();
    }

    private void majBadgeNotifications() {
        if (badgeNotif == null || boutonNotif == null) {
            return;
        }
        int compte = alertes.size() + notificationsCompte.size();
        badgeNotif.setText(compte > 9 ? "9+" : String.valueOf(compte));
        badgeNotif.setVisible(compte > 0);
        String libelle;
        if (compte == 0) {
            libelle = "Notifications, rien à traiter";
        } else if (notificationsCompte.isEmpty()) {
            libelle = "Notifications, " + alertes.size() + " abonnement"
                    + (alertes.size() > 1 ? "s" : "") + " à renouveler";
        } else if (alertes.isEmpty()) {
            libelle = "Notifications, " + notificationsCompte.size()
                    + " pointage(s) refusé(s) non lu(s)";
        } else {
            libelle = "Notifications, " + compte + " élément(s) à traiter";
        }
        boutonNotif.setAccessibleText(libelle);
        Tooltip t = new Tooltip(compte == 0 ? "Notifications"
                : libelle.replace("Notifications, ", ""));
        t.setShowDelay(Duration.millis(400));
        boutonNotif.setTooltip(t);
    }

    private boolean estAdministrateur() {
        return "ADMINISTRATEUR".equals(roleCourant);
    }

    private boolean peutVoirAlertesAbonnement() {
        return "RECEPTIONNISTE".equals(roleCourant);
    }

    // ------------------------------------------------------------ profil

    /**
     * Fiche d'identite du compte connecte (avatar, nom, role) : le panneau
     * flottant de l'en-tete, mais aussi l'entree « Mon profil » du menu
     * deroulant pose dans l'en-tete du tableau de bord.
     */
    public void ouvrirMenuProfil() {
        ouvrirMenuCompte(boutonProfil, Flottant.Alignement.DROITE);
    }

    /**
     * Menu du compte, partage par l'en-tete et le bloc d'identite de la barre
     * laterale : fiche d'identite, « Mon profil », « Parametres », puis la
     * deconnexion isolee par un filet. L'ancre choisit simplement le cote vers
     * lequel le panneau s'aligne.
     */
    private void ouvrirMenuCompte(Node ancre, Flottant.Alignement alignement) {
        Label nom = new Label(nomAffiche);
        nom.getStyleClass().add("menu-profil__nom");
        Label role = new Label(roleLisible());
        role.getStyleClass().add("menu-profil__role");
        HBox identite = new HBox(new Avatar(nomAffiche, Avatar.Taille.MOYEN, photoDuCompte()),
                new VBox(2, nom, role));
        identite.getStyleClass().add("menu-profil__identite");

        VBox menu = new VBox(identite);
        menu.getStyleClass().addAll("panneau-flottant", "menu-profil");
        Popup popup = Flottant.creer(menu);

        Button profil = elementMenu("Mon profil", "fa-user", false);
        profil.setOnAction(e -> {
            if (peutQuitterEcran()) {
                popup.hide();
                ouvrirFxml("profil");
            }
        });
        Button parametres = elementMenu("Paramètres", "fa-gear", false);
        parametres.setOnAction(e -> {
            if (peutQuitterEcran()) {
                popup.hide();
                ouvrirFxml("parametres-personnels");
            }
        });
        Region filet = new Region();
        filet.getStyleClass().add("menu-profil__separateur");
        Button deconnexion = elementMenu("Se déconnecter", "fa-sign-out", true);
        deconnexion.setOnAction(e -> {
            popup.hide();
            demanderDeconnexion();
        });

        menu.getChildren().addAll(profil, parametres, filet, deconnexion);
        Flottant.afficherSous(popup, ancre, alignement);
        profil.requestFocus();
    }

    private static Button elementMenu(String libelle, String icone, boolean danger) {
        Button bouton = new Button(libelle);
        bouton.getStyleClass().add("menu-profil__element");
        if (danger) {
            bouton.getStyleClass().add("menu-profil__element--danger");
        }
        bouton.setGraphic(new FontIcon(icone));
        bouton.setMaxWidth(Double.MAX_VALUE);
        return bouton;
    }

    public void demanderDeconnexion() {
        boolean saisieEnCours = controleurCourant instanceof VueAvecSaisie saisie
                && saisie.aDesModificationsNonEnregistrees();
        boolean confirme = saisieEnCours
                ? Dialogue.confirmer(contenu, Dialogue.Ton.DANGER, "Se déconnecter sans enregistrer ?",
                        "Les modifications de l'écran en cours n'ont pas été enregistrées. "
                                + "Elles seront perdues.",
                        "Se déconnecter", "Annuler")
                : Dialogue.confirmer(contenu, Dialogue.Ton.NEUTRE, "Se déconnecter ?",
                        "Votre session sera fermée. Vous devrez saisir à nouveau vos identifiants.",
                        "Se déconnecter", "Annuler");
        if (confirme) {
            actionDeconnexion.run();
        }
    }

    // ---------------------------------------------------------------- footer

    private void construireFooter() {
        footer.getChildren().clear();

        Region espaceur = new Region();
        espaceur.getStyleClass().add("pied__espace-pousse");
        HBox.setHgrow(espaceur, Priority.ALWAYS);
        footer.getChildren().add(espaceur);

        cellEtat = new Label("Mise à jour impossible");
        cellEtat.getStyleClass().add("pied__cell");
        cellEtat.setVisible(false);
        cellEtat.setManaged(false);

        cellHeure = new Label("Actualisé à " + LocalTime.now().format(HEURE));
        cellHeure.getStyleClass().add("pied__cell");
        Label separation = new Label("·");
        separation.getStyleClass().add("pied__cell");
        Label version = new Label("© " + java.time.Year.now() + " GymFit · Version " + VERSION);
        version.getStyleClass().add("pied__cell");
        footer.getChildren().addAll(cellEtat, cellHeure, separation, version);
    }

    /**
     * Rafraîchit l'horodatage du pied de page après une actualisation de
     * l'écran courant. Le tableau de bord administrateur l'appelle à chaque
     * chargement réussi.
     */
    public void rafraichirPiedDePage() {
        rafraichirHorloge();
        if (cellEtat != null) {
            cellEtat.setVisible(false);
            cellEtat.setManaged(false);
        }
    }

    /**
     * Signale au pied de page qu'une actualisation de données a échoué.
     * Les valeurs déjà affichées restent à l'écran.
     */
    public void signalerMiseAJourImpossible() {
        if (cellEtat != null) {
            cellEtat.setText("Mise à jour impossible");
            cellEtat.setVisible(true);
            cellEtat.setManaged(true);
        }
        rafraichirHorloge();
    }

    private void rafraichirHorloge() {
        if (cellHeure != null) {
            cellHeure.setText("Actualisé à " + LocalTime.now().format(HEURE));
        }
        if (enteteHeure != null) {
            enteteHeure.setText(LocalTime.now().format(HEURE));
            enteteJour.setText(LocalDate.now().format(DATE_ENTETE));
        }
    }

    // --------------------------------------------------------------- helpers

    private String espace() {
        return switch (roleCourant) {
            case "ADMINISTRATEUR" -> "Espace Administrateur";
            case "RECEPTIONNISTE" -> "Espace Réceptionniste";
            case "COACH" -> "Espace Coach";
            case "MEMBRE" -> "Mon espace";
            default -> "GymFit";
        };
    }

    private String roleLisible() {
        return switch (roleCourant) {
            case "ADMINISTRATEUR" -> "Administrateur";
            case "RECEPTIONNISTE" -> "Réceptionniste";
            case "COACH" -> "Coach";
            case "MEMBRE" -> "Adhérent";
            default -> "";
        };
    }
}
