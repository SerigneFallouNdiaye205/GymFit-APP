package com.sallesport.controller;

import com.sallesport.dao.ParcoursMembreService;
import com.sallesport.dao.SeanceDAO;
import com.sallesport.dao.SeanceDAO.Participant;
import com.sallesport.exception.AppException;
import com.sallesport.model.LigneSeance;
import com.sallesport.model.ParcoursMembre;
import com.sallesport.shell.ShellController;
import com.sallesport.shell.VueGymFit;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

public class DashboardCoachController implements VueGymFit {

    private static final DateTimeFormatter DATE_JOUR =
            DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.FRENCH);

    @FXML private Label dateJour;
    @FXML private Label messageCompte;
    @FXML private Label kpiSeancesJour;
    @FXML private Label kpiMembresSuivis;
    @FXML private Label kpiSeancesAVenir;
    @FXML private Label kpiInscritsAVenir;
    @FXML private Label prochaineNom;
    @FXML private Label prochaineDetails;
    @FXML private Label prochainePlaces;
    @FXML private Label prochaineAttente;
    @FXML private VBox participantsProchaine;
    @FXML private VBox planningJourContainer;
    @FXML private VBox membresSuivisContainer;
    @FXML private Button btnAppel;

    private final SeanceDAO seanceDAO = new SeanceDAO();
    private final ParcoursMembreService parcoursMembreService = new ParcoursMembreService();

    private ShellController shell;
    private LigneSeance prochaineSeance;

    @FXML
    public void initialize() {
        actualiserDate();
        btnAppel.setDisable(true);
    }

    @Override
    public void setShell(ShellController shell) {
        this.shell = shell;
        charger();
    }

    private void charger() {
        actualiserDate();
        if (shell == null) {
            return;
        }

        Integer coachId = seanceDAO.trouverCoachId(shell.getIdentifiant());
        if (coachId == null) {
            viderDonnees();
            afficherErreur("Votre compte n'est pas relié à une fiche coach. "
                    + "Demandez à l'administrateur de faire le lien.");
            return;
        }

        try {
            List<LigneSeance> seances = seanceDAO.listerPlanningCoach(coachId);
            List<ParcoursMembre.MembreSuivi> membres = parcoursMembreService.listerMembresAffectes();
            afficherDonnees(seances, membres);
            masquerErreur();
        } catch (AppException erreur) {
            viderDonnees();
            afficherErreur("Les données du tableau de bord n'ont pas pu être chargées : "
                    + erreur.getMessage());
        }
    }

    private void afficherDonnees(List<LigneSeance> seances, List<ParcoursMembre.MembreSuivi> membres) {
        LocalDate aujourdhui = LocalDate.now();
        LocalDateTime maintenant = LocalDateTime.now();
        List<LigneSeance> seancesDuJour = seances.stream()
                .filter(seance -> seance.getDateSeance().equals(aujourdhui))
                .toList();
        List<LigneSeance> seancesAVenir = seances.stream()
                .filter(seance -> estAVenir(seance, maintenant))
                .toList();

        kpiSeancesJour.setText(String.valueOf(seancesDuJour.stream()
                .filter(seance -> !seance.isAnnulee()).count()));
        kpiMembresSuivis.setText(String.valueOf(membres.size()));
        kpiSeancesAVenir.setText(String.valueOf(seancesAVenir.size()));
        kpiInscritsAVenir.setText(String.valueOf(
                seancesAVenir.stream().mapToInt(LigneSeance::getInscrits).sum()));

        afficherPlanningDuJour(seancesDuJour);
        afficherMembresSuivis(membres);
        afficherProchaineSeance(seancesAVenir.isEmpty() ? null : seancesAVenir.get(0));
    }

    private void afficherProchaineSeance(LigneSeance seance) {
        prochaineSeance = seance;
        participantsProchaine.getChildren().clear();
        if (seance == null) {
            prochaineNom.setText("Aucune séance à venir");
            prochaineDetails.setText("Votre planning est à jour.");
            prochainePlaces.setText("—");
            prochaineAttente.setText("");
            participantsProchaine.getChildren().add(
                    texteVide("Aucun participant à afficher."));
            btnAppel.setDisable(true);
            return;
        }

        prochaineNom.setText(seance.getNom());
        prochaineDetails.setText(detailsSeance(seance));
        prochainePlaces.setText(seance.getInscrits() + "/" + seance.getCapacite());
        prochaineAttente.setText(libelleNombre(seance.getEnAttente(), "en attente"));
        btnAppel.setDisable(false);

        List<Participant> participants = seanceDAO.listerParticipants(seance.getId());
        if (participants.isEmpty()) {
            participantsProchaine.getChildren().add(texteVide("Aucun adhérent inscrit pour le moment."));
            return;
        }
        participants.stream().limit(6).map(this::ligneParticipant)
                .forEach(participantsProchaine.getChildren()::add);
        if (participants.size() > 6) {
            participantsProchaine.getChildren().add(
                    texteVide("et " + (participants.size() - 6) + " autre(s) participant(s)…"));
        }
    }

    private void afficherPlanningDuJour(List<LigneSeance> seances) {
        planningJourContainer.getChildren().clear();
        if (seances.isEmpty()) {
            planningJourContainer.getChildren().add(texteVide("Aucune séance programmée aujourd'hui."));
            return;
        }
        seances.stream().map(this::lignePlanning)
                .forEach(planningJourContainer.getChildren()::add);
    }

    private void afficherMembresSuivis(List<ParcoursMembre.MembreSuivi> membres) {
        membresSuivisContainer.getChildren().clear();
        if (membres.isEmpty()) {
            membresSuivisContainer.getChildren().add(texteVide("Aucun adhérent ne vous est affecté."));
            return;
        }
        membres.stream().limit(4).map(this::ligneMembre)
                .forEach(membresSuivisContainer.getChildren()::add);
        if (membres.size() > 4) {
            membresSuivisContainer.getChildren().add(
                    texteVide("et " + (membres.size() - 4) + " autre(s) adhérent(s)…"));
        }
    }

    private HBox ligneParticipant(Participant participant) {
        Label nom = new Label(participant.nomComplet());
        nom.getStyleClass().add("cellule-identite__nom");
        Label numero = new Label(participant.numeroMembre());
        numero.getStyleClass().add("cellule-identite__meta");
        VBox identite = new VBox(2, nom, numero);
        HBox.setHgrow(identite, Priority.ALWAYS);

        Label statut = badge(libelleParticipant(participant.statut()), tonParticipant(participant.statut()));
        HBox ligne = new HBox(12, identite, statut);
        ligne.getStyleClass().add("ligne-liste");
        ligne.setAlignment(Pos.CENTER_LEFT);
        return ligne;
    }

    private HBox lignePlanning(LigneSeance seance) {
        Label heure = new Label(seance.getHeureDebut().format(DateTimeFormatter.ofPattern("HH:mm")));
        heure.getStyleClass().add("carte-stat__label");
        VBox details = new VBox(2);
        Label nom = new Label(seance.getNom());
        nom.getStyleClass().add("cellule-identite__nom");
        Label meta = new Label(detailsSeanceCourte(seance));
        meta.getStyleClass().add("cellule-identite__meta");
        details.getChildren().addAll(nom, meta);
        HBox.setHgrow(details, Priority.ALWAYS);

        HBox ligne = new HBox(10, heure, details, badge(seance.getStatut(), tonSeance(seance.getStatut())));
        ligne.getStyleClass().add("ligne-liste");
        ligne.setAlignment(Pos.CENTER_LEFT);
        return ligne;
    }

    private HBox ligneMembre(ParcoursMembre.MembreSuivi membre) {
        String nomComplet = membre.prenom() + " " + membre.nom();
        Label nom = new Label(nomComplet);
        nom.getStyleClass().add("cellule-identite__nom");
        Label numero = new Label(membre.numeroMembre());
        numero.getStyleClass().add("cellule-identite__meta");
        VBox identite = new VBox(2, nom, numero);
        HBox.setHgrow(identite, Priority.ALWAYS);

        boolean actif = "ACTIF".equalsIgnoreCase(membre.statut());
        HBox ligne = new HBox(10, identite, badge(actif ? "Actif" : "Inactif",
                actif ? "succes" : "neutre"));
        ligne.getStyleClass().add("ligne-liste");
        ligne.setAlignment(Pos.CENTER_LEFT);
        return ligne;
    }

    private static String detailsSeance(LigneSeance seance) {
        String salle = valeurOuDefaut(seance.getSalle(), "Salle non définie");
        String niveau = valeurOuDefaut(seance.getNiveau(), "Tous niveaux");
        return seance.getHoraire() + " · " + salle + " · " + niveau;
    }

    private static String detailsSeanceCourte(LigneSeance seance) {
        String salle = valeurOuDefaut(seance.getSalle(), "Salle non définie");
        return salle + " · " + seance.getInscrits() + "/" + seance.getCapacite() + " inscrits";
    }

    private static String valeurOuDefaut(String valeur, String defaut) {
        return valeur == null || valeur.isBlank() ? defaut : valeur;
    }

    private static boolean estAVenir(LigneSeance seance, LocalDateTime maintenant) {
        return !seance.isAnnulee()
                && LocalDateTime.of(seance.getDateSeance(), seance.getHeureDebut()).isAfter(maintenant);
    }

    private static String libelleNombre(int nombre, String pluriel) {
        return nombre + " " + pluriel;
    }

    private static String libelleParticipant(String statut) {
        return switch (statut == null ? "" : statut) {
            case "PRESENT" -> "Présent";
            case "ABSENT" -> "Absent";
            case "ATTENTE" -> "Liste d'attente";
            default -> "Inscrit";
        };
    }

    private static String tonParticipant(String statut) {
        return switch (statut == null ? "" : statut) {
            case "PRESENT" -> "succes";
            case "ABSENT" -> "erreur";
            case "ATTENTE" -> "alerte";
            default -> "neutre";
        };
    }

    private static String tonSeance(String statut) {
        return switch (statut) {
            case "À venir", "En cours" -> "primaire";
            case "Complète" -> "alerte";
            case "Terminée" -> "succes";
            case "Annulée" -> "erreur";
            default -> "neutre";
        };
    }

    private static Label badge(String texte, String ton) {
        Label badge = new Label(texte);
        badge.getStyleClass().addAll("badge", "badge--" + ton);
        return badge;
    }

    private static Label texteVide(String texte) {
        Label label = new Label(texte);
        label.getStyleClass().add("t-petit");
        label.setWrapText(true);
        label.setMaxWidth(Double.MAX_VALUE);
        label.setPadding(new javafx.geometry.Insets(12, 4, 12, 4));
        return label;
    }

    private void actualiserDate() {
        String date = LocalDate.now().format(DATE_JOUR);
        dateJour.setText(Character.toUpperCase(date.charAt(0)) + date.substring(1));
    }

    private void afficherErreur(String texte) {
        messageCompte.setText(texte);
        messageCompte.setVisible(true);
        messageCompte.setManaged(true);
    }

    private void masquerErreur() {
        messageCompte.setVisible(false);
        messageCompte.setManaged(false);
    }

    private void viderDonnees() {
        kpiSeancesJour.setText("0");
        kpiMembresSuivis.setText("0");
        kpiSeancesAVenir.setText("0");
        kpiInscritsAVenir.setText("0");
        prochaineSeance = null;
        prochaineNom.setText("Séance indisponible");
        prochaineDetails.setText("");
        prochainePlaces.setText("—");
        prochaineAttente.setText("");
        participantsProchaine.getChildren().setAll(texteVide("Aucune donnée à afficher."));
        planningJourContainer.getChildren().setAll(texteVide("Planning indisponible."));
        membresSuivisContainer.getChildren().setAll(texteVide("Suivi indisponible."));
        btnAppel.setDisable(true);
    }

    @FXML
    private void onFaireAppel(ActionEvent event) {
        if (prochaineSeance == null) {
            return;
        }
        Window proprietaire = btnAppel.getScene() == null ? null : btnAppel.getScene().getWindow();
        ParticipantsDialogue.afficherAppel(proprietaire, prochaineSeance, seanceDAO);
        charger();
    }

    @FXML
    private void onOuvrirProgramme(ActionEvent event) {
        if (shell != null) {
            shell.ouvrir("programme");
        }
    }

    @FXML
    private void onOuvrirSeances(ActionEvent event) {
        if (shell != null) {
            shell.ouvrir("seances");
        }
    }

    @FXML
    private void onOuvrirSuivi(ActionEvent event) {
        if (shell != null) {
            shell.ouvrir("suivi");
        }
    }
}
