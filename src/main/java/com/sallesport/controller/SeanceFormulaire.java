package com.sallesport.controller;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

import com.sallesport.dao.SeanceDAO;
import com.sallesport.dao.SeanceDAO.CoachChoix;
import com.sallesport.model.LigneSeance;
import com.sallesport.model.SeanceSaisie;
import com.sallesport.ui.form.ChampHeure;
import com.sallesport.ui.form.Selects;
import com.sallesport.ui.overlay.BoutonsDialogue;

import javafx.collections.FXCollections;
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Window;
import org.kordamp.ikonli.javafx.FontIcon;

public final class SeanceFormulaire {

    private static final DateTimeFormatter JOUR = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    public record Resultat(SeanceSaisie saisie, int semaines) {
    }

    private final SeanceDAO dao;
    private final LigneSeance existante;

    private final TextField nom = new TextField();
    private final ComboBox<String> type = new ComboBox<>();
    private final ComboBox<String> niveau = new ComboBox<>();
    private final ComboBox<CoachChoix> coach = new ComboBox<>();
    private List<CoachChoix> tousLesCoachs = List.of();
    private final DatePicker date = new DatePicker();
    private final ChampHeure debut = new ChampHeure();
    private final ChampHeure fin = new ChampHeure();
    private final ComboBox<String> salle = new ComboBox<>();
    private final TextField capacite = new TextField();
    private final CheckBox repeter = new CheckBox("Répéter chaque semaine");
    private final ComboBox<Integer> semaines = new ComboBox<>();
    private final Label erreur = new Label();

    private Resultat resultat;

    private SeanceFormulaire(SeanceDAO dao, LigneSeance existante) {
        this.dao = dao;
        this.existante = existante;
    }

    public static Optional<Resultat> afficher(Window proprietaire, LigneSeance existante, SeanceDAO dao) {
        return new SeanceFormulaire(dao, existante).ouvrir(proprietaire);
    }

    private Optional<Resultat> ouvrir(Window proprietaire) {
        boolean edition = existante != null;

        Dialog<Resultat> dialog = new Dialog<>();
        dialog.setTitle(edition ? "Modifier la séance" : "Nouvelle séance");
        dialog.setHeaderText(null);
        if (proprietaire != null) {
            dialog.initOwner(proprietaire);
            if (proprietaire.getScene() != null) {
                dialog.getDialogPane().getStylesheets().addAll(proprietaire.getScene().getStylesheets());
            }
        }
        ButtonType valider = new ButtonType(edition ? "Enregistrer" : "Ajouter", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(valider, ButtonType.CANCEL);

        preparerChamps();
        ScrollPane defilement = new ScrollPane(construireMiseEnPage(edition));
        defilement.setFitToWidth(true);
        defilement.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        defilement.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        defilement.setPrefViewportHeight(520);
        defilement.getStyleClass().add("page-formulaire__defilement");
        dialog.getDialogPane().setContent(defilement);
        dialog.getDialogPane().setPrefWidth(600);


        BoutonsDialogue.habiller(dialog.getDialogPane(), valider);

        // La fenêtre reste ouverte tant que la saisie est invalide.
        Node boutonValider = dialog.getDialogPane().lookupButton(valider);
        boutonValider.addEventFilter(ActionEvent.ACTION, ev -> {
            String message = verifier();
            if (message != null) {
                erreur.setText(message);
                ev.consume();
            }
        });
        dialog.setResultConverter(bouton -> bouton == valider ? resultat : null);
        return dialog.showAndWait();
    }

    private void preparerChamps() {
        nom.setPromptText("Ex. Yoga du matin");
        debut.setValue(LocalTime.of(9, 0));
        fin.setValue(LocalTime.of(10, 0));
        capacite.setPromptText("15");

        for (Node c : new Node[] {nom, type, niveau, coach, date, debut, fin, salle, capacite, semaines}) {
            c.getStyleClass().add("champ");
        }

        Selects.configurer(date);

        type.setItems(FXCollections.observableArrayList(StylesSeance.TYPES));
        type.setValue(StylesSeance.TYPES.get(0));
        niveau.setItems(FXCollections.observableArrayList(StylesSeance.NIVEAUX));
        niveau.setValue(StylesSeance.NIVEAUX.get(0));
        tousLesCoachs = dao.listerCoachs();
        coach.setItems(FXCollections.observableArrayList());
        type.valueProperty().addListener((obs, ancienne, nouvelle) -> actualiserCoachs(nouvelle));
        actualiserCoachs(type.getValue());
        coach.setPromptText("Choisir un coach");
        salle.setItems(FXCollections.observableArrayList("Salle A", "Salle B"));
        salle.setEditable(true);
        semaines.setItems(FXCollections.observableArrayList(2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12));
        semaines.setValue(4);
        semaines.disableProperty().bind(repeter.selectedProperty().not());

        for (Node n : new Node[] {type, niveau, coach, date, debut, fin, salle}) {
            ((javafx.scene.layout.Region) n).setMaxWidth(Double.MAX_VALUE);
        }
        erreur.getStyleClass().addAll("t-petit", "t-erreur");
        erreur.setWrapText(true);

        if (existante != null) {
            nom.setText(existante.getNom());
            type.setValue(existante.getType());
            niveau.setValue(existante.getNiveau());
            for (CoachChoix c : coach.getItems()) {
                if (c.id() == existante.getCoachId()) {
                    coach.setValue(c);
                }
            }
            date.setValue(existante.getDateSeance());
            debut.setValue(existante.getHeureDebut());
            fin.setValue(existante.getHeureFin());
            salle.setValue(existante.getSalle());
            capacite.setText(String.valueOf(existante.getCapacite()));
        }
    }

    private void actualiserCoachs(String typeSeance) {
        CoachChoix selection = coach.getValue();
        List<CoachChoix> compatibles = coachsPourType(typeSeance);
        coach.getItems().setAll(compatibles);
        coach.setValue(selection != null && compatibles.contains(selection) ? selection : null);
        coach.setPromptText(compatibles.isEmpty()
                ? "Aucun coach pour cette spécialité" : "Choisir un coach");
    }

    private List<CoachChoix> coachsPourType(String typeSeance) {
        if (typeSeance == null || typeSeance.isBlank()) {
            return List.of();
        }
        return tousLesCoachs.stream()
                .filter(c -> c.specialite() != null
                        && typeSeance.trim().equalsIgnoreCase(c.specialite().trim()))
                .toList();
    }

    private VBox construireMiseEnPage(boolean edition) {
        GridPane grille = new GridPane();
        grille.setHgap(16);
        grille.setVgap(14);
        grille.getColumnConstraints().addAll(
                new ColumnConstraints(0, 270, Double.MAX_VALUE, javafx.scene.layout.Priority.ALWAYS,
                        javafx.geometry.HPos.LEFT, true),
                new ColumnConstraints(0, 270, Double.MAX_VALUE, javafx.scene.layout.Priority.ALWAYS,
                        javafx.geometry.HPos.LEFT, true));
        grille.add(champ("Nom de la séance", nom), 0, 0, 2, 1);
        grille.add(champ("Type de cours", type), 0, 1);
        grille.add(champ("Niveau", niveau), 1, 1);
        grille.add(champ("Coach", coach), 0, 2, 2, 1);
        grille.add(champ("Date", date), 0, 3);
        grille.add(champ("Capacité", capacite), 1, 3);
        grille.add(champ("Heure de début", debut), 0, 4);
        grille.add(champ("Heure de fin", fin), 1, 4);
        grille.add(champ("Salle", salle), 0, 5, 2, 1);

        StackPane iconeFond = new StackPane(new FontIcon("fa-calendar"));
        iconeFond.getStyleClass().addAll("carte-stat__icone-fond", "carte-stat__icone-fond--info");
        iconeFond.setMinSize(40, 40);
        iconeFond.setMaxSize(40, 40);
        iconeFond.getChildren().get(0).getStyleClass().addAll("carte-stat__icone", "carte-stat__icone--info");
        Label titre = new Label(edition ? "Modifier la séance" : "Planifier une séance");
        titre.getStyleClass().add("entete-section__titre");
        Label description = new Label("Renseignez le cours, son créneau et sa capacité.");
        description.getStyleClass().add("entete-section__description");
        VBox textesEntete = new VBox(3, titre, description);
        HBox entete = new HBox(12, iconeFond, textesEntete);
        entete.setAlignment(Pos.CENTER_LEFT);

        VBox boite = new VBox(18, entete, grille);
        if (!edition) {
            HBox repetition = new HBox(10, repeter, new Label("Occurrences :"), semaines,
                    new Label("semaines au total"));
            repetition.setAlignment(Pos.CENTER_LEFT);
            boite.getChildren().add(repetition);
        }
        boite.getChildren().add(erreur);
        boite.setPadding(new Insets(20));
        return boite;
    }

    private String verifier() {
        String nomSaisi = nom.getText() == null ? "" : nom.getText().trim();
        if (nomSaisi.isEmpty()) {
            return "Le nom de la séance est obligatoire.";
        }
        if (type.getValue() == null || niveau.getValue() == null) {
            return "Choisissez le type et le niveau de la séance.";
        }
        if (coach.getItems().isEmpty()) {
            return "Aucun coach n'a la spécialité « " + type.getValue()
                    + " ». Ajoutez ou mettez à jour un coach ayant cette spécialité.";
        }
        CoachChoix coachChoisi = coach.getValue();
        if (coachChoisi == null) {
            return "Choisissez un coach.";
        }
        LocalDate jour = date.getValue();
        if (jour == null) {
            return "Choisissez une date.";
        }
        if (existante == null && jour.isBefore(LocalDate.now())) {
            return "La date ne peut pas être dans le passé.";
        }

        LocalTime heureDebut = heureChoisie(debut);
        LocalTime heureFin = heureChoisie(fin);
        if (heureDebut == null || heureFin == null) {
            return "Choisissez une heure de début et une heure de fin valides.";
        }
        if (!heureFin.isAfter(heureDebut)) {
            return "L'heure de fin doit être après l'heure de début.";
        }

        String salleSaisie = salle.getEditor().getText() == null ? "" : salle.getEditor().getText().trim();
        if (salleSaisie.isEmpty()) {
            return "Indiquez la salle.";
        }

        int places;
        try {
            places = Integer.parseInt(texte(capacite));
        } catch (NumberFormatException e) {
            return "La capacité doit être un nombre entier.";
        }
        if (places <= 0) {
            return "La capacité doit être supérieure à 0.";
        }
        if (existante != null && places < existante.getInscrits()) {
            return "La capacité ne peut pas être inférieure au nombre d'inscrits (" + existante.getInscrits() + ").";
        }

        Integer nombreSemaines = semaines.getValue();
        String erreurSemaines = erreurRepetition(existante == null && repeter.isSelected(), nombreSemaines);
        if (erreurSemaines != null) {
            return erreurSemaines;
        }
        int occurrences = existante == null && repeter.isSelected() ? nombreSemaines : 1;
        int idExclu = existante == null ? 0 : existante.getId();
        for (int k = 0; k < occurrences; k++) {
            LocalDate jourK = jour.plusWeeks(k);
            String conflit = dao.trouverConflit(jourK, heureDebut, heureFin, coachChoisi.id(), salleSaisie, idExclu);
            if (conflit != null) {
                return (k == 0 ? "" : "Le " + jourK.format(JOUR) + " : ") + conflit;
            }
        }

        resultat = new Resultat(new SeanceSaisie(coachChoisi.id(), nomSaisi, type.getValue(), niveau.getValue(),
                jour, heureDebut, heureFin, salleSaisie, places), occurrences);
        return null;
    }

    private static VBox champ(String libelle, Node controle) {
        Label label = new Label(libelle);
        label.getStyleClass().add("t-legende");
        VBox boite = new VBox(6, label, controle);
        VBox.setVgrow(controle, Priority.NEVER);
        if (controle instanceof javafx.scene.layout.Region region) {
            region.setMaxWidth(Double.MAX_VALUE);
        }
        return boite;
    }

    private static LocalTime heureChoisie(ChampHeure champ) {
        return champ.lireValeurSaisie();
    }

    private static String texte(TextField champ) {
        return champ.getText() == null ? "" : champ.getText().trim();
    }

    static String erreurRepetition(boolean repetition, Integer nombreSemaines) {
        return repetition && (nombreSemaines == null || nombreSemaines < 2 || nombreSemaines > 12)
                ? "Choisissez un nombre de semaines entre 2 et 12." : null;
    }
}
