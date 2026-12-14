package com.sallesport.controller;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.kordamp.ikonli.javafx.FontIcon;

import com.sallesport.dao.AbonnementDAO;
import com.sallesport.dao.MembreDAO;
import com.sallesport.dao.PaiementDAO;
import com.sallesport.dao.ParcoursMembreService;
import com.sallesport.dao.SeanceDAO;
import com.sallesport.model.LigneSeance;
import com.sallesport.model.Membre;
import com.sallesport.model.Seance;
import com.sallesport.service.PresenceService;
import com.sallesport.service.ResultatScan;
import com.sallesport.shell.ShellController;
import com.sallesport.shell.VueGymFit;
import com.sallesport.ui.data.Avatar;
import com.sallesport.ui.overlay.Sons;
import com.sallesport.ui.overlay.Toast;
import com.sallesport.util.MatriculeAffichage;
import com.sallesport.util.QRCodeUtil;
import com.sallesport.util.QrUtil;

import javafx.concurrent.Task;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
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
    private VBox listePresencesJour;
    @FXML
    private TextField champNumeroScanne;
    @FXML
    private Label apercuAdherent;
    @FXML
    private Button boutonPresence;
    @FXML
    private HBox bandeauScan;
    @FXML
    private StackPane photoScan;
    @FXML
    private FontIcon iconeScan;
    @FXML
    private Label titreScan;
    @FXML
    private Label detailScan;

    private final MembreDAO membreDAO = new MembreDAO();
    private final AbonnementDAO abonnementDAO = new AbonnementDAO();
    private final PaiementDAO paiementDAO = new PaiementDAO();
    private final SeanceDAO seanceDAO = new SeanceDAO();
    private final ParcoursMembreService parcoursMembreService = new ParcoursMembreService();
    private final PresenceService presenceService = new PresenceService();
    private static final DateTimeFormatter FORMAT_JOUR = DateTimeFormatter.ofPattern("dd/MM");
    private static final DateTimeFormatter FORMAT_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter FORMAT_HEURE = DateTimeFormatter.ofPattern("HH:mm");

    private enum TonRetour {
        SUCCES("succes", "fa-check-circle"),
        AVERTISSEMENT("avertissement", "fa-exclamation-triangle"),
        ERREUR("erreur", "fa-times-circle"),
        INFO("info", "fa-info-circle");

        private final String classe;
        private final String icone;

        TonRetour(String classe, String icone) {
            this.classe = classe;
            this.icone = icone;
        }
    }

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
        chargerPresencesDuJour();

        champNumeroScanne.requestFocus();

        champNumeroScanne.textProperty().addListener((o, ancien, nouveau) -> {
            QrUtil.Contenu qr = QrUtil.analyser(nouveau);
            String numero;
            if (qr != null) {
                numero = qr.matriculeAffiche();
            } else {
                String technique = QRCodeUtil.extraireNumero(nouveau);
                numero = technique == null ? null : MatriculeAffichage.deNumero(technique);
            }
            apercuAdherent.setText(numero == null
                    ? "" : "Prêt à pointer l'adhérent " + numero);
        });
    }

    @FXML
    private void onEnregistrerPresence(ActionEvent event) {
        String brut = champNumeroScanne.getText();
        if (brut == null || brut.isBlank()) {
            retourScan(TonRetour.ERREUR, null, "Aucun code lu",
                    "Scannez la carte de l'adhérent ou saisissez son numéro.");
            Sons.erreur();
            champNumeroScanne.requestFocus();
            return;
        }
        // Un lecteur peut declarer deux fois la meme lecture : on ignore la
        // seconde tant que la premiere n'est pas terminee, sinon la presence
        // serait enregistree en double.
        if (boutonPresence.isDisable()) {
            return;
        }
        boutonPresence.setDisable(true);

        // Un vrai QR porte le jeton : il doit passer par le service qui
        // verifie le matricule ET le jeton, jamais par la simple recherche
        // par numero (sinon un QR fabrique a la main suffirait).
        if (QrUtil.analyser(brut) != null) {
            pointerParQr(brut);
            return;
        }

        String numero = QRCodeUtil.extraireNumero(brut);
        String source = "MANUEL";
        if (numero == null) {
            boutonPresence.setDisable(false);
            retourScan(TonRetour.ERREUR, null, "Aucun code lu",
                    "Scannez la carte de l'adhérent ou saisissez son numéro.");
            Sons.erreur();
            champNumeroScanne.requestFocus();
            return;
        }

        Task<Membre> recherche = new Task<>() {
            @Override
            protected Membre call() {
                return membreDAO.rechercherParNumero(numero);
            }
        };
        recherche.setOnSucceeded(e -> {
            boutonPresence.setDisable(false);
            Membre membre = recherche.getValue();
            if (membre == null) {
                retourScan(TonRetour.ERREUR, null, "Adhérent introuvable",
                        "Aucun adhérent ne correspond au numéro " + numero
                                + ". Vérifiez la carte ou recherchez la fiche par nom.");
                Sons.erreur();
                champNumeroScanne.requestFocus();
                return;
            }
            enregistrerPresence(membre, source);
        });
        recherche.setOnFailed(e -> {
            boutonPresence.setDisable(false);
            retourScan(TonRetour.ERREUR, null, "Lecture impossible",
                    "La base de données ne répond pas. Réessayez dans un instant.");
            Sons.erreur();
            champNumeroScanne.requestFocus();
        });
        Thread fil = new Thread(recherche, "gymfit-recherche-qr");
        fil.setDaemon(true);
        fil.start();
    }

    @FXML
    private void onEffacerSaisie(ActionEvent event) {
        champNumeroScanne.clear();
        masquerRetourScan();
        champNumeroScanne.requestFocus();
    }

    private void pointerParQr(String contenu) {
        Task<ResultatScan> tache = new Task<>() {
            @Override
            protected ResultatScan call() {
                return presenceService.pointerParQr(contenu);
            }
        };
        tache.setOnSucceeded(e -> {
            boutonPresence.setDisable(false);
            afficherResultatScan(tache.getValue());
            champNumeroScanne.clear();
            champNumeroScanne.requestFocus();
            chargerPresencesDuJour();
            chargerStatistiques();
        });
        tache.setOnFailed(e -> {
            boutonPresence.setDisable(false);
            Throwable cause = tache.getException();
            retourScan(TonRetour.ERREUR, null, "Pointage impossible",
                    cause != null && cause.getMessage() != null
                            ? cause.getMessage()
                            : "La base de données ne répond pas.");
            Sons.erreur();
            champNumeroScanne.clear();
            champNumeroScanne.requestFocus();
        });
        Thread fil = new Thread(tache, "gymfit-pointage-qr");
        fil.setDaemon(true);
        fil.start();
    }

    private void afficherResultatScan(ResultatScan resultat) {
        if (resultat == null) {
            retourScan(TonRetour.ERREUR, null, "Pointage impossible",
                    "Le service de pointage n'a renvoyé aucun résultat.");
            Sons.erreur();
            return;
        }
        String matricule = resultat.numeroMembre() == null
                ? "" : MatriculeAffichage.deNumero(resultat.numeroMembre());
        String identite = (matricule.isBlank() ? "" : matricule + " · ")
                + (resultat.nomComplet() == null ? "" : resultat.nomComplet());

        switch (resultat.statut()) {
            case ACCEPTE -> {
                retourScan(TonRetour.SUCCES, resultat.nomComplet(), resultat.photo(),
                        "Présence enregistrée",
                        identite + " · " + resultat.message());
                Sons.succes();
            }
            case DEJA_POINTE -> {
                retourScan(TonRetour.AVERTISSEMENT, resultat.nomComplet(), resultat.photo(),
                        "Déjà pointé", identite + " · " + resultat.message());
                Sons.avertissement();
            }
            case REFUSE -> {
                retourScan(TonRetour.ERREUR, resultat.nomComplet(), resultat.photo(),
                        "Pointage refusé", resultat.message());
                Sons.erreur();
            }
        }
    }

    private void enregistrerPresence(Membre membre, String source) {
        boutonPresence.setDisable(true);
        Task<ParcoursMembreService.ResultatPresence> tache = new Task<>() {
            @Override
            protected ParcoursMembreService.ResultatPresence call() {
                return parcoursMembreService.enregistrerPresence(membre.getId(), source, null);
            }
        };
        tache.setOnSucceeded(e -> {
            boutonPresence.setDisable(false);
            ParcoursMembreService.ResultatPresence resultat = tache.getValue();
            retourPresence(membre, resultat);
            champNumeroScanne.clear();
            champNumeroScanne.requestFocus();
            // On ne relit la feuille d'appel que si une nouvelle presence a
            // ete creee : un doublon ne doit rien ajouter a la liste.
            if (!resultat.dejaPresent()) {
                chargerPresencesDuJour();
                chargerStatistiques();
            }
        });
        tache.setOnFailed(e -> {
            boutonPresence.setDisable(false);
            Throwable cause = tache.getException();
            // Les erreurs metier (permission, fiche introuvable...) portent
            // un message destiné à l'utilisateur ; le reste est technique.
            retourScan(TonRetour.ERREUR, membre, "Enregistrement impossible",
                    cause != null && cause.getMessage() != null
                            ? cause.getMessage()
                            : "La base de données ne répond pas.");
            Sons.erreur();
            champNumeroScanne.clear();
            champNumeroScanne.requestFocus();
        });
        Thread fil = new Thread(tache, "gymfit-pointage-qr");
        fil.setDaemon(true);
        fil.start();
    }

    private void retourPresence(Membre membre, ParcoursMembreService.ResultatPresence resultat) {
        String nom = (membre.getPrenom() + " " + membre.getNom()).trim();
        String reference = membre.getNumeroMembre() == null || membre.getNumeroMembre().isBlank()
                ? "" : " (" + membre.getNumeroMembre() + ")";

        if (resultat.dejaPresent()) {
            String heure = resultat.dejaLe() == null ? "aujourd'hui"
                    : "? " + resultat.dejaLe().toLocalTime().format(FORMAT_HEURE);
            retourScan(TonRetour.AVERTISSEMENT, membre, "Pr?sence d?j? enregistr?e",
                    nom + reference + " est d?j? point? " + heure
                            + ". Cette carte a d?j? ?t? scann?e aujourd'hui, aucune nouvelle pr?sence n'a ?t? ajout?e.");
            Sons.avertissement();
            return;
        }

        String heure = java.time.LocalTime.now().format(FORMAT_HEURE);
        String base = nom + reference + " · présence enregistrée à " + heure;

        if (resultat.abonnement() == ParcoursMembreService.EtatAbonnement.EXPIRE) {
            String fin = resultat.finAbonnement() == null ? ""
                    : " le " + resultat.finAbonnement().format(FORMAT_DATE);
            retourScan(TonRetour.AVERTISSEMENT, membre,
                    "Présence enregistrée — abonnement expiré",
                    base + " · abonnement expiré" + fin + ". Régularisation à prévoir.");
            Sons.avertissement();
            return;
        }
        if (resultat.abonnement() == ParcoursMembreService.EtatAbonnement.AUCUN) {
            retourScan(TonRetour.AVERTISSEMENT, membre,
                    "Présence enregistrée — aucun abonnement",
                    base + " · aucun abonnement actif. Régularisation à prévoir.");
            Sons.avertissement();
            return;
        }
        if (membre.getStatut() != null && !"ACTIF".equalsIgnoreCase(membre.getStatut())) {
            retourScan(TonRetour.AVERTISSEMENT, membre,
                    "Présence enregistrée — compte adhérent inactif",
                    base + " · le compte est " + membre.getStatut().toLowerCase()
                            + ". Voir l'administrateur.");
            Sons.avertissement();
            return;
        }

        String fin = resultat.finAbonnement() == null ? ""
                : " · abonnement actif jusqu'au " + resultat.finAbonnement().format(FORMAT_DATE);
        retourScan(TonRetour.SUCCES, membre, "Présence enregistrée", base + fin + ".");
        Sons.succes();
    }

    private void retourScan(TonRetour ton, Membre membre, String titre, String detail) {
        String nom = membre == null ? null : (membre.getPrenom() + " " + membre.getNom()).trim();
        String photo = membre == null ? null : membre.getPhoto();
        retourScan(ton, nom, photo, titre, detail);
    }

    private void retourScan(TonRetour ton, String nomComplet, String photo,
                            String titre, String detail) {
        bandeauScan.getStyleClass().removeAll(
                "bandeau-scan--succes", "bandeau-scan--avertissement",
                "bandeau-scan--erreur", "bandeau-scan--info");
        bandeauScan.getStyleClass().add("bandeau-scan--" + ton.classe);
        iconeScan.setIconLiteral(ton.icone);
        titreScan.setText(titre);
        detailScan.setText(detail == null ? "" : detail);
        detailScan.setVisible(detail != null && !detail.isBlank());
        detailScan.setManaged(detail != null && !detail.isBlank());

        photoScan.getChildren().clear();
        boolean avecIdentite = nomComplet != null && !nomComplet.isBlank();
        if (avecIdentite) {
            photoScan.getChildren().add(new Avatar(nomComplet, Avatar.Taille.MOYEN, photo));
        }
        photoScan.setVisible(avecIdentite);
        photoScan.setManaged(avecIdentite);
        bandeauScan.setVisible(true);
        bandeauScan.setManaged(true);
    }

    private void masquerRetourScan() {
        bandeauScan.setVisible(false);
        bandeauScan.setManaged(false);
        photoScan.getChildren().clear();
    }

    private void chargerPresencesDuJour() {
        List<MembreDAO.PresenceJour> presences = membreDAO.listerPresencesDuJour();

        listePresencesJour.getChildren().clear();
        if (presences.isEmpty()) {
            listePresencesJour.getChildren().add(etatVide("Aucune présence aujourd'hui", "fa-qrcode"));
            return;
        }

        for (MembreDAO.PresenceJour p : presences) {
            HBox ligne = new HBox(10);
            ligne.setAlignment(Pos.CENTER_LEFT);
            ligne.getStyleClass().add("ligne-liste");

            Region barre = new Region();
            barre.getStyleClass().add("barre-accent");

            VBox infos = new VBox(2);
            infos.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(infos, Priority.ALWAYS);
            Label nom = new Label(p.nomComplet());
            nom.getStyleClass().add("ligne-liste__titre");
            Label source = new Label("Source : " + (p.source() == null ? "—" : p.source()));
            source.getStyleClass().add("ligne-liste__meta");
            infos.getChildren().addAll(nom, source);

            Label heure = new Label(p.presentLe().toLocalTime().format(FORMAT_HEURE));
            heure.getStyleClass().add("ligne-liste__heure");

            ligne.getChildren().addAll(barre, infos, heure);
            listePresencesJour.getChildren().add(ligne);
        }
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
