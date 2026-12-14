package com.sallesport.controller;

import com.sallesport.dao.MembreDAO;
import com.sallesport.export.CarteAdherentExport;
import com.sallesport.model.Membre;
import com.sallesport.shell.ShellController;
import com.sallesport.shell.VueGymFit;
import com.sallesport.shell.VueParametre;
import com.sallesport.security.SessionManager;
import com.sallesport.shared.enums.Role;
import com.sallesport.ui.format.Formats;
import com.sallesport.ui.overlay.Dialogue;
import com.sallesport.ui.overlay.Toast;
import com.sallesport.util.MatriculeAffichage;
import com.sallesport.util.QrUtil;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.print.PrinterJob;
import javafx.scene.Node;
import javafx.scene.SnapshotParameters;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Rectangle;
import javafx.stage.FileChooser;
import javafx.stage.Window;

import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.nio.file.Path;
import java.util.Map;
import java.util.ResourceBundle;

public class CarteAdherentController implements Initializable, VueGymFit, VueParametre {

    @FXML private com.sallesport.ui.data.BoutonRetour boutonRetour;
    @FXML private javafx.scene.layout.HBox carteVisuelle;
    @FXML private StackPane zonePhoto;
    @FXML private ImageView photoAdherent;
    @FXML private Label photoInitiales;
    @FXML private Label badgeIdentite;

    @FXML private Label valeurIdCarte;
    @FXML private Label valeurNomComplet;
    @FXML private Label valeurTelephone;
    @FXML private Label valeurEmail;
    @FXML private Label valeurDateNaissance;
    @FXML private Label valeurDateInscription;
    @FXML private Label valeurAdresse;
    @FXML private ImageView imageQr;
    @FXML private Label aideQr;

    @FXML private Button boutonRegenererQr;
    @FXML private Button boutonImprimer;
    @FXML private Button boutonExporterPdf;
    @FXML private Button boutonExporterPng;

    private final MembreDAO membreDAO = new MembreDAO();

    private ShellController shell;
    private Membre membre;
    private WritableImage qrImage;

    @Override
    public void setShell(ShellController shell) {
        this.shell = shell;
        if (boutonRetour != null) {
            boutonRetour.setShell(shell);
        }
    }

    @Override
    public void setDonnee(Object donnee) {
        if (donnee instanceof Membre m) {
            this.membre = m;
            membreDAO.assurerJetonQr(m);
            charger();
        } else if (donnee instanceof Integer id && id > 0) {
            chargerParId(id);
        } else if (donnee instanceof String numero && !numero.isBlank()) {
            chargerParNumero(numero);
        }
    }

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        arrondirPhoto();
        if (boutonRegenererQr != null) {
            boolean administrateur = SessionManager.estConnecte()
                    && SessionManager.getRole() == Role.ADMINISTRATEUR;
            boutonRegenererQr.setVisible(administrateur);
            boutonRegenererQr.setManaged(administrateur);
        }
        if (membre != null) {
            charger();
        }
    }

    private void arrondirPhoto() {
        Rectangle clip = new Rectangle(120, 120);
        clip.setArcWidth(24);
        clip.setArcHeight(24);
        photoAdherent.setClip(clip);
    }

    private void chargerParId(int id) {
        Task<Membre> tache = new Task<>() {
            @Override
            protected Membre call() {
                Membre trouve = membreDAO.rechercherParId(id);
                if (trouve != null) {
                    membreDAO.assurerJetonQr(trouve);
                }
                return trouve;
            }
        };
        tache.setOnSucceeded(e -> {
            membre = tache.getValue();
            charger();
        });
        tache.setOnFailed(e -> Toast.erreur(boutonImprimer, "Impossible de charger l'adhérent."));
        lancer(tache, "gymfit-carte-membre-id");
    }

    private void chargerParNumero(String numero) {
        Task<Membre> tache = new Task<>() {
            @Override
            protected Membre call() {
                Membre trouve = membreDAO.rechercherParNumero(numero);
                if (trouve != null) {
                    membreDAO.assurerJetonQr(trouve);
                }
                return trouve;
            }
        };
        tache.setOnSucceeded(e -> {
            membre = tache.getValue();
            charger();
        });
        tache.setOnFailed(e -> Toast.erreur(boutonImprimer, "Impossible de charger l'adhérent."));
        lancer(tache, "gymfit-carte-membre-numero");
    }

    private void charger() {
        if (membre == null) {
            vider();
            return;
        }
        afficherMembre(membre);
    }

    private void afficherMembre(Membre m) {
        String nom = Formats.nomComplet(m.getPrenom(), m.getNom());
        String matricule = m.getNumeroMembre();
        // Afficher exactement la valeur de la fiche (table membres), sans
        // recalcul : le numero de la carte doit etre celui de l'adherent.
        valeurIdCarte.setText(valeur(matricule));
        valeurNomComplet.setText(valeur(nom));
        valeurTelephone.setText(valeur(m.getTelephone()));
        valeurEmail.setText(valeur(m.getEmail()));
        valeurDateNaissance.setText(m.getDateNaissance() == null ? "—" : Formats.date(m.getDateNaissance()));
        valeurDateInscription.setText(m.getDateInscription() == null ? "—" : Formats.date(m.getDateInscription()));
        valeurAdresse.setText(valeur(m.getAdresse()));
        afficherPhoto(m, nom);
        genererQr(matricule);
    }

    private void afficherPhoto(Membre m, String nom) {
        Image image = chargerImage(m.getPhoto());
        if (image != null && !image.isError()) {
            photoAdherent.setImage(image);
            photoAdherent.setVisible(true);
            photoAdherent.setManaged(true);
            photoInitiales.setVisible(false);
            photoInitiales.setManaged(false);
        } else {
            photoAdherent.setImage(null);
            photoAdherent.setVisible(false);
            photoAdherent.setManaged(false);
            photoInitiales.setText(initiales(nom));
            photoInitiales.setVisible(true);
            photoInitiales.setManaged(true);
        }
    }

    private Image chargerImage(String photo) {
        if (photo == null || photo.isBlank()) {
            return null;
        }
        String url = photo.trim();
        if (url.startsWith("http://") || url.startsWith("https://") || url.startsWith("file:")) {
            return new Image(url, 240, 240, true, true, true);
        }
        try {
            java.io.File fichier = new java.io.File(url);
            if (fichier.exists()) {
                return new Image(fichier.toURI().toString(), 240, 240, true, true, true);
            }
        } catch (Exception ignoree) {
            // Repli sur la ressource embarquee ci-dessous.
        }
        java.net.URL ressource = CarteAdherentController.class.getResource(
                "/" + url.replace(java.io.File.separatorChar, '/'));
        if (ressource != null) {
            return new Image(ressource.toExternalForm(), 240, 240, true, true, true);
        }
        return new Image(url, 240, 240, true, true, true);
    }

    private void genererQr(String numeroMembre) {
        String jeton = membre == null ? null : membre.getQrToken();
        if (numeroMembre == null || numeroMembre.isBlank() || jeton == null || jeton.isBlank()) {
            imageQr.setImage(null);
            aideQr.setText("QR indisponible : le jeton de la carte n'a pas encore été généré.");
            boutonImprimer.setDisable(true);
            boutonExporterPdf.setDisable(true);
            boutonExporterPng.setDisable(true);
            if (boutonRegenererQr != null) {
                boutonRegenererQr.setDisable(false);
            }
            return;
        }
        try {
            qrImage = QrUtil.versImageFx(QrUtil.contenuPresence(numeroMembre, jeton), 220);
            imageQr.setImage(qrImage);
            aideQr.setText("Scannez ce QR à l’accueil : le matricule et le jeton sont vérifiés en temps réel.");
            boutonImprimer.setDisable(false);
            boutonExporterPdf.setDisable(false);
            boutonExporterPng.setDisable(false);
        } catch (RuntimeException e) {
            imageQr.setImage(null);
            aideQr.setText("Génération du QR impossible pour le moment.");
            boutonImprimer.setDisable(true);
            boutonExporterPdf.setDisable(true);
            boutonExporterPng.setDisable(true);
        }
    }

    @FXML
    private void onRegenererQr() {
        if (membre == null || membre.getId() <= 0) {
            Toast.info(boutonRegenererQr, "Aucun adhérent sélectionné.");
            return;
        }
        if (!SessionManager.estConnecte() || SessionManager.getRole() != Role.ADMINISTRATEUR) {
            Toast.erreur(boutonRegenererQr, "Seul un administrateur peut régénérer un QR.");
            return;
        }
        boolean confirme = Dialogue.confirmer(boutonRegenererQr, Dialogue.Ton.DANGER,
                "Régénérer le QR de la carte ?",
                "L'ancienne carte ne fonctionnera plus à l'accueil. À utiliser si la carte est perdue ou volée.",
                "Régénérer le QR", "Annuler");
        if (!confirme) {
            return;
        }
        int identifiant = membre.getId();
        boutonRegenererQr.setDisable(true);
        Task<String> tache = new Task<>() {
            @Override
            protected String call() {
                return membreDAO.regenererJetonQr(identifiant);
            }
        };
        tache.setOnSucceeded(e -> {
            boutonRegenererQr.setDisable(false);
            String nouveau = tache.getValue();
            if (nouveau == null) {
                Toast.erreur(boutonRegenererQr, "Le QR n'a pas pu être régénéré.");
                return;
            }
            membre.setQrToken(nouveau);
            genererQr(membre.getNumeroMembre());
            Toast.succes(boutonRegenererQr, "Nouveau QR généré : l'ancienne carte est invalidée.");
        });
        tache.setOnFailed(e -> {
            boutonRegenererQr.setDisable(false);
            Toast.erreur(boutonRegenererQr, "Régénération impossible : " + messageErreur(tache.getException()));
        });
        lancer(tache, "gymfit-carte-regenerer-qr");
    }

    private void vider() {
        valeurIdCarte.setText("—");
        valeurNomComplet.setText("—");
        valeurTelephone.setText("—");
        valeurEmail.setText("—");
        valeurDateNaissance.setText("—");
        valeurDateInscription.setText("—");
        valeurAdresse.setText("—");
        photoAdherent.setVisible(false);
        photoAdherent.setManaged(false);
        photoInitiales.setText("?");
        photoInitiales.setVisible(true);
        photoInitiales.setManaged(true);
        aideQr.setText("Aucun adhérent sélectionné.");
    }

    @FXML
    private void onImprimer() {
        if (carteVisuelle == null) {
            return;
        }
        PrinterJob job = PrinterJob.createPrinterJob();
        if (job == null) {
            Toast.erreur(boutonImprimer, "Aucune imprimante n'est disponible sur cet appareil.");
            return;
        }
        Window fenetre = fenetre();
        if (!job.showPrintDialog(fenetre)) {
            job.cancelJob();
            return;
        }
        Node copie = cartePourImpression();
        boolean imprime = job.printPage(copie);
        if (imprime && job.endJob()) {
            Toast.succes(boutonImprimer, "Carte envoyée à l'imprimante.");
        } else {
            job.cancelJob();
            Toast.erreur(boutonImprimer, "Impression impossible : vérifiez l'imprimante puis réessayez.");
        }
    }

    @FXML
    private void onExporterPdf() {
        CarteAdherentExport.Donnees donnees = donneesExport();
        if (donnees == null) {
            Toast.info(boutonExporterPdf, "Aucun adhérent à exporter.");
            return;
        }
        FileChooser choix = new FileChooser();
        choix.setTitle("Exporter la carte d'adhérent en PDF");
        choix.getExtensionFilters().add(new FileChooser.ExtensionFilter("PDF (*.pdf)", "*.pdf"));
        choix.setInitialFileName(nomFichier("carte-adherent", ".pdf"));
        File fichier = choix.showSaveDialog(fenetre());
        if (fichier == null) {
            return;
        }
        Task<Void> tache = new Task<>() {
            @Override
            protected Void call() throws IOException {
                CarteAdherentExport.ecrirePdf(fichier.toPath(), donnees);
                return null;
            }
        };
        tache.setOnSucceeded(e -> Toast.succes(boutonExporterPdf, "PDF enregistré : " + fichier.getName()));
        tache.setOnFailed(e -> Toast.erreur(boutonExporterPdf, "Export PDF impossible : " + messageErreur(tache.getException())));
        lancer(tache, "gymfit-carte-pdf");
    }

    @FXML
    private void onExporterPng() {
        if (membre == null) {
            Toast.info(boutonExporterPng, "Aucun adhérent à exporter.");
            return;
        }
        FileChooser choix = new FileChooser();
        choix.setTitle("Exporter la carte d'adhérent en image");
        choix.getExtensionFilters().add(new FileChooser.ExtensionFilter("Image PNG (*.png)", "*.png"));
        choix.setInitialFileName(nomFichier("carte-adherent", ".png"));
        File fichier = choix.showSaveDialog(fenetre());
        if (fichier == null) {
            return;
        }
        WritableImage snapshot = carteVisuelle.snapshot(new SnapshotParameters(), null);
        Task<Void> tache = new Task<>() {
            @Override
            protected Void call() throws IOException {
                CarteAdherentExport.ecrirePng(fichier.toPath(), snapshot);
                return null;
            }
        };
        tache.setOnSucceeded(e -> Toast.succes(boutonExporterPng, "Image enregistrée : " + fichier.getName()));
        tache.setOnFailed(e -> Toast.erreur(boutonExporterPng, "Export PNG impossible : " + messageErreur(tache.getException())));
        lancer(tache, "gymfit-carte-png");
    }

    private CarteAdherentExport.Donnees donneesExport() {
        if (membre == null) {
            return null;
        }
        return new CarteAdherentExport.Donnees(
                valeur(membre.getNumeroMembre()),
                membre.getNumeroMembre(),
                Formats.nomComplet(membre.getPrenom(), membre.getNom()),
                valeur(membre.getTelephone()),
                valeur(membre.getEmail()),
                valeur(membre.getAdresse()),
                membre.getDateNaissance(),
                membre.getDateInscription(),
                photoAdherent.isVisible() ? photoAdherent.snapshot(new SnapshotParameters(), null) : null,
                qrImage
        );
    }

    private Node cartePourImpression() {
        WritableImage image = carteVisuelle.snapshot(new SnapshotParameters(), null);
        ImageView vue = new ImageView(image);
        vue.setPreserveRatio(true);
        vue.setFitWidth(520);
        return vue;
    }

    private String nomFichier(String prefixe, String extension) {
        String numero = membre == null ? "adherent" : MatriculeAffichage.deNumero(membre.getNumeroMembre());
        return prefixe + "-" + numero.replaceAll("[^A-Za-z0-9_-]", "-") + extension;
    }

    private Window fenetre() {
        return carteVisuelle.getScene() == null ? null : carteVisuelle.getScene().getWindow();
    }

    private static String valeur(String valeur) {
        return valeur == null || valeur.isBlank() ? "—" : valeur.trim();
    }

    private static String initiales(String nomComplet) {
        if (nomComplet == null || nomComplet.isBlank()) {
            return "?";
        }
        String[] parties = nomComplet.trim().split("\\s+");
        String premiere = parties[0].substring(0, 1).toUpperCase();
        String seconde = parties.length > 1 ? parties[parties.length - 1].substring(0, 1).toUpperCase() : "";
        return premiere + seconde;
    }

    private static String messageErreur(Throwable e) {
        if (e == null || e.getMessage() == null || e.getMessage().isBlank()) {
            return "vérifiez le fichier cible.";
        }
        return e.getMessage();
    }

    private static void lancer(Task<?> tache, String nom) {
        Thread fil = new Thread(tache, nom);
        fil.setDaemon(true);
        fil.start();
    }
}
