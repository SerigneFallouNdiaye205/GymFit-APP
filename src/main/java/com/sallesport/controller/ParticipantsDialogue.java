package com.sallesport.controller;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

import com.sallesport.dao.SeanceDAO;
import com.sallesport.dao.SeanceDAO.MembreChoix;
import com.sallesport.dao.SeanceDAO.Participant;
import com.sallesport.dao.SeanceDAO.ResultatInscription;
import com.sallesport.dao.SeanceDAO.Retrait;
import com.sallesport.model.LigneSeance;
import com.sallesport.ui.overlay.BoutonsDialogue;
import com.sallesport.util.QRCodeUtil;

import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ChoiceDialog;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Window;
import org.kordamp.ikonli.javafx.FontIcon;

public final class ParticipantsDialogue {

    private static final DateTimeFormatter JOUR = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final SeanceDAO dao;
    private final LigneSeance seance;
    private final String titre;
    private final boolean feuilleAppel;

    private final TableView<Participant> table = new TableView<>();
    private final Label resume = new Label();
    private final Label message = new Label();

    private ParticipantsDialogue(SeanceDAO dao, LigneSeance seance, String titre, boolean feuilleAppel) {
        this.dao = dao;
        this.seance = seance;
        this.titre = titre;
        this.feuilleAppel = feuilleAppel;
    }

    public static void afficher(Window proprietaire, LigneSeance seance, SeanceDAO dao) {
        new ParticipantsDialogue(dao, seance, "Participants", false).ouvrir(proprietaire);
    }

    public static void afficherAppel(Window proprietaire, LigneSeance seance, SeanceDAO dao) {
        new ParticipantsDialogue(dao, seance, "Appel — " + seance.getNom(), true).ouvrir(proprietaire);
    }

    private void ouvrir(Window proprietaire) {
        Dialog<Void> dialog = new Dialog<>();
        dialog.setTitle(titre);
        dialog.setHeaderText(null);
        if (proprietaire != null) {
            dialog.initOwner(proprietaire);
            if (proprietaire.getScene() != null) {
                dialog.getDialogPane().getStylesheets().addAll(proprietaire.getScene().getStylesheets());
            }
        }
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        dialog.getDialogPane().setPrefWidth(680);

        StackPane iconeFond = new StackPane(new FontIcon("fa-users"));
        iconeFond.getStyleClass().addAll("carte-stat__icone-fond", "carte-stat__icone-fond--info");
        iconeFond.setMinSize(40, 40);
        iconeFond.setMaxSize(40, 40);
        iconeFond.getChildren().get(0).getStyleClass()
                .addAll("carte-stat__icone", "carte-stat__icone--info");
        Label enteteTitre = new Label(titre);
        enteteTitre.getStyleClass().add("entete-section__titre");
        Label description = new Label(seance.getNom() + " — " + seance.getDateSeance().format(JOUR)
                + ", " + seance.getHoraire());
        description.getStyleClass().add("entete-section__description");
        VBox textesEntete = new VBox(3, enteteTitre, description);
        HBox entete = new HBox(12, iconeFond, textesEntete);
        entete.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(textesEntete, Priority.ALWAYS);

        resume.getStyleClass().add("t-petit");
        message.getStyleClass().add("t-petit");
        message.setWrapText(true);

        TableColumn<Participant, String> colNom = new TableColumn<>("Adhérent");
        colNom.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                c.getValue().nomComplet() + " (" + c.getValue().numeroMembre() + ")"));
        TableColumn<Participant, String> colStatut = new TableColumn<>("Statut");
        colStatut.setCellValueFactory(c -> new ReadOnlyStringWrapper(libelleParticipant(c.getValue())));
        colStatut.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(String texte, boolean vide) {
                super.updateItem(texte, vide);
                setText(vide ? null : texte);
                String couleur = "Présent".equals(texte) ? "#16a34a" : "Absent".equals(texte) ? "#dc2626"
                        : "Liste d'attente".equals(texte) ? "#d97706" : "-fx-text-base-color";
                setStyle(vide ? "" : "-fx-font-weight: bold; -fx-text-fill: " + couleur + ";");
            }
        });
        table.getColumns().add(colNom);
        table.getColumns().add(colStatut);
        table.getStyleClass().addAll("table", "table--confort");
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        table.setPrefHeight(280);
        table.setPlaceholder(new Label("Aucun adhérent inscrit pour le moment."));

        Button inscrire = bouton("Inscrire un adhérent", true);
        inscrire.setOnAction(e -> inscrire());
        Button retirer = bouton("Retirer", false);
        retirer.setOnAction(e -> retirer());
        Button exporter = bouton("Exporter (CSV)", false);
        exporter.setOnAction(e -> exporter());

        TextField scan = new TextField();
        scan.setPromptText("Scanner le QR de l'adhérent");
        scan.setPrefWidth(260);
        scan.setOnAction(e -> checkIn(scan));

        scan.textProperty().addListener((obs, ancien, nouveau) -> {
            if (nouveau != null && (nouveau.contains("\\n") || nouveau.contains("\\r")
                    || nouveau.toUpperCase().contains("GYMFIT:"))) {
                String propre = nouveau.replace("\\n", "").replace("\\r", "").trim();
                if (!propre.isBlank() && QRCodeUtil.extraireNumero(propre) != null) {
                    scan.setText(propre);
                    checkIn(scan);
                }
            }
        });
        Button pointer = bouton("Pointer", false);
        pointer.setOnAction(e -> checkIn(scan));
        retirer.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());

        FlowPane actions = new FlowPane(8, 8, inscrire, retirer);
        if (feuilleAppel) {
            Button present = bouton("Présent", false);
            present.setOnAction(e -> pointer("PRESENT"));
            Button absent = bouton("Absent", false);
            absent.setOnAction(e -> pointer("ABSENT"));
            Button tous = bouton("Tous présents", false);
            tous.setOnAction(e -> tousPresents());
            for (Button b : new Button[] {present, absent}) {
                b.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());
            }
            actions.getChildren().addAll(present, absent, tous);
        }
        actions.getChildren().add(exporter);
        actions.setPrefWrapLength(540);

        HBox checkIn = new HBox(8, new Label("Check-in QR :"), scan, pointer);
        checkIn.setAlignment(Pos.CENTER_LEFT);
        VBox contenu = new VBox(16, entete, resume, table, checkIn, actions, message);
        contenu.setPadding(new Insets(20));
        ScrollPane defilement = new ScrollPane(contenu);
        defilement.setFitToWidth(true);
        defilement.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        defilement.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        defilement.setPrefViewportHeight(430);
        defilement.getStyleClass().add("page-formulaire__defilement");
        dialog.getDialogPane().setContent(defilement);
        dialog.getDialogPane().lookupButton(ButtonType.CLOSE).getStyleClass()
                .addAll("btn", "btn--secondaire");

        rafraichir();
        dialog.showAndWait();
    }

    private static Button bouton(String texte, boolean principal) {
        Button b = new Button(texte);
        b.getStyleClass().add("btn");
        b.getStyleClass().add(principal ? "btn--primaire" : "btn--secondaire");
        return b;
    }

    private void inscrire() {
        List<MembreChoix> disponibles = dao.listerMembresDisponibles(seance.getId());
        if (disponibles.isEmpty()) {
            afficherMessage("Aucun adhérent actif disponible : tous sont déjà inscrits.", true);
            return;
        }
        ChoiceDialog<MembreChoix> choix = new ChoiceDialog<>(disponibles.get(0), disponibles);
        choix.setTitle("Inscrire un adhérent");
        choix.setHeaderText(null);
        choix.setContentText("Adhérent :");
        Window fenetre = table.getScene().getWindow();
        choix.initOwner(fenetre);
        choix.getDialogPane().getStylesheets().addAll(fenetre.getScene().getStylesheets());
        BoutonsDialogue.habiller(choix.getDialogPane());

        choix.showAndWait().ifPresent(m -> {
            ResultatInscription r = dao.inscrire(seance.getId(), m.id());
            if (!r.succes()) {
                afficherMessage(r.message(), true);
            } else {
                afficherMessage(r.message(), false);
                rafraichir();
            }
        });
    }

    private void retirer() {
        Participant p = table.getSelectionModel().getSelectedItem();
        if (p == null) {
            return;
        }
        Retrait r = dao.desinscrire(p.inscriptionId());
        if (!r.succes()) {
            afficherMessage("Impossible de retirer cet adhérent.", true);
            return;
        }
        afficherMessage(r.promu() == null ? ""
                : r.promu() + " passe de la liste d'attente à inscrit.", false);
        rafraichir();
    }

    private boolean pointageAutorise() {
        if (seance.getDateSeance().isAfter(LocalDate.now())) {
            afficherMessage("La présence se pointe à partir du jour de la séance.", true);
            return false;
        }
        return true;
    }

    private void pointer(String statut) {
        Participant p = table.getSelectionModel().getSelectedItem();
        if (p == null || !pointageAutorise()) {
            return;
        }
        if ("ATTENTE".equals(p.statut())) {
            afficherMessage("Un adhérent en liste d'attente ne peut pas être pointé.", true);
            return;
        }
        if (dao.marquerPresence(p.inscriptionId(), statut)) {
            afficherMessage("", false);
            rafraichir();
        } else {
            afficherMessage("Le pointage n'a pas pu être enregistré.", true);
        }
    }

    private void tousPresents() {
        if (!pointageAutorise()) {
            return;
        }
        int n = dao.marquerTousPresents(seance.getId());
        afficherMessage(n + " adhérent(s) marqué(s) présent(s).", false);
        rafraichir();
    }

    private void checkIn(TextField scan) {
        String numero = QRCodeUtil.extraireNumero(scan.getText());
        scan.clear();
        if (numero == null) {
            afficherMessage("Scannez le QR de l'adhérent ou saisissez son numéro.", true);
            return;
        }
        Participant cible = table.getItems().stream()
                .filter(p -> numero.equalsIgnoreCase(p.numeroMembre()))
                .findFirst().orElse(null);
        if (cible == null) {
            afficherMessage("Cet adhérent n'est pas inscrit à cette séance.", true);
            return;
        }
        if ("ATTENTE".equals(cible.statut())) {
            afficherMessage("Un adhérent en liste d'attente ne peut pas être pointé.", true);
            return;
        }
        if (!pointageAutorise()) {
            return;
        }
        if (dao.marquerPresence(cible.inscriptionId(), "PRESENT")) {
            afficherMessage(cible.nomComplet() + " marqué présent.", false);
            rafraichir();
        } else {
            afficherMessage("Le pointage n'a pas pu être enregistré.", true);
        }
    }

    private void exporter() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Exporter la liste des participants");
        chooser.setInitialFileName("participants-" + seance.getNom().replaceAll("[^A-Za-z0-9]+", "-")
                + "-" + seance.getDateSeance() + ".csv");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV (Excel)", "*.csv"));
        File fichier = chooser.showSaveDialog(table.getScene().getWindow());
        if (fichier == null) {
            return;
        }
        StringBuilder csv = new StringBuilder("\uFEFFNuméro;Adhérent;Statut\n");
        for (Participant p : table.getItems()) {
            csv.append(cellule(p.numeroMembre())).append(';').append(cellule(p.nomComplet())).append(';')
                    .append(cellule(libelleParticipant(p))).append('\n');
        }
        try {
            Files.writeString(fichier.toPath(), csv.toString(), StandardCharsets.UTF_8);
            afficherMessage("Liste exportée : " + fichier.getName(), false);
        } catch (IOException e) {
            afficherMessage("Export impossible : " + e.getMessage(), true);
        }
    }

    private static String cellule(String valeur) {
        return "\"" + (valeur == null ? "" : valeur.replace("\"", "\"\"")) + "\"";
    }

    private void rafraichir() {
        List<Participant> liste = dao.listerParticipants(seance.getId());
        table.setItems(FXCollections.observableArrayList(liste));
        long attente = liste.stream().filter(p -> "ATTENTE".equals(p.statut())).count();
        long inscrits = liste.size() - attente;
        resume.setText(inscrits + " / " + seance.getCapacite() + " places occupées"
                + (attente > 0 ? " · " + attente + " en liste d'attente" : ""));
    }

    private void afficherMessage(String texte, boolean erreur) {
        message.getStyleClass().removeAll("t-erreur", "t-succes");
        message.getStyleClass().add(erreur ? "t-erreur" : "t-succes");
        message.setText(texte);
    }

    private static String libelle(String statut) {
        return switch (statut == null ? "" : statut) {
            case "PRESENT" -> "Présent";
            case "ABSENT" -> "Absent";
            case "ATTENTE" -> "Liste d'attente";
            default -> "Inscrit";
        };
    }

    private String libelleParticipant(Participant participant) {
        if (!feuilleAppel) {
            return "ATTENTE".equals(participant.statut()) ? "Liste d'attente" : "Inscrit";
        }
        return libelle(participant.statut());
    }
}

