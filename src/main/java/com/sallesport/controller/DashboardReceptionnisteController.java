package com.sallesport.controller;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

import org.kordamp.ikonli.javafx.FontIcon;

import com.sallesport.dao.AbonnementDAO;
import com.sallesport.dao.MembreDAO;
import com.sallesport.dao.PaiementDAO;
import com.sallesport.dao.PresencePhysiqueDAO;
import com.sallesport.dao.PresencePhysiqueDAO.PointageJour;
import com.sallesport.dao.SeanceDAO;
import com.sallesport.model.LigneSeance;
import com.sallesport.model.Membre;
import com.sallesport.model.Seance;
import com.sallesport.shell.ShellController;
import com.sallesport.shell.VueGymFit;
import com.sallesport.ui.data.Avatar;
import com.sallesport.ui.overlay.Toast;
import com.sallesport.util.MatriculeUtil;

import javafx.concurrent.Task;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;


public class DashboardReceptionnisteController implements VueGymFit {

    @FXML
    private Label statAdherents;
    @FXML
    private Label statInscriptionsMois;
    @FXML
    private Label statPaiementsJour;
    @FXML
    private Label statAbonnementsActifs;
    @FXML
    private VBox listeAdherentsRecents;
    @FXML
    private VBox listeSeancesJour;
    @FXML
    private VBox listeInscriptionsJour;
    @FXML
    private VBox listeDerniersPointages;
    @FXML
    private Label resumeDerniersPointages;
    @FXML
    private Label miseAJourPointages;

    private final MembreDAO membreDAO = new MembreDAO();
    private final AbonnementDAO abonnementDAO = new AbonnementDAO();
    private final PaiementDAO paiementDAO = new PaiementDAO();
    private final SeanceDAO seanceDAO = new SeanceDAO();
    private final PresencePhysiqueDAO presencePhysiqueDAO = new PresencePhysiqueDAO();
    private static final DateTimeFormatter FORMAT_JOUR = DateTimeFormatter.ofPattern("dd/MM");
    private static final DateTimeFormatter FORMAT_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter FORMAT_HEURE = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter FORMAT_HEURE_COMPLETE = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final int LIMITE_DERNIERS_POINTAGES = 10;

    private ShellController shell;

    @Override
    public void setShell(ShellController shell) {
        this.shell = shell;
    }

    @FXML
    public void initialize() {
        chargerStatistiques();
        chargerDerniersAdherents();
        chargerSeancesDuJour();
        chargerInscriptionsDuJour();
        chargerDerniersPointages();
    }

    @FXML
    private void allerPresences(ActionEvent event) {
        ouvrirPresences(event);
    }

    private void chargerDerniersPointages() {
        if (listeDerniersPointages == null) {
            return;
        }
        resumeDerniersPointages.setText("Chargement...");
        miseAJourPointages.setText("");

        Task<List<PointageJour>> tache = new Task<>() {
            @Override
            protected List<PointageJour> call() {
                return presencePhysiqueDAO.derniersPointagesDuJour(LIMITE_DERNIERS_POINTAGES);
            }
        };
        tache.setOnSucceeded(e -> afficherDerniersPointages(tache.getValue()));
        tache.setOnFailed(e -> {
            listeDerniersPointages.getChildren().setAll(
                    etatVide("Impossible de charger les pointages", "fa-exclamation-circle"));
            resumeDerniersPointages.setText("Indisponible");
            miseAJourPointages.setText("Mise à jour impossible");
        });
        Thread fil = new Thread(tache, "gymfit-dashboard-derniers-pointages");
        fil.setDaemon(true);
        fil.start();
    }

    private void afficherDerniersPointages(List<PointageJour> pointages) {
        List<PointageJour> lignes = pointages == null ? List.of() : pointages;
        listeDerniersPointages.getChildren().clear();
        if (lignes.isEmpty()) {
            listeDerniersPointages.getChildren().add(
                    etatVide("Aucun pointage enregistré aujourd'hui", "fa-qrcode"));
            resumeDerniersPointages.setText("0 aujourd'hui");
            miseAJourPointages.setText("Mis à jour à " + LocalDateTime.now().format(FORMAT_HEURE_COMPLETE));
            return;
        }

        for (PointageJour pointage : lignes) {
            GridPane ligne = new GridPane();
            ligne.setHgap(10);
            ligne.setAlignment(Pos.CENTER_LEFT);
            ligne.getStyleClass().add("ligne-liste");
            ligne.setMaxWidth(Double.MAX_VALUE);
            ligne.getColumnConstraints().addAll(
                    colonneFixe(60, 70),
                    colonneSouple(180),
                    colonneFixe(90, 120),
                    colonneFixe(100, 130));

            Label heure = new Label(pointage.presentLe() == null ? "—" : pointage.presentLe().format(FORMAT_HEURE));
            heure.getStyleClass().add("ligne-liste__heure");

            VBox adherent = new VBox(2);
            Label nom = new Label(pointage.nomComplet() == null || pointage.nomComplet().isBlank() ? "—" : pointage.nomComplet());
            nom.getStyleClass().add("ligne-liste__titre");
            Label matricule = new Label(MatriculeUtil.versAffichage(pointage.numeroMembre()));
            matricule.getStyleClass().add("ligne-liste__meta");
            adherent.getChildren().addAll(nom, matricule);

            Label source = new Label(pointage.source() == null || pointage.source().isBlank() ? "—" : pointage.source());
            source.getStyleClass().add("ligne-liste__meta");

            Label statut = badgeStatutPointage(pointage.resultat());

            ligne.add(heure, 0, 0);
            ligne.add(adherent, 1, 0);
            ligne.add(source, 2, 0);
            ligne.add(statut, 3, 0);
            listeDerniersPointages.getChildren().add(ligne);
        }

        resumeDerniersPointages.setText(lignes.size() + " affiché(s)");
        miseAJourPointages.setText("Mis à jour à " + LocalDateTime.now().format(FORMAT_HEURE_COMPLETE));
    }

    private Label badgeStatutPointage(String resultat) {
        String valeur = normaliserResultat(resultat);
        String texte;
        String style;
        switch (valeur) {
            case "ACCEPTE":
                texte = "Accepté";
                style = "badge--succes";
                break;
            case "REFUSE":
                texte = "Refusé";
                style = "badge--danger";
                break;
            case "DOUBLON":
            case "DEJA_POINTE":
                texte = "Doublon";
                style = "badge--avertissement";
                break;
            case "ANNULE":
                texte = "Annulé";
                style = "badge--neutre";
                break;
            default:
                texte = valeur.isBlank() ? "—" : valeur;
                style = "badge--neutre";
                break;
        }
        Label badge = new Label(texte);
        badge.getStyleClass().addAll("badge", style);
        return badge;
    }

    private static String normaliserResultat(String valeur) {
        if (valeur == null) {
            return "";
        }
        return valeur.trim().toUpperCase(Locale.ROOT);
    }

    private static ColumnConstraints colonneFixe(double min, double max) {
        ColumnConstraints contrainte = new ColumnConstraints();
        contrainte.setMinWidth(min);
        contrainte.setPrefWidth(max);
        contrainte.setMaxWidth(max);
        return contrainte;
    }

    private static ColumnConstraints colonneSouple(double min) {
        ColumnConstraints contrainte = new ColumnConstraints();
        contrainte.setMinWidth(min);
        contrainte.setHgrow(Priority.ALWAYS);
        contrainte.setFillWidth(true);
        return contrainte;
    }

    private void chargerStatistiques() {
        LocalDate aujourdHui = LocalDate.now();

        statAdherents.setText(String.valueOf(membreDAO.compterMembres()));

        long inscriptionsMois = membreDAO.listerTout().stream()
                .filter(m -> m.getDateInscription() != null
                        && m.getDateInscription().getMonth() == aujourdHui.getMonth()
                        && m.getDateInscription().getYear() == aujourdHui.getYear())
                .count();
        statInscriptionsMois.setText(String.valueOf(inscriptionsMois));

        double totalJour = paiementDAO.listerTout().stream()
                .filter(p -> ("VALIDE".equalsIgnoreCase(p.getStatut()) || "PAYE".equalsIgnoreCase(p.getStatut()))
                        && p.getDatePaiement() != null
                        && p.getDatePaiement().toLocalDate().equals(aujourdHui))
                .mapToDouble(p -> p.getMontant())
                .sum();
        statPaiementsJour.setText(formaterMontant(totalJour));

        long abonnementsActifs = abonnementDAO.listerTout().stream()
                .filter(a -> "ACTIF".equals(a.getStatut()))
                .count();
        statAbonnementsActifs.setText(String.valueOf(abonnementsActifs));
    }

    private void chargerDerniersAdherents() {
        List<Membre> derniers = membreDAO.listerTout().stream()
                .sorted(Comparator.comparing(Membre::getDateInscription,
                        Comparator.nullsLast(Comparator.naturalOrder())).reversed())
                .limit(6)
                .collect(Collectors.toList());

        listeAdherentsRecents.getChildren().clear();
        if (derniers.isEmpty()) {
            listeAdherentsRecents.getChildren().add(etatVide("Aucun adhérent enregistré", "fa-users"));
            return;
        }

        // Une meme photo sur deux lignes fait croire a un doublon de fiche :
        // on ne l'affiche que si elle identifie un seul adherent de la liste.
        Map<String, Long> occurrencesPhotos = derniers.stream()
                .map(Membre::getPhoto)
                .filter(photo -> photo != null && !photo.isBlank())
                .collect(Collectors.groupingBy(photo -> photo, Collectors.counting()));

        for (Membre m : derniers) {
            String nomComplet = m.getPrenom() + " " + m.getNom();

            HBox ligne = new HBox(10);
            ligne.setAlignment(Pos.CENTER_LEFT);
            ligne.getStyleClass().add("ligne-liste");

            VBox infos = new VBox(2);
            infos.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(infos, Priority.ALWAYS);
            Label nom = new Label(nomComplet);
            nom.getStyleClass().add("ligne-liste__titre");
            Label numero = new Label("N° " + m.getNumeroMembre());
            numero.getStyleClass().add("ligne-liste__meta");
            infos.getChildren().addAll(nom, numero);

            Label date = new Label(m.getDateInscription() == null
                    ? "—" : m.getDateInscription().format(FORMAT_JOUR));
            date.getStyleClass().add("ligne-liste__heure");

            ligne.getChildren().addAll(avatar(m, photoDistincte(m.getPhoto(), occurrencesPhotos)),
                    infos, date);
            listeAdherentsRecents.getChildren().add(ligne);
        }
    }

    /**
     * Photo affichable pour une ligne : on ecarte la photo generique de role
     * et toute photo partagee par plusieurs adherents de la liste. L'avatar
     * retombe alors sur les initiales, teintees par le nom.
     */
    private static String photoDistincte(String photo, Map<String, Long> occurrences) {
        if (Avatar.estPhotoAbsente(photo)) {
            return null;
        }
        return occurrences.getOrDefault(photo, 0L) > 1 ? null : photo;
    }

    private void chargerSeancesDuJour() {
        LocalDate aujourdHui = LocalDate.now();
        List<Seance> seances = seanceDAO.listerTout().stream()
                .filter(s -> aujourdHui.equals(s.getDateSeance()))
                .sorted(Comparator.comparing(Seance::getHeureDebut,
                        Comparator.nullsLast(Comparator.naturalOrder())))
                .collect(Collectors.toList());

        listeSeancesJour.getChildren().clear();
        if (seances.isEmpty()) {
            listeSeancesJour.getChildren().add(etatVide("Aucune séance aujourd'hui", "fa-calendar"));
            return;
        }

        for (Seance s : seances) {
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
            Label coach = new Label((s.getNomCoach() == null || s.getNomCoach().isBlank())
                    ? "Sans coach attribué" : "Coach " + s.getNomCoach());
            coach.getStyleClass().add("ligne-liste__meta");
            infos.getChildren().addAll(nom, coach);

            Label heure = new Label(plageHoraire(s));
            heure.getStyleClass().add("ligne-liste__heure");

            ligne.getChildren().addAll(barre, infos, heure);
            listeSeancesJour.getChildren().add(ligne);
        }
    }

    private void chargerInscriptionsDuJour() {
        LocalDate aujourdHui = LocalDate.now();
        List<LigneSeance> seances = seanceDAO.listerPlanning().stream()
                .filter(s -> aujourdHui.equals(s.getDateSeance()))
                .collect(Collectors.toList());

        listeInscriptionsJour.getChildren().clear();
        if (seances.isEmpty()) {
            listeInscriptionsJour.getChildren().add(etatVide("Aucune séance à inscrire aujourd'hui", "fa-user-plus"));
            return;
        }

        for (LigneSeance s : seances) {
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
            StringBuilder meta = new StringBuilder();
            if (s.getNomCoach() != null && !s.getNomCoach().isBlank()) {
                meta.append("Coach ").append(s.getNomCoach()).append(" · ");
            }
            meta.append(s.getInscrits()).append('/').append(s.getCapacite()).append(" inscrits");
            if (s.getEnAttente() > 0) {
                meta.append(" · ").append(s.getEnAttente()).append(" en attente");
            } else if (s.getPlacesLibres() > 0) {
                meta.append(" · ").append(s.getPlacesLibres()).append(" place(s) libre(s)");
            }
            Label details = new Label(meta.toString());
            details.getStyleClass().add("ligne-liste__meta");
            details.setWrapText(true);
            infos.getChildren().addAll(nom, details);

            Label statut = new Label(s.getStatut());
            statut.getStyleClass().add("ligne-liste__heure");

            boolean inscriptionFermee = s.isAnnulee() || "Terminée".equals(s.getStatut());
            Button boutonInscrire = new Button("Inscrire…");
            boutonInscrire.getStyleClass().addAll("btn", "btn--secondaire", "btn--sm");
            boutonInscrire.setDisable(inscriptionFermee);
            boutonInscrire.setOnAction(e -> ouvrirInscription(s));

            ligne.getChildren().addAll(barre, infos, statut, boutonInscrire);
            listeInscriptionsJour.getChildren().add(ligne);
        }
    }

    private void ouvrirInscription(LigneSeance seance) {
        if (listeInscriptionsJour.getScene() == null) {
            return;
        }
        ParticipantsDialogue.afficher(listeInscriptionsJour.getScene().getWindow(), seance, seanceDAO);
        chargerInscriptionsDuJour();
        chargerSeancesDuJour();
    }

    // =====================================================
    // NAVIGATION : tout passe par la coquille
    // =====================================================

    @FXML
    private void nouvelleInscription(ActionEvent event) {
        ouvrirFormulaire("ajouter-membre", "Nouvelle inscription");
    }
    @FXML
    private void enregistrerPaiement(ActionEvent event) {
        ouvrirFormulaire("ajouter-paiement", "Enregistrer un paiement");
    }
    @FXML
    private void ouvrirPresences(ActionEvent event) {
        ouvrir("presences");
    }
    @FXML
    private void voirTousAdherents(ActionEvent event) {
        ouvrir("membres");
    }

    private void ouvrirFormulaire(String ecran, String libelle) {
        if (shell != null) {
            shell.ouvrirEcran(ecran, libelle);
        }
    }

    private void ouvrir(String cle) {
        if (shell != null) {
            shell.ouvrir(cle);
        }
    }

    private StackPane avatar(Membre membre, String photo) {
        String nomComplet = (membre.getPrenom() + " " + membre.getNom()).trim();
        // L'identifiant fixe la teinte : deux homonymes restent distincts.
        return new Avatar(nomComplet, Avatar.Taille.NORMAL, photo, membre.getId());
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

    private String plageHoraire(Seance s) {
        return heureCourte(s.getHeureDebut()) + " – " + heureCourte(s.getHeureFin());
    }

    private String heureCourte(java.time.LocalTime heure) {
        return heure == null ? "--:--" : heure.toString().substring(0, 5);
    }

    private String formaterMontant(double montant) {
        return String.format("%,.0f", montant).replace(',', ' ');
    }
}
