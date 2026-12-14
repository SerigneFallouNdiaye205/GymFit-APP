package com.sallesport.controller;

import com.sallesport.dao.ParcoursMembreService;
import com.sallesport.exception.AppException;
import com.sallesport.model.Metrique;
import com.sallesport.model.ObjectifAdherent;
import com.sallesport.model.ParcoursMembre;
import com.sallesport.shared.enums.DirectionObjectif;
import com.sallesport.shared.enums.StatutEntrainement;
import com.sallesport.shell.ShellController;
import com.sallesport.shell.VueGymFit;
import com.sallesport.ui.data.BadgeStatut;
import com.sallesport.ui.form.Selects;
import com.sallesport.ui.overlay.BoutonsDialogue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

public class SuiviCoachController implements VueGymFit {

    private record OptionPerformance(
            int exerciceId,
            String libelle,
            String codeMetrique,
            String uniteMetrique
    ) {
        @Override
        public String toString() {
            return libelle;
        }
    }

    @FXML private ComboBox<ParcoursMembre.MembreSuivi> membreSelection;
    @FXML private Label messageMembres;
    @FXML private Label resumeMembre;
    @FXML private Label messageValidation;
    @FXML private VBox fileValidation;
    @FXML private VBox propositionsObjectifs;
    @FXML private TextField titreProgramme;
    @FXML private TextField titreEntrainement;
    @FXML private TextArea descriptionProgramme;
    @FXML private TextField nomExercice;
    @FXML private TextField codeMetrique;
    @FXML private TextField uniteMetrique;
    @FXML private TextArea consigneExercice;
    @FXML private TextField series;
    @FXML private TextField repetitions;
    @FXML private TextField charge;
    @FXML private TextField uniteCharge;
    @FXML private TextField repos;
    @FXML private VBox listePrescriptions;
    @FXML private Label etatProgramme;
    @FXML private TextField titreObjectif;
    @FXML private TextArea descriptionObjectif;
    @FXML private ComboBox<ParcoursMembre.ProgrammeOption> programmeObjectif;
    @FXML private Label messageProgrammeObjectif;
    @FXML private ComboBox<DirectionObjectif> directionObjectif;
    @FXML private TextField codeObjectif;
    @FXML private TextField uniteObjectif;
    @FXML private TextField cibleObjectif;
    @FXML private javafx.scene.control.DatePicker debutObjectif;
    @FXML private javafx.scene.control.DatePicker echeanceObjectif;
    @FXML private ComboBox<OptionPerformance> exerciceTermine;
    @FXML private TextField metriquePerformance;
    @FXML private TextField unitePerformance;
    @FXML private ComboBox<String> typeValeurPerformance;
    @FXML private TextField valeurPerformance;
    @FXML private ComboBox<String> valeurBinairePerformance;
    @FXML private Label messagePerformance;

    private final ParcoursMembreService parcoursService = new ParcoursMembreService();
    private final List<ParcoursMembre.EntrainementDraft> entrainementsProgramme = new ArrayList<>();
    private final List<ParcoursMembre.PrescriptionDraft> prescriptionsEntrainement = new ArrayList<>();
    private int programmeId;
    private int programmeMembreId;
    private int propositionObjectifId;

    @FXML
    private void initialize() {
        Selects.configurer(debutObjectif);
        Selects.configurer(echeanceObjectif);
        membreSelection.setConverter(new StringConverter<>() {
            @Override
            public String toString(ParcoursMembre.MembreSuivi membre) {
                return membre == null ? "" : membre.prenom() + " " + membre.nom()
                        + " · " + membre.numeroMembre();
            }

            @Override
            public ParcoursMembre.MembreSuivi fromString(String valeur) {
                return null;
            }
        });
        membreSelection.valueProperty().addListener((observable, ancien, membre) -> {
            if (ancien == null || membre == null || ancien.id() != membre.id()) {
                propositionObjectifId = 0;
                entrainementsProgramme.clear();
                prescriptionsEntrainement.clear();
                listePrescriptions.getChildren().clear();
            }
            chargerDossier(membre);
        });
        directionObjectif.setItems(FXCollections.observableArrayList(
                DirectionObjectif.INCREASE, DirectionObjectif.DECREASE, DirectionObjectif.MAINTAIN));
        directionObjectif.setValue(DirectionObjectif.INCREASE);
        typeValeurPerformance.setItems(FXCollections.observableArrayList("Numérique", "Oui / Non"));
        typeValeurPerformance.setValue("Numérique");
        programmeObjectif.valueProperty().addListener((observable, ancien, programme) ->
                messageProgrammeObjectif.setText(programme == null
                        ? "Choisissez un programme publié contenant la métrique visée."
                        : "Métriques prescrites : " + programme.codesMetriques()
                        + ". Saisissez l'une d'elles dans le champ Métrique."));
        valeurBinairePerformance.setItems(FXCollections.observableArrayList("Oui", "Non"));
        valeurBinairePerformance.setDisable(true);
        typeValeurPerformance.valueProperty().addListener((observable, ancien, type) -> {
            boolean binaire = "Oui / Non".equals(type);
            valeurPerformance.setDisable(binaire);
            valeurBinairePerformance.setDisable(!binaire);
        });
        exerciceTermine.setCellFactory(liste -> new ListCell<>() {
            @Override
            protected void updateItem(OptionPerformance option, boolean vide) {
                super.updateItem(option, vide);
                setText(vide || option == null ? null : option.libelle());
            }
        });
        exerciceTermine.setButtonCell(new ListCell<>() {
            @Override
            protected void updateItem(OptionPerformance option, boolean vide) {
                super.updateItem(option, vide);
                setText(vide || option == null ? null : option.libelle());
            }
        });
        exerciceTermine.valueProperty().addListener((observable, ancien, option) -> {
            metriquePerformance.setText(option == null ? "" : valeurOuVide(option.codeMetrique()));
            unitePerformance.setText(option == null ? "" : valeurOuVide(option.uniteMetrique()));
        });
    }

    @Override
    public void setShell(ShellController shell) {
        chargerMembres();
    }

    private void chargerMembres() {
        try {
            List<ParcoursMembre.MembreSuivi> membres = parcoursService.listerMembresAffectes();
            membreSelection.setItems(FXCollections.observableArrayList(membres));
            messageMembres.setText(membres.isEmpty()
                    ? "Aucun membre ne vous est affecté. Demandez à l'administrateur de vérifier les affectations."
                    : "Seuls les membres qui vous sont affectés sont accessibles.");
            if (!membres.isEmpty()) {
                membreSelection.getSelectionModel().selectFirst();
            }
        } catch (AppException erreur) {
            messageMembres.setText(erreur.getMessage());
            afficherErreur("Chargement des membres impossible", erreur.getMessage());
        }
    }

    private void chargerDossier(ParcoursMembre.MembreSuivi membre) {
        if (membre == null) {
            resumeMembre.setText("");
            messageValidation.setText("");
            fileValidation.getChildren().clear();
            exerciceTermine.getItems().clear();
            propositionsObjectifs.getChildren().clear();
            programmeObjectif.getItems().clear();
            messageProgrammeObjectif.setText("");
            programmeId = 0;
            programmeMembreId = 0;
            propositionObjectifId = 0;
            return;
        }
        try {
            ParcoursMembre.Dossier dossier = parcoursService.lireDossierCoach(membre.id());
            chargerPropositionsObjectifs(membre);
            chargerProgrammesObjectif(membre);
            resumeMembre.setText("Programme : "
                    + (dossier.programmeActuel() == null
                    ? "aucun programme publié"
                    : dossier.programmeActuel().titre() + " · version "
                    + dossier.programmeActuel().version())
                    + " · " + dossier.objectifs().size() + " objectif(s)"
                    + " · " + dossier.entrainements().size() + " entraînement(s)"
                    + " · " + dossier.performances().size() + " performance(s)");
            programmeId = 0;
            programmeMembreId = membre.id();
            etatProgramme.setText("Les nouvelles prescriptions seront publiées dans un programme versionné.");
            chargerExercicesTermines(dossier);
            chargerFileValidation(membre);
        } catch (AppException erreur) {
            resumeMembre.setText(erreur.getMessage());
            messageValidation.setText("File de validation indisponible : " + erreur.getMessage());
            fileValidation.getChildren().clear();
            exerciceTermine.getItems().clear();
            programmeObjectif.getItems().clear();
            messageProgrammeObjectif.setText("");
            afficherErreur("Dossier membre indisponible", erreur.getMessage());
        }
    }

    private void chargerFileValidation(ParcoursMembre.MembreSuivi membre) {
        fileValidation.getChildren().clear();
        List<ParcoursMembre.Performance> enAttente =
                parcoursService.listerPerformancesAValider(membre.id());
        if (enAttente.isEmpty()) {
            messageValidation.setText("Aucune mesure en attente de validation pour ce membre.");
            return;
        }
        messageValidation.setText(enAttente.size()
                + " mesure(s) déclarée(s) par le membre, sans effet sur sa progression "
                + "tant qu'elles ne sont pas validées.");
        for (ParcoursMembre.Performance performance : enAttente) {
            fileValidation.getChildren().add(ligneValidation(performance, membre));
        }
    }

    private VBox ligneValidation(ParcoursMembre.Performance performance,
                                  ParcoursMembre.MembreSuivi membre) {
        VBox ligne = new VBox(6);
        ligne.getStyleClass().add("ligne-liste");

        String unite = Metrique.uniteLisible(performance.codeMetrique(), performance.unite());
        String mesure = performance.valeurBinaire() != null
                ? (performance.valeurBinaire() ? "Oui" : "Non")
                : valeurOuVide(performance.valeur() == null ? null
                        : performance.valeur().stripTrailingZeros().toPlainString().replace('.', ','))
                        + (unite.isEmpty() ? "" : " " + unite);
        Label titre = new Label(performance.exercice() + " · "
                + Metrique.libelleDe(performance.codeMetrique()) + " : " + mesure);
        titre.getStyleClass().add("ligne-liste__titre");
        Label meta = new Label("Déclarée le " + date(performance.enregistreLe())
                + " · source : membre");
        meta.getStyleClass().add("ligne-liste__meta");

        TextField motif = new TextField();
        motif.setPromptText("Motif du refus (obligatoire)");
        motif.getStyleClass().add("champ");
        HBox.setHgrow(motif, Priority.ALWAYS);

        Button valider = new Button("Valider");
        valider.getStyleClass().addAll("btn", "btn--primaire", "btn--sm");
        valider.setOnAction(event -> decider(performance, membre, true, motif.getText()));
        Button refuser = new Button("Refuser");
        refuser.getStyleClass().addAll("btn", "btn--danger-doux", "btn--sm");
        refuser.setOnAction(event -> decider(performance, membre, false, motif.getText()));

        HBox actions = new HBox(8, motif, valider, refuser);
        ligne.getChildren().addAll(titre, meta, actions);
        return ligne;
    }

    private void decider(ParcoursMembre.Performance performance,
                         ParcoursMembre.MembreSuivi membre, boolean accepter, String motif) {
        try {
            parcoursService.validerPerformance(performance.id(), accepter, motif);
            chargerDossier(membre);
            afficherInfo(accepter ? "Mesure validée" : "Mesure non retenue",
                    accepter
                            ? "La mesure compte désormais dans la progression du membre."
                            : "Le membre a été informé du motif du refus.");
        } catch (AppException | IllegalArgumentException erreur) {
            afficherErreur("Décision impossible", erreur.getMessage());
        }
    }

    private void chargerPropositionsObjectifs(ParcoursMembre.MembreSuivi membre) {
        propositionsObjectifs.getChildren().clear();
        List<ParcoursMembre.PropositionObjectif> propositions =
                parcoursService.listerPropositionsObjectifsCoach(membre.id());
        List<ParcoursMembre.PropositionObjectif> enAttente = propositions.stream()
                .filter(proposition -> "PENDING".equals(proposition.statut()))
                .toList();
        if (enAttente.isEmpty()) {
            Label vide = new Label("Aucune proposition d’objectif en attente.");
            vide.getStyleClass().add("t-petit");
            propositionsObjectifs.getChildren().add(vide);
            return;
        }
        for (ParcoursMembre.PropositionObjectif proposition : enAttente) {
            VBox carte = new VBox(6);
            carte.getStyleClass().add("ligne-liste");
            Label titre = new Label(proposition.titre());
            titre.getStyleClass().add("ligne-liste__titre");
            String objectifProfil = ObjectifAdherent.libelle(proposition.objectifProfil());
            String contexte = objectifProfil.isBlank() ? ""
                    : "Objectif principal du profil : " + objectifProfil + " · ";
            Label details = new Label(contexte + (proposition.description() == null
                    || proposition.description().isBlank() ? "Aucune précision fournie."
                            : proposition.description())
                    + (proposition.echeance() == null ? ""
                            : " · Échéance souhaitée : " + proposition.echeance()
                                    .format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))));
            details.setWrapText(true);
            details.getStyleClass().add("ligne-liste__meta");
            HBox actions = new HBox(8);
            javafx.scene.control.Button preparer = new javafx.scene.control.Button(
                    "Préparer l’objectif");
            preparer.getStyleClass().addAll("btn", "btn--secondaire", "btn--sm");
            preparer.setOnAction(event -> preparerPropositionObjectif(proposition));
            javafx.scene.control.Button refuser = new javafx.scene.control.Button("Refuser");
            refuser.getStyleClass().addAll("btn", "btn--danger-doux", "btn--sm");
            refuser.setOnAction(event -> refuserPropositionObjectif(proposition, membre));
            actions.getChildren().addAll(preparer, refuser);
            carte.getChildren().addAll(titre, details, actions);
            propositionsObjectifs.getChildren().add(carte);
        }
    }

    private void chargerProgrammesObjectif(ParcoursMembre.MembreSuivi membre) {
        List<ParcoursMembre.ProgrammeOption> programmes =
                parcoursService.listerProgrammesCoach(membre.id());
        programmeObjectif.setItems(FXCollections.observableArrayList(programmes));
        programmeObjectif.getSelectionModel().clearSelection();
        messageProgrammeObjectif.setText(programmes.isEmpty()
                ? "Publiez d’abord un programme avec une prescription métrique."
                : "Choisissez un programme publié qui prescrit la métrique de l’objectif.");
    }

    private void preparerPropositionObjectif(ParcoursMembre.PropositionObjectif proposition) {
        propositionObjectifId = proposition.id();
        titreObjectif.setText(proposition.titre());
        descriptionObjectif.setText(proposition.description());
        debutObjectif.setValue(java.time.LocalDate.now());
        echeanceObjectif.setValue(proposition.echeance());
        etatProgramme.setText("Complétez la cible et la métrique avec le membre, puis créez l’objectif.");
        codeObjectif.requestFocus();
    }

    private void refuserPropositionObjectif(ParcoursMembre.PropositionObjectif proposition,
                                            ParcoursMembre.MembreSuivi membre) {
        try {
            parcoursService.refuserPropositionObjectif(proposition.id(),
                    "La proposition a été examinée par votre coach.");
            chargerDossier(membre);
            afficherInfo("Proposition examinée", "Le membre sera informé de la décision.");
        } catch (AppException erreur) {
            afficherErreur("Traitement impossible", erreur.getMessage());
        }
    }

    private void chargerExercicesTermines(ParcoursMembre.Dossier dossier) {
        List<OptionPerformance> options = new ArrayList<>();
        for (ParcoursMembre.Entrainement entrainement : dossier.entrainements()) {
            if (entrainement.statut() != StatutEntrainement.COMPLETED) {
                continue;
            }
            for (ParcoursMembre.ExerciceEffectue exercice : entrainement.exercices()) {
                if (exercice.codeMetrique() == null || exercice.codeMetrique().isBlank()) {
                    continue;
                }
                options.add(new OptionPerformance(exercice.id(),
                        entrainement.programme() + " · " + exercice.exercice()
                                + " · " + date(entrainement.termineLe()),
                        exercice.codeMetrique(), exercice.uniteMetrique()));
            }
        }
        exerciceTermine.setItems(FXCollections.observableArrayList(options));
        messagePerformance.setText(options.isEmpty()
                ? "Aucun exercice terminé avec une métrique prescrite n’est disponible."
                : "Seules les métriques prescrites d’entraînements terminés peuvent être enregistrées.");
        if (!options.isEmpty()) {
            exerciceTermine.getSelectionModel().selectFirst();
        }
    }

    @FXML
    private void onAjouterPrescription() {
        try {
            ParcoursMembre.PrescriptionDraft prescription = new ParcoursMembre.PrescriptionDraft(
                    nomExercice.getText(), texteOuNull(consigneExercice.getText()),
                    entierOuNull(series.getText()), entierOuNull(repetitions.getText()),
                    decimalOuNull(charge.getText()), texteOuNull(uniteCharge.getText()),
                    entierOuNull(repos.getText()), texteOuNull(codeMetrique.getText()),
                    texteOuNull(uniteMetrique.getText()));
            prescriptionsEntrainement.add(prescription);
            Label libelle = new Label(prescription.exercice() + " · "
                    + (prescription.series() == null ? "séries —" : prescription.series() + " séries")
                    + " · " + (prescription.repetitions() == null
                    ? "répétitions —" : prescription.repetitions() + " répétitions")
                    + (prescription.codeMetrique() == null ? "" : " · métrique " + prescription.codeMetrique()));
            libelle.setWrapText(true);
            libelle.getStyleClass().add("ligne-liste__meta");
            listePrescriptions.getChildren().add(libelle);
            nomExercice.clear();
            consigneExercice.clear();
            series.clear();
            repetitions.clear();
            charge.clear();
            uniteCharge.clear();
            repos.clear();
            codeMetrique.clear();
            uniteMetrique.clear();
            etatProgramme.setText(prescriptionsEntrainement.size()
                    + " exercice(s) dans cet entraînement.");
        } catch (AppException | IllegalArgumentException erreur) {
            afficherErreur("Prescription invalide", erreur.getMessage());
        }
    }

    @FXML
    private void onAjouterEntrainement() {
        if (prescriptionsEntrainement.isEmpty()) {
            afficherErreur("Entraînement vide", "Ajoutez au moins un exercice avant de créer l’entraînement.");
            return;
        }
        try {
            ParcoursMembre.EntrainementDraft entrainement =
                    new ParcoursMembre.EntrainementDraft(titreEntrainement.getText(),
                            prescriptionsEntrainement);
            entrainementsProgramme.add(entrainement);
            Label libelle = new Label(entrainement.titre() + " · "
                    + entrainement.prescriptions().size() + " exercice(s)");
            libelle.getStyleClass().add("ligne-liste__meta");
            listePrescriptions.getChildren().add(new HBox(8,
                    new BadgeStatut("Séance " + entrainementsProgramme.size()), libelle));
            prescriptionsEntrainement.clear();
            titreEntrainement.clear();
            nomExercice.clear();
            consigneExercice.clear();
            series.clear();
            repetitions.clear();
            charge.clear();
            uniteCharge.clear();
            repos.clear();
            codeMetrique.clear();
            uniteMetrique.clear();
            etatProgramme.setText(entrainementsProgramme.size()
                    + " entraînement(s) structuré(s) dans cette version.");
        } catch (AppException | IllegalArgumentException erreur) {
            afficherErreur("Entraînement invalide", erreur.getMessage());
        }
    }

    @FXML
    private void onCreerProgramme() {
        ParcoursMembre.MembreSuivi membre = membreSelection.getValue();
        if (membre == null) {
            afficherErreur("Aucun membre sélectionné", "Sélectionnez d’abord un membre affecté.");
            return;
        }
        if (programmeId != 0 && programmeMembreId == membre.id()) {
            etatProgramme.setText("Le programme brouillon " + programmeId + " est prêt à recevoir une version.");
            return;
        }
        try {
            programmeId = parcoursService.creerProgramme(membre.id(),
                    titreProgramme.getText(), texteOuNull(descriptionProgramme.getText()));
            programmeMembreId = membre.id();
            etatProgramme.setText("Programme brouillon créé. Ajoutez une prescription puis publiez une version.");
        } catch (AppException erreur) {
            afficherErreur("Création du programme impossible", erreur.getMessage());
        }
    }

    @FXML
    private void onPublierProgramme() {
        ParcoursMembre.MembreSuivi membre = membreSelection.getValue();
        if (membre == null) {
            afficherErreur("Aucun membre sélectionné", "Sélectionnez d’abord un membre affecté.");
            return;
        }
        if (prescriptionsEntrainement.isEmpty() && entrainementsProgramme.isEmpty()) {
            afficherErreur("Programme incomplet", "Ajoutez des exercices dans au moins un entraînement.");
            return;
        }
        try {
            if (programmeId == 0 || programmeMembreId != membre.id()) {
                programmeId = parcoursService.creerProgramme(membre.id(),
                        titreProgramme.getText(), texteOuNull(descriptionProgramme.getText()));
                programmeMembreId = membre.id();
            }
            List<ParcoursMembre.EntrainementDraft> brouillon = new ArrayList<>(entrainementsProgramme);
            if (!prescriptionsEntrainement.isEmpty()) {
                String titre = texteOuNull(titreEntrainement.getText());
                brouillon.add(new ParcoursMembre.EntrainementDraft(
                        titre == null ? "Entraînement " + (brouillon.size() + 1) : titre,
                        prescriptionsEntrainement));
            }
            int version = parcoursService.publierProgrammeStructure(
                    programmeId, null, List.copyOf(brouillon));
            entrainementsProgramme.clear();
            prescriptionsEntrainement.clear();
            listePrescriptions.getChildren().clear();
            etatProgramme.setText("Version " + version + " publiée pour le membre sélectionné.");
            chargerDossier(membre);
        } catch (AppException erreur) {
            afficherErreur("Publication impossible", erreur.getMessage());
        }
    }

    @FXML
    private void onCreerObjectif() {
        ParcoursMembre.MembreSuivi membre = membreSelection.getValue();
        if (membre == null) {
            afficherErreur("Aucun membre sélectionné", "Sélectionnez d’abord un membre affecté.");
            return;
        }
        ParcoursMembre.ProgrammeOption programme = programmeObjectif.getValue();
        if (programme == null) {
            afficherErreur("Programme requis",
                    "Sélectionnez un programme publié contenant la métrique de l’objectif.");
            return;
        }
        try {
            var debut = debutObjectif.getValue() == null
                    ? java.time.LocalDate.now() : debutObjectif.getValue();
            ParcoursMembre.ObjectifDraft objectif = new ParcoursMembre.ObjectifDraft(
                    titreObjectif.getText(), texteOuNull(descriptionObjectif.getText()), true,
                    directionObjectif.getValue(), codeObjectif.getText(), uniteObjectif.getText(),
                    decimalOuNull(cibleObjectif.getText()), null, null, debut,
                    echeanceObjectif.getValue());
            if (propositionObjectifId == 0) {
                parcoursService.creerObjectif(membre.id(), objectif, programme.id());
            } else {
                parcoursService.accepterPropositionObjectif(
                        propositionObjectifId, objectif, programme.id());
                propositionObjectifId = 0;
            }
            chargerDossier(membre);
            afficherInfo("Objectif créé", "L’objectif a été associé au membre sélectionné.");
        } catch (AppException | IllegalArgumentException erreur) {
            afficherErreur("Création de l’objectif impossible", erreur.getMessage());
        }
    }

    @FXML
    private void onEnregistrerPerformance() {
        OptionPerformance exercice = exerciceTermine.getValue();
        if (exercice == null) {
            afficherErreur("Aucun exercice sélectionné",
                    "Choisissez un exercice terminé avec une métrique prescrite.");
            return;
        }
        try {
            String type = typeValeurPerformance.getValue();
            BigDecimal valeur = "Numérique".equals(type)
                    ? decimalOuNull(valeurPerformance.getText()) : null;
            Boolean binaire = "Oui / Non".equals(type)
                    ? "Oui".equals(valeurBinairePerformance.getValue())
                    : null;
            if (valeur == null && binaire == null) {
                throw new IllegalArgumentException("Saisissez une valeur de performance.");
            }
            parcoursService.enregistrerPerformance(exercice.exerciceId(),
                    exercice.codeMetrique(), valeur, binaire, exercice.uniteMetrique());
            valeurPerformance.clear();
            afficherInfo("Performance enregistrée",
                    "La performance a été ajoutée au dossier du membre.");
            chargerDossier(membreSelection.getValue());
        } catch (AppException | IllegalArgumentException erreur) {
            afficherErreur("Enregistrement impossible", erreur.getMessage());
        }
    }

    private static Integer entierOuNull(String brut) {
        String valeur = texteOuNull(brut);
        return valeur == null ? null : Integer.valueOf(valeur);
    }

    private static BigDecimal decimalOuNull(String brut) {
        String valeur = texteOuNull(brut);
        return valeur == null ? null : new BigDecimal(valeur.replace(',', '.'));
    }

    private static String texteOuNull(String texte) {
        return texte == null || texte.isBlank() ? null : texte.trim();
    }

    private static String valeurOuVide(String texte) {
        return texte == null ? "" : texte;
    }

    private static String date(java.time.LocalDateTime valeur) {
        return valeur == null ? "date inconnue" : valeur.toLocalDate().toString();
    }

    private static void afficherErreur(String titre, String detail) {
        Alert alerte = new Alert(Alert.AlertType.ERROR);
        alerte.setTitle(titre);
        alerte.setHeaderText(titre);
        alerte.setContentText(Objects.requireNonNullElse(detail, "Une erreur inattendue est survenue."));
        BoutonsDialogue.thematiser(alerte, null).show();
    }

    private static void afficherInfo(String titre, String detail) {
        Alert alerte = new Alert(Alert.AlertType.INFORMATION);
        alerte.setTitle(titre);
        alerte.setHeaderText(titre);
        alerte.setContentText(detail);
        BoutonsDialogue.thematiser(alerte, null).show();
    }
}
