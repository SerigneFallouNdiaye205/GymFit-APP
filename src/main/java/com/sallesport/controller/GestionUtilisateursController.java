package com.sallesport.controller;

import java.net.URL;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.ResourceBundle;
import java.util.function.Function;

import com.sallesport.dao.CompteAgent;
import com.sallesport.dao.UtilisateurDAO;
import com.sallesport.security.SessionManager;
import com.sallesport.shell.ShellController;
import com.sallesport.shell.VueGymFit;
import com.sallesport.ui.data.ActionsLigne;
import com.sallesport.ui.data.Avatar;
import com.sallesport.ui.data.EtatVide;
import com.sallesport.ui.form.ChampRecherche;
import com.sallesport.ui.format.Formats;
import com.sallesport.ui.overlay.Dialogue;
import com.sallesport.ui.overlay.Toast;

import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

public class GestionUtilisateursController implements Initializable, VueGymFit {

    private static final String ACTIF = "ACTIF";
    private static final String INACTIF = "INACTIF";

    private static final List<String> ROLES = List.of(
            "RECEPTIONNISTE", "COACH", "ADMINISTRATEUR");

    private static final String TOUS_ROLES = "Tous les rôles";

    private static final Map<String, String> LIBELLES = new LinkedHashMap<>();

    static {
        LIBELLES.put("RECEPTIONNISTE", "Réceptionniste");
        LIBELLES.put("COACH", "Coach");
        LIBELLES.put("ADMINISTRATEUR", "Administrateur");
    }

    private static final DateTimeFormatter FORMAT_CONNEXION =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    @FXML private ChampRecherche recherche;
    @FXML private ComboBox<String> filtreRole;
    @FXML private Label labelCompte;
    @FXML private StackPane zoneTableau;
    @FXML private TableView<CompteAgent> tableComptes;

    @FXML private TableColumn<CompteAgent, CompteAgent> colCompte;
    @FXML private TableColumn<CompteAgent, CompteAgent> colRole;
    @FXML private TableColumn<CompteAgent, CompteAgent> colStatut;
    @FXML private TableColumn<CompteAgent, CompteAgent> colConnexion;
    @FXML private TableColumn<CompteAgent, CompteAgent> colActions;

    @FXML private Label kpiComptes;
    @FXML private Label metaComptes;
    @FXML private Label kpiActifs;
    @FXML private Label metaActifs;
    @FXML private Label kpiReceptionnistes;
    @FXML private Label metaReceptionnistes;
    @FXML private Label kpiSuspendus;
    @FXML private Label metaSuspendus;

    private final UtilisateurDAO utilisateurDAO = new UtilisateurDAO();

    private final ObservableList<CompteAgent> visibles = FXCollections.observableArrayList();
    private List<CompteAgent> toutes = List.of();

    private static final Duration RAFRAICHISSEMENT = Duration.seconds(10);
    private Timeline minuteur;
    private boolean enChargement;

    @FXML private Label indicationTempsReel;

    private ShellController shell;

    @FXML
    private com.sallesport.ui.data.BoutonRetour boutonRetour;
    private Node squelette;

    @Override
    public void setShell(ShellController shell) {
        this.shell = shell;
        if (boutonRetour != null) {
            boutonRetour.setShell(shell);
        }
    }

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        configurerColonnes();
        tableComptes.setItems(visibles);

        filtreRole.getItems().add(TOUS_ROLES);
        for (String role : ROLES) {
            filtreRole.getItems().add(libelle(role));
        }
        filtreRole.setValue(TOUS_ROLES);
        filtreRole.valueProperty().addListener(o -> appliquerFiltres());
        recherche.setOnRecherche(t -> appliquerFiltres());

        charger();
        demarrerTempsReel();
    }

    private void demarrerTempsReel() {
        minuteur = new Timeline(new KeyFrame(RAFRAICHISSEMENT, e -> rechargerSilencieusement()));
        minuteur.setCycleCount(Timeline.INDEFINITE);

        tableComptes.sceneProperty().addListener((o, ancienne, scene) -> {
            if (scene != null) {
                majIndicationTempsReel(true);
                minuteur.play();
            } else {
                minuteur.stop();
            }
        });
    }

    private void rechargerSilencieusement() {
        if (enChargement || tableComptes.getScene() == null) {
            return;
        }
        enChargement = true;
        Task<List<CompteAgent>> tache = new Task<>() {
            @Override
            protected List<CompteAgent> call() {
                return utilisateurDAO.listerAgents();
            }
        };
        tache.setOnSucceeded(e -> {
            enChargement = false;
            toutes = tache.getValue();
            appliquerFiltres();
            majIndicationTempsReel(true);
        });
        tache.setOnFailed(e -> {
            enChargement = false;
            majIndicationTempsReel(false);
        });
        Thread fil = new Thread(tache, "gymfit-temps-reel-comptes");
        fil.setDaemon(true);
        fil.start();
    }

    private void majIndicationTempsReel(boolean actif) {
        if (indicationTempsReel == null) {
            return;
        }
        indicationTempsReel.setText(actif
                ? "Suivi en temps réel · actualisé toutes les 10 s"
                : "Suivi interrompu · base de données injoignable");
    }

    private void charger() {
        if (squelette == null) {
            squelette = EtatVide.squeletteTableau(4, 2.6, 1.9, 1.4, 1.6, 0.64);
        }
        tableComptes.setVisible(false);
        zoneTableau.getChildren().removeIf(n -> n != tableComptes);
        zoneTableau.getChildren().add(squelette);
        labelCompte.setText("Chargement…");

        Task<List<CompteAgent>> tache = new Task<>() {
            @Override
            protected List<CompteAgent> call() {
                List<CompteAgent> comptes = utilisateurDAO.listerAgents();
                if (comptes.isEmpty() && !com.sallesport.database.ConnectionManager.baseJoignable()) {
                    throw new IllegalStateException("Base de données injoignable");
                }
                return comptes;
            }
        };
        tache.setOnSucceeded(e -> {
            zoneTableau.getChildren().remove(squelette);
            tableComptes.setVisible(true);
            toutes = tache.getValue();
            appliquerFiltres();
            majIndicationTempsReel(true);
        });
        tache.setOnFailed(e -> {
            zoneTableau.getChildren().remove(squelette);
            labelCompte.setText("");
            majIndicationTempsReel(false);
            zoneTableau.getChildren().add(EtatVide.creer(EtatVide.Ton.ERREUR, "fa-plug",
                    "Impossible de charger les comptes",
                    "La base de données ne répond pas. Vérifiez que le service MySQL est démarré.",
                    EtatVide.action("Réessayer", this::charger)));
        });
        Thread fil = new Thread(tache, "gymfit-chargement-comptes");
        fil.setDaemon(true);
        fil.start();
    }

    private void appliquerFiltres() {
        String terme = recherche.getTexte() == null ? "" : recherche.getTexte().trim();
        String roleChoisi = TOUS_ROLES.equals(filtreRole.getValue()) ? null : code(filtreRole.getValue());

        List<CompteAgent> resultat = new ArrayList<>();
        for (CompteAgent c : toutes) {
            if (roleChoisi != null && !roleChoisi.equalsIgnoreCase(c.type())) {
                continue;
            }
            String texte = c.username() + " " + libelle(c.type()) + " " + c.statut();
            if (Formats.correspond(texte, terme)) {
                resultat.add(c);
            }
        }
        visibles.setAll(resultat);

        boolean filtre = !terme.isEmpty() || roleChoisi != null;
        labelCompte.setText(resumeCompte(filtre));
        tableComptes.setPlaceholder(etatVide(terme, filtre));
        majIndicateurs();
    }

    private String resumeCompte(boolean filtre) {
        if (filtre) {
            return visibles.size() + " sur " + toutes.size()
                    + (toutes.size() > 1 ? " comptes" : " compte");
        }
        long actifs = toutes.stream().filter(CompteAgent::estActif).count();
        return toutes.size() + (toutes.size() > 1 ? " comptes" : " compte")
                + " · " + actifs + " actif" + (actifs > 1 ? "s" : "");
    }

    private Node etatVide(String terme, boolean filtre) {
        if (toutes.isEmpty()) {
            Button nouveau = EtatVide.action("Créer un compte", () -> onNouveauCompte(null));
            nouveau.getStyleClass().setAll("btn", "btn--primaire");
            return EtatVide.creer(EtatVide.Ton.NEUTRE, "fa-user-secret", "Aucun compte d'équipe",
                    "Créez le compte du réceptionniste pour lui donner accès à l'espace interne.", nouveau);
        }
        if (!terme.isEmpty()) {
            return EtatVide.creer(EtatVide.Ton.NEUTRE, "fa-search", "Aucun résultat",
                    "Aucun compte ne correspond à « " + terme + " ».",
                    EtatVide.action("Effacer la recherche", () -> {
                        recherche.effacer();
                        appliquerFiltres();
                    }));
        }
        return EtatVide.creer(EtatVide.Ton.NEUTRE, "fa-filter", "Aucun résultat",
                filtre ? "Aucun compte ne correspond à ce rôle." : "",
                EtatVide.action("Réinitialiser les filtres", () -> filtreRole.setValue(TOUS_ROLES)));
    }

    private void majIndicateurs() {
        long actifs = visibles.stream().filter(CompteAgent::estActif).count();
        long receptionnistes = visibles.stream().filter(CompteAgent::estReceptionniste).count();
        long suspendus = visibles.size() - actifs;

        kpiComptes.setText(String.valueOf(visibles.size()));
        metaComptes.setText(visibles.size() == toutes.size()
                ? "accès de l'équipe"
                : "selon les filtres · " + toutes.size() + " au total");

        kpiActifs.setText(String.valueOf(actifs));
        metaActifs.setText("peuvent se connecter");

        kpiReceptionnistes.setText(String.valueOf(receptionnistes));
        metaReceptionnistes.setText("accueil et encaissement");

        kpiSuspendus.setText(String.valueOf(suspendus));
        metaSuspendus.setText("réactivables à tout moment");
    }

    private void configurerColonnes() {
        colCompte.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue()));
        colCompte.setComparator(Comparator.comparing(CompteAgent::username,
                java.text.Collator.getInstance(Formats.FR)));
        colCompte.setCellFactory(c -> cellule(a -> {
            Label identifiant = new Label(a.username());
            identifiant.getStyleClass().add("cellule-identite__nom");
            Label detail = new Label(libelle(a.type()));
            detail.getStyleClass().add("cellule-identite__meta");
            VBox textes = new VBox(2, identifiant, detail);
            textes.setMinWidth(0);
            textes.setAlignment(Pos.CENTER_LEFT);
            HBox identite = new HBox(new Avatar(a.username(), Avatar.Taille.NORMAL, a.photo()), textes);
            identite.getStyleClass().add("cellule-identite");
            return identite;
        }));

        colRole.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue()));
        colRole.setComparator(Comparator.comparing(CompteAgent::type));
        colRole.setCellFactory(c -> cellule(a -> ton(libelle(a.type()), tonRole(a.type()))));

        colStatut.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue()));
        colStatut.setComparator(Comparator.comparing(CompteAgent::statut));
        colStatut.setCellFactory(c -> cellule(a -> ton(
                a.estActif() ? "Actif" : "Suspendu", a.estActif() ? "succes" : "neutre")));

        colConnexion.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue()));
        colConnexion.setComparator(Comparator.comparing(
                CompteAgent::derniereConnexion, Comparator.nullsLast(Comparator.naturalOrder())));
        colConnexion.setCellFactory(c -> cellule(a -> deuxLignes(
                a.derniereConnexion() == null ? "Jamais connecté"
                        : a.derniereConnexion().format(FORMAT_CONNEXION),
                a.derniereConnexion() == null
                        ? "aucune connexion enregistrée" : "dernière connexion réussie",
                null)));

        colActions.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue()));
        colActions.setCellFactory(c -> cellule(a -> {
            HBox zone = new HBox(actionsDe(a));
            zone.setAlignment(Pos.CENTER_RIGHT);
            return zone;
        }));
    }

    private Node actionsDe(CompteAgent a) {
        List<MenuItem> elements = new ArrayList<>();
        elements.add(ActionsLigne.element("Réinitialiser le mot de passe", "fa-key",
                () -> reinitialiserMotDePasse(a)));
        elements.add(ActionsLigne.separateur());
        elements.add(ActionsLigne.element(libelleBascule(a), iconeBascule(a),
                () -> basculerStatut(a)));
        return ActionsLigne.bouton("Actions pour le compte " + a.username(),
                elements.toArray(new MenuItem[0]));
    }

    private static String libelleBascule(CompteAgent a) {
        return a.estActif() ? "Suspendre le compte" : "Réactiver le compte";
    }

    private static String iconeBascule(CompteAgent a) {
        return a.estActif() ? "fa-ban" : "fa-check";
    }

    private static Label ton(String texte, String ton) {
        Label pave = new Label(texte);
        pave.getStyleClass().addAll("badge", "badge--" + ton);
        return pave;
    }

    private static String tonRole(String type) {
        if ("ADMINISTRATEUR".equalsIgnoreCase(type)) {
            return "alerte";
        }
        if ("COACH".equalsIgnoreCase(type)) {
            return "primaire";
        }
        if ("RECEPTIONNISTE".equalsIgnoreCase(type)) {
            return "info";
        }
        return "neutre";
    }

    private <T> TableCell<CompteAgent, T> cellule(Function<CompteAgent, Node> rendu) {
        return new TableCell<>() {
            @Override
            protected void updateItem(T valeur, boolean vide) {
                super.updateItem(valeur, vide);
                setText(null);
                CompteAgent a = vide || getTableRow() == null ? null : getTableRow().getItem();
                setGraphic(a == null ? null : rendu.apply(a));
            }
        };
    }

    private static VBox deuxLignes(String valeur, String precision, String tonPrecision) {
        Label haut = new Label(valeur);
        haut.getStyleClass().add("cellule-double__valeur");
        Label bas = new Label(precision);
        bas.getStyleClass().add("cellule-double__precision");
        if (tonPrecision != null) {
            bas.getStyleClass().add("cellule-double__precision--" + tonPrecision);
        }
        VBox bloc = new VBox(haut, bas);
        bloc.getStyleClass().add("cellule-double");
        bloc.setMinWidth(0);
        return bloc;
    }

    @FXML
    private void onNouveauCompte(ActionEvent event) {
        if (shell != null) {
            shell.ouvrirEcran("ajouter-utilisateur", "Nouveau compte");
        }
    }

    @FXML
    private void onActualiser(ActionEvent event) {
        charger();
    }

    private void reinitialiserMotDePasse(CompteAgent a) {
        Node source = tableComptes;
        if (!Dialogue.confirmer(source, Dialogue.Ton.NEUTRE,
                "Réinitialiser le mot de passe ?",
                "Un mot de passe temporaire sera généré pour le compte " + a.username()
                        + " et copié dans le presse-papiers. Communiquez-le à la personne : "
                        + "elle pourra l'utiliser telle quelle.",
                "Générer le mot de passe", "Annuler")) {
            return;
        }

        String temporaire = motDePasseTemporaire();
        Task<Void> tache = new Task<>() {
            @Override
            protected Void call() {
                utilisateurDAO.changerMotDePasse(a.id(),
                        com.sallesport.security.PasswordService.hacher(temporaire));
                return null;
            }
        };
        tache.setOnSucceeded(e -> {
            ClipboardContent contenu = new ClipboardContent();
            contenu.putString(temporaire);
            Clipboard.getSystemClipboard().setContent(contenu);
            Dialogue.confirmer(source, Dialogue.Ton.NEUTRE,
                    "Mot de passe temporaire",
                    "Copié dans le presse-papiers : " + temporaire + ". Transmettez-le à "
                            + a.username() + " ; il sera conservé tel quel jusqu'à la prochaine "
                            + "réinitialisation.",
                    "J'ai noté", "Fermer");
            Toast.succes(source, "Mot de passe réinitialisé pour " + a.username() + ".");
        });
        tache.setOnFailed(e -> Toast.erreur(source,
                "La réinitialisation a échoué. La base de données ne répond pas."));
        Thread fil = new Thread(tache, "gymfit-reset-mot-de-passe");
        fil.setDaemon(true);
        fil.start();
    }

    private void basculerStatut(CompteAgent a) {
        Node source = tableComptes;
        boolean suspension = a.estActif();

        if (suspension && estDernierAdministrateurActif(a)) {
            Dialogue.confirmer(source, Dialogue.Ton.DANGER,
                    "Dernier administrateur actif",
                    "Suspendre ce compte laisserait la salle sans aucun administrateur "
                            + "connecté. Créez d'abord un autre compte administrateur.",
                    "Compris", "Annuler");
            return;
        }
        if (SessionManager.estConnecte()
                && SessionManager.getUtilisateur().id() == a.id()
                && suspension) {
            Dialogue.confirmer(source, Dialogue.Ton.DANGER,
                    "Votre propre compte",
                    "Vous êtes connecté sur ce compte : sa suspension coupera votre accès "
                            + "immédiatement.",
                    "Suspendre quand même", "Annuler");
            return;
        }

        String nouveauStatut = suspension ? INACTIF : ACTIF;
        if (suspension && !Dialogue.confirmer(source, Dialogue.Ton.DANGER,
                "Suspendre le compte ?",
                "Le compte " + a.username() + " ne pourra plus se connecter. Rien n'est "
                        + "supprimé : la réactivation restaure l'accès tel quel.",
                "Suspendre le compte", "Annuler")) {
            return;
        }

        Task<Void> tache = new Task<>() {
            @Override
            protected Void call() {
                utilisateurDAO.changerStatut(a.id(), nouveauStatut);
                return null;
            }
        };
        tache.setOnSucceeded(e -> {
            Toast.succes(source, suspension
                    ? "Compte " + a.username() + " suspendu."
                    : "Compte " + a.username() + " réactivé.");
            charger();
        });
        tache.setOnFailed(e -> Toast.erreur(source,
                "Le statut n'a pas pu être modifié. La base de données ne répond pas."));
        Thread fil = new Thread(tache, "gymfit-bascule-statut");
        fil.setDaemon(true);
        fil.start();
    }

    private boolean estDernierAdministrateurActif(CompteAgent a) {
        return "ADMINISTRATEUR".equalsIgnoreCase(a.type())
                && a.estActif()
                && toutes.stream()
                        .filter(x -> "ADMINISTRATEUR".equalsIgnoreCase(x.type()))
                        .filter(CompteAgent::estActif)
                        .count() <= 1;
    }

    private static String motDePasseTemporaire() {
        String alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789";
        java.security.SecureRandom aleatoire = new java.security.SecureRandom();
        StringBuilder sb = new StringBuilder(10);
        for (int i = 0; i < 10; i++) {
            sb.append(alphabet.charAt(aleatoire.nextInt(alphabet.length())));
        }
        return sb.toString();
    }


    private static String libelle(String code) {
        return LIBELLES.getOrDefault(code, code);
    }

    private static String code(String libelleAffiche) {
        return LIBELLES.entrySet().stream()
                .filter(e -> e.getValue().equals(libelleAffiche))
                .map(Map.Entry::getKey)
                .findFirst()
                .orElse(libelleAffiche);
    }
}
