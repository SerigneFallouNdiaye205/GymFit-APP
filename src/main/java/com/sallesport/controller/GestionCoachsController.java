package com.sallesport.controller;

import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.text.Collator;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.ResourceBundle;
import java.util.function.Function;

import com.sallesport.dao.CoachDAO;
import com.sallesport.dao.SeanceDAO;
import com.sallesport.model.Coach;
import com.sallesport.model.LigneSeance;
import com.sallesport.shell.ShellController;
import com.sallesport.shell.VueGymFit;
import com.sallesport.ui.data.ActionsLigne;
import com.sallesport.ui.data.Avatar;
import com.sallesport.ui.data.BadgeStatut;
import com.sallesport.ui.data.BarrePagination;
import com.sallesport.ui.data.EtatVide;
import com.sallesport.ui.data.Statuts;
import com.sallesport.ui.form.ChampRecherche;
import com.sallesport.ui.form.Selects;
import com.sallesport.ui.format.Formats;
import com.sallesport.ui.overlay.Dialogue;
import com.sallesport.ui.overlay.PanneauLateral;
import com.sallesport.ui.overlay.Toast;
import com.sallesport.util.ConnexionBD;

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
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Window;


public class GestionCoachsController implements Initializable, VueGymFit {

    public record Ligne(Coach coach, List<LigneSeance> seances) {
        String nom() {
            return Formats.nomComplet(coach.getPrenom(), coach.getNom());
        }

        long seancesCeMois() {
            return seances.stream()
                    .filter(s -> !s.isAnnulee())
                    .filter(s -> s.getDateSeance() != null && memeMois(s.getDateSeance(), LocalDate.now()))
                    .count();
        }

        long inscritsCeMois() {
            return seances.stream()
                    .filter(s -> !s.isAnnulee())
                    .filter(s -> s.getDateSeance() != null && memeMois(s.getDateSeance(), LocalDate.now()))
                    .mapToLong(LigneSeance::getInscrits)
                    .sum();
        }

        List<LigneSeance> prochaines(int maximum) {
            LocalDate aujourdhui = LocalDate.now();
            return seances.stream()
                    .filter(s -> !s.isAnnulee())
                    .filter(s -> s.getDateSeance() != null && !s.getDateSeance().isBefore(aujourdhui))
                    .sorted(Comparator.comparing(LigneSeance::getDateSeance)
                            .thenComparing(LigneSeance::getHeureDebut))
                    .limit(maximum)
                    .toList();
        }

        private static boolean memeMois(LocalDate jour, LocalDate reference) {
            return jour.getMonth() == reference.getMonth() && jour.getYear() == reference.getYear();
        }
    }

    private static final String DISPONIBLE = "DISPONIBLE";
    private static final String INDISPONIBLE = "INDISPONIBLE";

    private static final String TOUS_SPECIALITES = "Toutes les spécialités";
    private static final String TOUTES_DISPONIBILITES = "Toutes les disponibilités";

    private static final double HAUTEUR_LIGNE = 64;

    private static final int SEANCES_DANS_LA_FICHE = 5;

    @FXML private ChampRecherche recherche;
    @FXML private ComboBox<String> filtreSpecialite;
    @FXML private ComboBox<String> filtreDisponibilite;
    @FXML private Label labelCompte;
    @FXML private StackPane zoneTableau;
    @FXML private TableView<Ligne> tableCoachs;
    @FXML private TableColumn<Ligne, String> colCoach;
    @FXML private TableColumn<Ligne, Ligne> colContact;
    @FXML private TableColumn<Ligne, Long> colSeances;
    @FXML private TableColumn<Ligne, String> colDisponibilite;
    @FXML private TableColumn<Ligne, Double> colSalaire;
    @FXML private TableColumn<Ligne, Ligne> colActions;
    @FXML private BarrePagination pagination;
    @FXML private Button boutonExporter;
    @FXML private Button boutonNouveau;
    @FXML private Label kpiCoachs;
    @FXML private Label metaCoachs;
    @FXML private Label kpiDisponibles;
    @FXML private Label metaDisponibles;
    @FXML private Label kpiSeances;
    @FXML private Label metaSeances;
    @FXML private Label kpiMasseSalariale;
    @FXML private Label metaMasseSalariale;

    private final CoachDAO coachDAO = new CoachDAO();
    private final SeanceDAO seanceDAO = new SeanceDAO();

    private final List<Ligne> toutes = new ArrayList<>();
    private List<Ligne> filtrees = List.of();
    private final ObservableList<Ligne> page = FXCollections.observableArrayList();
    private boolean triEnCours;

    private PanneauLateral panneauOuvert;
    private ShellController shell;

    @FXML
    private com.sallesport.ui.data.BoutonRetour boutonRetour;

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

        tableCoachs.setItems(page);
        tableCoachs.setFixedCellSize(HAUTEUR_LIGNE);
        tableCoachs.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        // Le tri porte sur toute la liste filtree : trier la seule page
        // affichee donnerait un ordre faux des qu'il y a deux pages.
        tableCoachs.setSortPolicy(t -> {
            if (!triEnCours) {
                afficherPage();
            }
            return true;
        });
        tableCoachs.setRowFactory(t -> {
            TableRow<Ligne> ligne = new TableRow<>();
            ligne.setOnMouseClicked(e -> {
                if (e.getButton() == MouseButton.PRIMARY && !ligne.isEmpty()) {
                    ouvrirFiche(ligne.getItem());
                }
            });
            return ligne;
        });
        tableCoachs.setOnKeyPressed(e -> {
            Ligne choisie = tableCoachs.getSelectionModel().getSelectedItem();
            if (e.getCode() == KeyCode.ENTER && choisie != null) {
                ouvrirFiche(choisie);
                e.consume();
            }
        });
        // Responsive : on priorise, on ne reduit pas tout jusqu'a l'illisible.
        tableCoachs.widthProperty().addListener((o, a, largeur) -> {
            colContact.setVisible(largeur.doubleValue() >= 1050);
            colSalaire.setVisible(largeur.doubleValue() >= 820);
        });

        filtreSpecialite.getItems().setAll(TOUS_SPECIALITES);
        Selects.configurer(filtreSpecialite, Function.identity());
        filtreSpecialite.setValue(TOUS_SPECIALITES);

        filtreDisponibilite.getItems().setAll(TOUTES_DISPONIBILITES,
                Statuts.rendu(DISPONIBLE).libelle(), Statuts.rendu(INDISPONIBLE).libelle());
        Selects.configurer(filtreDisponibilite, Function.identity());
        filtreDisponibilite.setValue(TOUTES_DISPONIBILITES);

        filtreSpecialite.valueProperty().addListener(o -> appliquerFiltres());
        filtreDisponibilite.valueProperty().addListener(o -> appliquerFiltres());
        recherche.setOnRecherche(t -> appliquerFiltres());
        pagination.setOnChangement(this::afficherPage);

        charger();
    }


    private void configurerColonnes() {
        Collator alphabetique = Collator.getInstance(Formats.FR);
        alphabetique.setStrength(Collator.PRIMARY);

        colCoach.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().nom()));
        colCoach.setComparator(alphabetique::compare);
        colCoach.setCellFactory(c -> cellule(l -> {
            Label nom = new Label(l.nom());
            nom.getStyleClass().add("cellule-identite__nom");
            String specialite = l.coach().getSpecialite();
            Label detail = new Label(specialite == null || specialite.isBlank()
                    ? "Spécialité non renseignée" : specialite);
            detail.getStyleClass().add("cellule-identite__meta");
            VBox textes = new VBox(2, nom, detail);
            textes.setMinWidth(0);
            textes.setAlignment(Pos.CENTER_LEFT);
            HBox identite = new HBox(new Avatar(l.nom(), Avatar.Taille.NORMAL, null), textes);
            identite.getStyleClass().add("cellule-identite");
            return identite;
        }));

        colContact.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue()));
        colContact.setComparator(Comparator.comparing(
                l -> l.coach().getTelephone() == null ? "" : l.coach().getTelephone(), alphabetique::compare));
        colContact.setCellFactory(c -> cellule(l -> deuxLignes(
                l.coach().getTelephone() == null || l.coach().getTelephone().isBlank()
                        ? Formats.VIDE : l.coach().getTelephone(),
                l.coach().getEmail() == null || l.coach().getEmail().isBlank()
                        ? "Aucun e-mail" : l.coach().getEmail(),
                null)));

        colSeances.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().seancesCeMois()));
        colSeances.setComparator(Comparator.nullsLast(Comparator.naturalOrder()));
        colSeances.setCellFactory(c -> new TableCell<>() {
            @Override
            protected void updateItem(Long item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                } else {
                    long inscrits = getTableRow() == null || getTableRow().getItem() == null
                            ? 0 : getTableRow().getItem().inscritsCeMois();
                    setText(item + (item > 1 ? " séances" : " séance")
                            + " · " + inscrits + (inscrits > 1 ? " inscrits" : " inscrit"));
                }
            }
        });

        colDisponibilite.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().coach().getDisponibilite()));
        colDisponibilite.setCellFactory(c -> cellule(l -> new BadgeStatut(l.coach().getDisponibilite())));

        colSalaire.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().coach().getSalaire()));
        colSalaire.setComparator(Comparator.nullsLast(Comparator.naturalOrder()));
        colSalaire.setCellFactory(c -> new TableCell<>() {
            @Override
            protected void updateItem(Double item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    getStyleClass().remove("montant");
                } else {
                    if (!getStyleClass().contains("montant")) {
                        getStyleClass().add("montant");
                    }
                    setText(Formats.montant(item));
                }
            }
        });

        colActions.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue()));
        colActions.setCellFactory(c -> cellule(l -> {
            HBox zone = new HBox(actionsDe(l));
            zone.setAlignment(Pos.CENTER_RIGHT);
            return zone;
        }));
    }

    private Node actionsDe(Ligne l) {
        List<javafx.scene.control.MenuItem> elements = new ArrayList<>();
        elements.add(ActionsLigne.element("Voir le détail", "fa-id-card-o", () -> ouvrirFiche(l)));
        elements.add(ActionsLigne.separateur());
        elements.add(ActionsLigne.element("Modifier", "fa-pencil", () -> modifier(l)));
        elements.add(ActionsLigne.element(libelleBascule(l), iconeBascule(l), () -> basculerDisponibilite(l)));
        elements.add(ActionsLigne.separateur());
        elements.add(ActionsLigne.danger("Supprimer", "fa-trash-o", () -> supprimer(l)));
        return ActionsLigne.bouton("Actions pour le coach " + l.nom(),
                elements.toArray(new javafx.scene.control.MenuItem[0]));
    }

    private static String libelleBascule(Ligne l) {
        return estIndisponible(l.coach()) ? "Marquer disponible" : "Marquer indisponible";
    }

    private static String iconeBascule(Ligne l) {
        return estIndisponible(l.coach()) ? "fa-check" : "fa-times";
    }

    private <T> TableCell<Ligne, T> cellule(Function<Ligne, Node> rendu) {
        return new TableCell<>() {
            @Override
            protected void updateItem(T valeur, boolean vide) {
                super.updateItem(valeur, vide);
                setText(null);
                Ligne l = vide || getTableRow() == null ? null : getTableRow().getItem();
                setGraphic(l == null ? null : rendu.apply(l));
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

    private static boolean estDisponible(Coach c) {
        return DISPONIBLE.equalsIgnoreCase(c.getDisponibilite());
    }

    private static boolean estIndisponible(Coach c) {
        return INDISPONIBLE.equalsIgnoreCase(c.getDisponibilite());
    }


    private void charger() {
        Node squelette = EtatVide.squeletteTableau(6, 2.6, 2.3, 1.6, 1.4, 1.4, 0.64);
        tableCoachs.setVisible(false);
        zoneTableau.getChildren().removeIf(n -> n != tableCoachs);
        zoneTableau.getChildren().add(squelette);
        labelCompte.setText("Chargement…");

        Task<List<Ligne>> tache = new Task<>() {
            @Override
            protected List<Ligne> call() {
                List<Coach> coachs = coachDAO.listerTout();
                // Une seule lecture du planning : les seances sont regroupees par
                // coach en memoire, sans requete par ligne.
                Map<Integer, List<LigneSeance>> seancesParCoach = new HashMap<>();
                for (LigneSeance s : seanceDAO.listerPlanning()) {
                    seancesParCoach.computeIfAbsent(s.getCoachId(), k -> new ArrayList<>()).add(s);
                }
                if (coachs.isEmpty() && seancesParCoach.isEmpty() && !ConnexionBD.baseJoignable()) {
                    throw new IllegalStateException("Base de données injoignable");
                }
                List<Ligne> lignes = new ArrayList<>();
                for (Coach c : coachs) {
                    lignes.add(new Ligne(c, seancesParCoach.getOrDefault(c.getId(), List.of())));
                }
                return lignes;
            }
        };
        tache.setOnSucceeded(e -> {
            zoneTableau.getChildren().remove(squelette);
            tableCoachs.setVisible(true);
            toutes.clear();
            toutes.addAll(tache.getValue());
            majFiltreSpecialites();
            appliquerFiltres();
        });
        tache.setOnFailed(e -> {
            zoneTableau.getChildren().remove(squelette);
            labelCompte.setText("");
            zoneTableau.getChildren().add(EtatVide.creer(EtatVide.Ton.ERREUR, "fa-plug",
                    "Impossible de charger les coachs",
                    "La base de données ne répond pas. Vérifiez que le service MySQL est démarré.",
                    EtatVide.action("Réessayer", this::charger)));
        });
        Thread fil = new Thread(tache, "gymfit-chargement-coachs");
        fil.setDaemon(true);
        fil.start();
    }

    private void majFiltreSpecialites() {
        String conserve = filtreSpecialite.getValue();
        List<String> specialites = toutes.stream()
                .map(l -> l.coach().getSpecialite())
                .filter(s -> s != null && !s.isBlank())
                .map(String::trim)
                .distinct()
                .sorted(Collator.getInstance(Formats.FR))
                .toList();
        filtreSpecialite.getItems().setAll(TOUS_SPECIALITES);
        filtreSpecialite.getItems().addAll(specialites);
        filtreSpecialite.setValue(specialites.contains(conserve) ? conserve : TOUS_SPECIALITES);
    }

    private void appliquerFiltres() {
        String terme = recherche.getTexte() == null ? "" : recherche.getTexte().trim();
        String specialiteChoisie = TOUS_SPECIALITES.equals(filtreSpecialite.getValue())
                ? null : filtreSpecialite.getValue();
        String disponibiliteChoisie = TOUTES_DISPONIBILITES.equals(filtreDisponibilite.getValue())
                ? null : codeDisponibilite(filtreDisponibilite.getValue());

        List<Ligne> resultat = new ArrayList<>();
        for (Ligne l : toutes) {
            Coach c = l.coach();
            if (specialiteChoisie != null
                    && !specialiteChoisie.equalsIgnoreCase(nvl(c.getSpecialite()))) {
                continue;
            }
            if (disponibiliteChoisie != null
                    && !disponibiliteChoisie.equalsIgnoreCase(nvl(c.getDisponibilite()))) {
                continue;
            }
            String texte = l.nom()
                    + " " + nvl(c.getSpecialite())
                    + " " + nvl(c.getTelephone())
                    + " " + nvl(c.getEmail())
                    + " " + nvl(c.getDisponibilite());
            if (Formats.correspond(texte, terme)) {
                resultat.add(l);
            }
        }
        filtrees = resultat;
        pagination.setTotal(filtrees.size());
        pagination.allerA(0);
        afficherPage();

        boolean filtre = !terme.isEmpty() || specialiteChoisie != null || disponibiliteChoisie != null;
        labelCompte.setText(resumeCompte(filtre));
        tableCoachs.setPlaceholder(etatVide(terme, filtre));
        majIndicateurs();
    }

    private static String codeDisponibilite(String libelle) {
        return INDISPONIBLE.equalsIgnoreCase(libelle) ? INDISPONIBLE : DISPONIBLE;
    }

    private static String nvl(String valeur) {
        return valeur == null ? "" : valeur;
    }

    private String resumeCompte(boolean filtre) {
        if (filtre) {
            return filtrees.size() + " sur " + toutes.size()
                    + (toutes.size() > 1 ? " coachs" : " coach");
        }
        long disponibles = toutes.stream().filter(l -> estDisponible(l.coach())).count();
        return toutes.size() + (toutes.size() > 1 ? " coachs" : " coach")
                + " · " + disponibles + " disponible" + (disponibles > 1 ? "s" : "");
    }

    private void afficherPage() {
        triEnCours = true;
        List<Ligne> triees = new ArrayList<>(filtrees);
        Comparator<Ligne> ordre = tableCoachs.getComparator();
        if (ordre != null) {
            triees.sort(ordre);
        }
        int debut = Math.min(pagination.getDebut(), triees.size());
        int fin = Math.min(triees.size(), debut + pagination.getTaillePage());
        page.setAll(triees.subList(debut, fin));
        triEnCours = false;
    }

    private Node etatVide(String terme, boolean filtre) {
        if (toutes.isEmpty()) {
            Button nouveau = EtatVide.action("Ajouter un coach", () -> onNouveauCoach(null));
            nouveau.getStyleClass().setAll("btn", "btn--primaire");
            return EtatVide.creer(EtatVide.Ton.NEUTRE, "fa-user-md", "Aucun coach",
                    "Ajoutez un coach pour encadrer les séances et suivre sa charge.", nouveau);
        }
        if (!terme.isEmpty()) {
            return EtatVide.creer(EtatVide.Ton.NEUTRE, "fa-search", "Aucun résultat",
                    "Aucun coach ne correspond à « " + terme + " ».",
                    EtatVide.action("Effacer la recherche", () -> {
                        recherche.effacer();
                        appliquerFiltres();
                    }));
        }
        return EtatVide.creer(EtatVide.Ton.NEUTRE, "fa-filter", "Aucun résultat",
                filtre ? "Aucun coach ne correspond à ce filtre." : "",
                EtatVide.action("Réinitialiser les filtres", () -> {
                    filtreSpecialite.setValue(TOUS_SPECIALITES);
                    filtreDisponibilite.setValue(TOUTES_DISPONIBILITES);
                }));
    }

    private void majIndicateurs() {
        long disponibles = filtrees.stream().filter(l -> estDisponible(l.coach())).count();
        long seances = filtrees.stream().mapToLong(Ligne::seancesCeMois).sum();
        double masse = filtrees.stream().mapToDouble(l -> l.coach().getSalaire()).sum();

        kpiCoachs.setText(String.valueOf(filtrees.size()));
        metaCoachs.setText(filtrees.size() == toutes.size()
                ? "encadrement total"
                : "selon les filtres · " + toutes.size() + " au total");

        kpiDisponibles.setText(String.valueOf(disponibles));
        metaDisponibles.setText("prêts à encadrer");

        kpiSeances.setText(String.valueOf(seances));
        metaSeances.setText("au calendrier ce mois-ci");

        kpiMasseSalariale.setText(montantCompact(masse));
        metaMasseSalariale.setText(Formats.DEVISE + " · mensuelle, selon les filtres");
    }

    private static String montantCompact(double montant) {
        return String.format("%,.0f", montant).replace(',', ' ');
    }


    @FXML
    private void onNouveauCoach(ActionEvent event) {
        fermerPanneau();
        if (shell != null) {
            shell.ouvrirEcran("ajouter-coach", "Nouveau coach");
        }
    }

    @FXML
    private void onExporter(ActionEvent event) {
        if (filtrees.isEmpty()) {
            Toast.info(boutonExporter, "Aucun coach à exporter avec ces filtres.");
            return;
        }
        FileChooser choix = new FileChooser();
        choix.setTitle("Exporter les coachs");
        choix.getExtensionFilters().add(new FileChooser.ExtensionFilter("Fichier CSV (*.csv)", "*.csv"));
        choix.setInitialFileName("coachs-" + LocalDate.now() + ".csv");
        Window fenetre = boutonExporter.getScene() == null ? null : boutonExporter.getScene().getWindow();
        File fichier = choix.showSaveDialog(fenetre);
        if (fichier == null) {
            return;
        }
        String contenu = construireCsv(filtrees);
        int nombre = filtrees.size();
        Task<Void> tache = new Task<>() {
            @Override
            protected Void call() throws IOException {
                Files.writeString(fichier.toPath(), contenu, StandardCharsets.UTF_8);
                return null;
            }
        };
        tache.setOnSucceeded(e -> Toast.succes(boutonExporter,
                nombre + (nombre > 1 ? " coachs exportés vers " : " coach exporté vers ")
                        + fichier.getName() + "."));
        tache.setOnFailed(e -> Toast.erreur(boutonExporter,
                "Export impossible : le fichier n'a pas pu être écrit."));
        Thread fil = new Thread(tache, "gymfit-export-coachs");
        fil.setDaemon(true);
        fil.start();
    }

    private static String construireCsv(List<Ligne> lignes) {
        StringBuilder sb = new StringBuilder();
        sb.append('\uFEFF');
        sb.append("Nom;Prénom;Téléphone;E-mail;Spécialité;Disponibilité;Salaire mensuel FCFA;"
                + "Séances ce mois;Inscrits ce mois\n");
        for (Ligne l : lignes) {
            Coach c = l.coach();
            sb.append(csv(c.getNom())).append(';')
                    .append(csv(c.getPrenom())).append(';')
                    .append(csv(c.getTelephone())).append(';')
                    .append(csv(c.getEmail())).append(';')
                    .append(csv(c.getSpecialite())).append(';')
                    .append(csv(Statuts.rendu(c.getDisponibilite()).libelle())).append(';')
                    .append(csv(String.format(Locale.ROOT, "%.0f", c.getSalaire()))).append(';')
                    .append(l.seancesCeMois()).append(';')
                    .append(l.inscritsCeMois())
                    .append('\n');
        }
        return sb.toString();
    }

    private static String csv(String valeur) {
        if (valeur == null) {
            return "";
        }
        String propre = valeur.replace('\n', ' ').replace('\r', ' ');
        return propre.contains(";") || propre.contains("\"")
                ? "\"" + propre.replace("\"", "\"\"") + "\""
                : propre;
    }

    private void modifier(Ligne l) {
        fermerPanneau();
        if (shell != null) {
            shell.ouvrirEcran("ajouter-coach", "Modifier le coach " + l.nom(),
                    new AjouterCoachController.Donnee(AjouterCoachController.Mode.MODIFIER, l.coach()));
        }
    }

    private void basculerDisponibilite(Ligne l) {
        Coach c = l.coach();
        String suivant = estIndisponible(c) ? DISPONIBLE : INDISPONIBLE;
        Task<Boolean> tache = new Task<>() {
            @Override
            protected Boolean call() {
                return coachDAO.changerDisponibilite(c.getId(), suivant);
            }
        };
        tache.setOnSucceeded(e -> {
            if (Boolean.TRUE.equals(tache.getValue())) {
                Toast.succes(tableCoachs, l.nom() + " est désormais "
                        + Statuts.rendu(suivant).libelle().toLowerCase(Locale.ROOT) + ".");
                fermerPanneau();
                charger();
            } else {
                Toast.erreur(tableCoachs,
                        "Changement impossible : la base de données a refusé l'opération.");
            }
        });
        tache.setOnFailed(e -> Toast.erreur(tableCoachs,
                "Changement impossible : la base de données ne répond pas."));
        Thread fil = new Thread(tache, "gymfit-disponibilite-coach");
        fil.setDaemon(true);
        fil.start();
    }

    private void supprimer(Ligne l) {
        // On dit pourquoi c'est bloque, et quoi faire ; jamais un refus muet.
        Task<String> rechercheDeMotif = new Task<>() {
            @Override
            protected String call() {
                return coachDAO.suppressionBloquee(l.coach().getId());
            }
        };
        rechercheDeMotif.setOnSucceeded(e -> {
            String motif = rechercheDeMotif.getValue();
            if (motif != null) {
                Dialogue.confirmer(tableCoachs, Dialogue.Ton.DANGER,
                        "Suppression impossible pour l'instant",
                        motif, "Compris", null);
                return;
            }
            boolean confirme = Dialogue.confirmer(tableCoachs, Dialogue.Ton.DANGER,
                    "Supprimer le coach " + l.nom() + " ?",
                    "La fiche sera définitivement supprimée. Cette action est irréversible.",
                    "Supprimer le coach", "Annuler");
            if (confirme) {
                executerSuppression(l);
            }
        });
        rechercheDeMotif.setOnFailed(e -> Toast.erreur(tableCoachs,
                "Suppression impossible : la base de données ne répond pas."));
        Thread fil = new Thread(rechercheDeMotif, "gymfit-controle-suppression-coach");
        fil.setDaemon(true);
        fil.start();
    }

    private void executerSuppression(Ligne l) {
        Task<Boolean> tache = new Task<>() {
            @Override
            protected Boolean call() {
                return coachDAO.supprimer(l.coach().getId());
            }
        };
        tache.setOnSucceeded(e -> {
            if (Boolean.TRUE.equals(tache.getValue())) {
                Toast.succes(tableCoachs, "Le coach " + l.nom() + " a été supprimé.");
                fermerPanneau();
                charger();
            } else {
                Toast.erreur(tableCoachs,
                        "Suppression refusée : des séances ou un compte sont encore rattachés à ce coach.");
            }
        });
        tache.setOnFailed(e -> Toast.erreur(tableCoachs,
                "Suppression impossible : la base de données ne répond pas."));
        Thread fil = new Thread(tache, "gymfit-suppression-coach");
        fil.setDaemon(true);
        fil.start();
    }

    private void fermerPanneau() {
        if (panneauOuvert != null) {
            panneauOuvert.fermer();
            panneauOuvert = null;
        }
    }

    private void ouvrirFiche(Ligne l) {
        Coach c = l.coach();
        PanneauLateral panneau = new PanneauLateral("Coach");

        Label nom = new Label(l.nom());
        nom.getStyleClass().add("fiche__nom");
        nom.setWrapText(true);
        String specialite = c.getSpecialite();
        Label meta = new Label(specialite == null || specialite.isBlank()
                ? "Spécialité non renseignée" : specialite);
        meta.getStyleClass().add("fiche__meta");
        VBox textes = new VBox(4, nom, meta, new HBox(new BadgeStatut(c.getDisponibilite())));
        HBox identite = new HBox(new Avatar(l.nom(), Avatar.Taille.GRAND, null), textes);
        identite.getStyleClass().add("fiche__identite");
        panneau.setEntete(identite);

        VBox fiche = new VBox(
                section("ENCADREMENT", blocEncadrement(l)),
                section("RÉMUNÉRATION", blocRemuneration(l)),
                section("ACTIVITÉ CE MOIS", blocActivite(l)),
                section("PROCHAINES SÉANCES", prochainesSeances(l)));
        fiche.getStyleClass().add("fiche");
        panneau.setCorps(fiche);

        Button supprimerBouton = new Button("Supprimer");
        supprimerBouton.getStyleClass().addAll("btn", "btn--danger-doux");
        supprimerBouton.setOnAction(e -> supprimer(l));
        Button modifierBouton = new Button("Modifier");
        modifierBouton.getStyleClass().addAll("btn", "btn--secondaire");
        modifierBouton.setOnAction(e -> modifier(l));
        Button basculerBouton = new Button(libelleBascule(l));
        basculerBouton.getStyleClass().addAll("btn", "btn--primaire");
        basculerBouton.setOnAction(e -> basculerDisponibilite(l));
        panneau.setPied(supprimerBouton, modifierBouton, basculerBouton);
        panneau.setOnFerme(() -> panneauOuvert = null);

        panneauOuvert = panneau;
        if (shell != null) {
            shell.afficherPanneau(panneau);
        } else {
            panneau.ouvrir(zoneTableau);
        }
    }

    private static VBox section(String titre, Node contenu) {
        Label t = new Label(titre);
        t.getStyleClass().add("fiche__titre-section");
        VBox s = new VBox(t, contenu);
        s.getStyleClass().add("fiche__section");
        return s;
    }

    private static Node blocEncadrement(Ligne l) {
        Coach c = l.coach();
        GridPane grille = new GridPane();
        grille.getStyleClass().add("grille-infos");
        ligneInfo(grille, 0, "Spécialité", c.getSpecialite());
        ligneInfo(grille, 1, "Téléphone", c.getTelephone());
        ligneInfo(grille, 2, "E-mail", c.getEmail());
        ligneInfo(grille, 3, "Disponibilité", Statuts.rendu(c.getDisponibilite()).libelle());
        VBox encadre = new VBox(new BadgeStatut(c.getDisponibilite()), grille);
        encadre.getStyleClass().add("fiche__encadre");
        return encadre;
    }

    private static Node blocRemuneration(Ligne l) {
        double salaire = l.coach().getSalaire();
        Label montant = new Label(Formats.montant(salaire));
        montant.getStyleClass().add("fiche__valeur-forte");
        Label precision = new Label(salaire <= 0
                ? "Aucune rémunération enregistrée."
                : "Rémunération mensuelle déclarée.");
        precision.getStyleClass().add("fiche__meta");
        VBox encadre = new VBox(montant, precision);
        encadre.getStyleClass().add("fiche__encadre");
        return encadre;
    }

    private static Node blocActivite(Ligne l) {
        long seances = l.seancesCeMois();
        long inscrits = l.inscritsCeMois();
        Label total = new Label(seances + (seances > 1 ? " séances" : " séance")
                + " · " + inscrits + (inscrits > 1 ? " inscrits" : " inscrit"));
        total.getStyleClass().add("fiche__valeur-forte");
        Label precision = new Label(seances == 0
                ? "Rien au calendrier ce mois-ci."
                : "Sur les séances non annulées de " + moisCourant() + ".");
        precision.getStyleClass().add("fiche__meta");
        VBox encadre = new VBox(total, precision);
        encadre.getStyleClass().add("fiche__encadre");
        return encadre;
    }

    private static String moisCourant() {
        return Formats.DATE_LONGUE.format(LocalDate.now().withDayOfMonth(1))
                .replace("1 ", "").trim();
    }

    private Node prochainesSeances(Ligne l) {
        List<LigneSeance> prochaines = l.prochaines(SEANCES_DANS_LA_FICHE);
        if (prochaines.isEmpty()) {
            return texteVide("Aucune séance à venir pour ce coach.");
        }
        VBox liste = new VBox(4);
        for (LigneSeance s : prochaines) {
            Label quand = new Label(Formats.dateRelative(
                    s.getDateSeance() == null ? null
                            : s.getDateSeance().atTime(s.getHeureDebut()), LocalDateTime.now()));
            quand.getStyleClass().add("info__valeur");
            Label nom = new Label(s.getNom() + (s.getSalle() == null || s.getSalle().isBlank()
                    ? "" : " · " + s.getSalle()));
            nom.getStyleClass().add("fiche__meta");
            Region pousse = new Region();
            HBox.setHgrow(pousse, Priority.ALWAYS);
            Label places = new Label(s.getInscrits() + "/" + s.getCapacite());
            places.getStyleClass().add("montant");
            HBox ligne = new HBox(new VBox(2, quand, nom), pousse, places);
            ligne.setAlignment(Pos.CENTER_LEFT);
            ligne.getStyleClass().add("fiche__ligne");
            liste.getChildren().add(ligne);
        }
        if (l.seances().size() > SEANCES_DANS_LA_FICHE) {
            Label suite = new Label("Et " + (l.seances().size() - SEANCES_DANS_LA_FICHE)
                    + " autre(s) séance(s) déjà planifiée(s).");
            suite.getStyleClass().add("fiche__meta");
            suite.setWrapText(true);
            liste.getChildren().add(suite);
        }
        return liste;
    }

    private static void ligneInfo(GridPane grille, int rang, String libelle, String valeur) {
        Label l = new Label(libelle);
        l.getStyleClass().add("info__label");
        l.setMinWidth(110);
        Label v = new Label(valeur == null || valeur.isBlank() ? Formats.VIDE : valeur);
        v.getStyleClass().add("info__valeur");
        v.setWrapText(true);
        grille.addRow(rang, l, v);
    }

    private static Label texteVide(String message) {
        Label vide = new Label(message);
        vide.getStyleClass().add("fiche__vide");
        vide.setWrapText(true);
        return vide;
    }
}
