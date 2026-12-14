package com.sallesport.controller;

import java.io.IOException;
import java.io.Writer;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.ResourceBundle;

import com.sallesport.config.ParametresPlateforme;
import com.sallesport.dao.MembreDAO;
import com.sallesport.database.ConnectionManager;
import com.sallesport.exception.DatabaseException;
import com.sallesport.model.Membre;
import com.sallesport.shell.ShellController;
import com.sallesport.shell.VueAvecSaisie;
import com.sallesport.shell.VueGymFit;
import com.sallesport.ui.overlay.Dialogue;
import com.sallesport.ui.overlay.Toast;

import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.stage.FileChooser;
import javafx.stage.Window;

public class ParametresController implements Initializable, VueGymFit, VueAvecSaisie {

    @FXML private Button boutonEnregistrer;
    @FXML private com.sallesport.ui.data.BoutonRetour boutonRetour;
    @FXML private TextField champNomSalle;
    @FXML private TextField champDevise;
    @FXML private TextField champSlogan;
    @FXML private TextField champAdresse;
    @FXML private TextField champTelephone;
    @FXML private TextField champEmail;
    @FXML private TextField champSessionMinutes;
    @FXML private TextField champMdpLongueur;
    @FXML private TextField champTentativesMax;
    @FXML private CheckBox caseSuspendreAuto;
    @FXML private ComboBox<String> choixTheme;
    @FXML private ComboBox<String> choixDensite;
    @FXML private Label noteTheme;
    @FXML private TextField champSeuilAlertes;
    @FXML private Label etatBase;
    @FXML private Label resumeParametres;

    private final ParametresPlateforme parametres = new ParametresPlateforme();

    private Map<String, String> valeursInitiales = new LinkedHashMap<>();

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        choixTheme.getItems().setAll("clair", "sombre");
        choixDensite.getItems().setAll("confort", "compact");

        noteTheme.setText("Le thème sombre est prévu mais non livré : le choix reste enregistré "
                + "pour plus tard sans casser l'affichage aujourd'hui.");

        charger();
    }

    @Override
    public void setShell(ShellController shell) {
        // Branche le bouton retour pose dans le FXML : sans cet appel,
        // le bouton s'affiche mais ne pilote jamais l'historique de la coquille.
        if (boutonRetour != null) {
            boutonRetour.setShell(shell);
        }
    }

    @Override
    public void setNavigationKey(String cle) {
        // Une seule entree « Paramètres » par role concerne cet ecran.
    }

    private void charger() {
        try {
            Map<String, String> toutes = parametres.toutes();
            valeursInitiales = new LinkedHashMap<>(toutes);

            champNomSalle.setText(toutes.get(ParametresPlateforme.SALLE_NOM));
            champDevise.setText(toutes.get(ParametresPlateforme.SALLE_DEVISE));
            champSlogan.setText(toutes.get(ParametresPlateforme.SALLE_SLOGAN));
            champAdresse.setText(toutes.get(ParametresPlateforme.SALLE_ADRESSE));
            champTelephone.setText(toutes.get(ParametresPlateforme.SALLE_TELEPHONE));
            champEmail.setText(toutes.get(ParametresPlateforme.SALLE_EMAIL));

            champSessionMinutes.setText(toutes.get(ParametresPlateforme.SECURITE_SESSION_MINUTES));
            champMdpLongueur.setText(toutes.get(ParametresPlateforme.SECURITE_MDP_LONGUEUR_MIN));
            champTentativesMax.setText(toutes.get(ParametresPlateforme.SECURITE_TENTATIVES_MAX));
            caseSuspendreAuto.setSelected(estVrai(toutes.get(ParametresPlateforme.SECURITE_SUSPENDRE_AUTO)));

            choixTheme.setValue(toutes.get(ParametresPlateforme.APPARENCE_THEME));
            choixDensite.setValue(toutes.get(ParametresPlateforme.APPARENCE_DENSITE));

            champSeuilAlertes.setText(toutes.get(ParametresPlateforme.MAINTENANCE_ALERTES_JOURS));

            majResume(toutes);
            majEtatBase(null);
        } catch (DatabaseException e) {
            majEtatBase(e.getMessage());
            Toast.erreur(champNomSalle, "Impossible de lire les paramètres enregistrés. "
                    + "Les valeurs par défaut sont affichées.");
        }
    }

    @FXML
    private void onEnregistrer() {
        if (!valider()) {
            return;
        }
        Map<String, String> valeurs = collecter();
        boutonEnregistrer.setDisable(true);
        Task<Void> tache = new Task<>() {
            @Override
            protected Void call() {
                parametres.enregistrer(valeurs);
                return null;
            }
        };
        tache.setOnSucceeded(e -> {
            boutonEnregistrer.setDisable(false);
            valeursInitiales = new LinkedHashMap<>(valeurs);
            majResume(parametres.toutes());
            Toast.succes(boutonEnregistrer, "Paramètres de la plateforme enregistrés.");
        });
        tache.setOnFailed(e -> {
            boutonEnregistrer.setDisable(false);
            Throwable cause = tache.getException();
            String message = cause == null || cause.getMessage() == null
                    ? "Les paramètres n'ont pas pu être enregistrés."
                    : cause.getMessage();
            Toast.erreur(boutonEnregistrer, message);
        });
        Thread fil = new Thread(tache, "parametres-enregistrement");
        fil.setDaemon(true);
        fil.start();
    }

    private boolean valider() {
        if (champNomSalle.getText() == null || champNomSalle.getText().isBlank()) {
            champNomSalle.requestFocus();
            Toast.erreur(champNomSalle, "Le nom de la salle est obligatoire.");
            return false;
        }
        String[][] numeriques = {
            {champSessionMinutes.getText(), "durée de session"},
            {champMdpLongueur.getText(), "longueur minimale du mot de passe"},
            {champTentativesMax.getText(), "tentatives avant blocage"},
            {champSeuilAlertes.getText(), "seuil d'alerte des abonnements"}
        };
        for (String[] couple : numeriques) {
            int valeur;
            try {
                valeur = Integer.parseInt(couple[0] == null ? "" : couple[0].trim());
            } catch (NumberFormatException e) {
                Toast.erreur(boutonEnregistrer, "La " + couple[1] + " doit être un nombre entier.");
                return false;
            }
            if (valeur <= 0) {
                Toast.erreur(boutonEnregistrer, "La " + couple[1] + " doit être supérieure à zéro.");
                return false;
            }
        }
        return true;
    }

    private Map<String, String> collecter() {
        Map<String, String> valeurs = new LinkedHashMap<>();
        valeurs.put(ParametresPlateforme.SALLE_NOM, texte(champNomSalle));
        valeurs.put(ParametresPlateforme.SALLE_DEVISE, texte(champDevise));
        valeurs.put(ParametresPlateforme.SALLE_SLOGAN, texte(champSlogan));
        valeurs.put(ParametresPlateforme.SALLE_ADRESSE, texte(champAdresse));
        valeurs.put(ParametresPlateforme.SALLE_TELEPHONE, texte(champTelephone));
        valeurs.put(ParametresPlateforme.SALLE_EMAIL, texte(champEmail));

        valeurs.put(ParametresPlateforme.SECURITE_SESSION_MINUTES, texte(champSessionMinutes));
        valeurs.put(ParametresPlateforme.SECURITE_MDP_LONGUEUR_MIN, texte(champMdpLongueur));
        valeurs.put(ParametresPlateforme.SECURITE_TENTATIVES_MAX, texte(champTentativesMax));
        valeurs.put(ParametresPlateforme.SECURITE_SUSPENDRE_AUTO,
                caseSuspendreAuto.isSelected() ? "true" : "false");

        valeurs.put(ParametresPlateforme.APPARENCE_THEME,
                choixTheme.getValue() == null ? "clair" : choixTheme.getValue());
        valeurs.put(ParametresPlateforme.APPARENCE_DENSITE,
                choixDensite.getValue() == null ? "confort" : choixDensite.getValue());

        valeurs.put(ParametresPlateforme.MAINTENANCE_ALERTES_JOURS, texte(champSeuilAlertes));
        return valeurs;
    }

    @Override
    public boolean aDesModificationsNonEnregistrees() {
        try {
            return !collecter().equals(valeursInitiales);
        } catch (RuntimeException e) {
            // Une saisie illisible ne doit pas bloquer la sortie.
            return false;
        }
    }

    @FXML
    private void onVerifierBase() {
        majEtatBase(null);
    }

    private void majEtatBase(String messageEchec) {
        if (messageEchec != null) {
            etatBase.setText("Indisponible — " + messageEchec);
            return;
        }
        boolean joignable;
        try {
            joignable = ConnectionManager.baseJoignable();
        } catch (RuntimeException e) {
            joignable = false;
        }
        etatBase.setText(joignable
                ? "Connectée. La base de données répond correctement."
                : "Injoignable. Vérifiez que le serveur MySQL est démarré et que les paramètres de connexion sont corrects.");
    }

    @FXML
    private void onExporterAdherents() {
        FileChooser choix = new FileChooser();
        choix.setTitle("Exporter les adhérents");
        choix.getExtensionFilters().add(new FileChooser.ExtensionFilter("Fichier CSV (*.csv)", "*.csv"));
        choix.setInitialFileName("adherents-" + LocalDate.now() + ".csv");
        Window fenetre = boutonEnregistrer.getScene() == null ? null : boutonEnregistrer.getScene().getWindow();
        java.io.File fichier = choix.showSaveDialog(fenetre);
        if (fichier == null) {
            return;
        }
        Task<Integer> tache = new Task<>() {
            @Override
            protected Integer call() throws IOException {
                List<Membre> adherents = new MembreDAO().listerTout();
                try (Writer w = Files.newBufferedWriter(fichier.toPath(), StandardCharsets.UTF_8)) {
                    w.write('\uFEFF');
                    w.write("Numéro;Nom;Prénom;Sexe;Téléphone;E-mail;Statut;Inscription\n");
                    for (Membre m : adherents) {
                        w.write(String.join(";",
                                csv(m.getNumeroMembre()), csv(m.getNom()), csv(m.getPrenom()),
                                csv(m.getSexe()), csv(m.getTelephone()), csv(m.getEmail()),
                                csv(m.getStatut()),
                                csv(m.getDateInscription() == null ? "" : m.getDateInscription().toString())));
                        w.write('\n');
                    }
                }
                return adherents.size();
            }
        };
        tache.setOnSucceeded(e -> Toast.succes(boutonEnregistrer,
                tache.getValue() + " adhérent(s) exporté(s) dans " + fichier.getName() + "."));
        tache.setOnFailed(e -> Toast.erreur(boutonEnregistrer,
                "L'export a échoué : " + messageDe(tache.getException())));
        Thread fil = new Thread(tache, "parametres-export");
        fil.setDaemon(true);
        fil.start();
    }

    @FXML
    private void onReinitialiser() {
        boolean confirme = Dialogue.confirmer(boutonEnregistrer, Dialogue.Ton.DANGER,
                "Rétablir les valeurs par défaut ?",
                "L'identité de la salle, la sécurité, l'apparence et le seuil d'alerte "
                        + "reviendront aux valeurs livrées. Cette action est immédiate.",
                "Rétablir", "Annuler");
        if (!confirme) {
            return;
        }
        Task<Void> tache = new Task<>() {
            @Override
            protected Void call() {
                parametres.enregistrer(ParametresPlateforme.defauts());
                return null;
            }
        };
        tache.setOnSucceeded(e -> {
            charger();
            Toast.succes(boutonEnregistrer, "Valeurs par défaut rétablies.");
        });
        tache.setOnFailed(e -> Toast.erreur(boutonEnregistrer,
                "Le rétablissement a échoué : " + messageDe(tache.getException())));
        Thread fil = new Thread(tache, "parametres-reinitialisation");
        fil.setDaemon(true);
        fil.start();
    }

    private void majResume(Map<String, String> toutes) {
        String nom = toutes.getOrDefault(ParametresPlateforme.SALLE_NOM, "GymFit");
        String devise = toutes.getOrDefault(ParametresPlateforme.SALLE_DEVISE, "FCFA");
        String theme = toutes.getOrDefault(ParametresPlateforme.APPARENCE_THEME, "clair");
        String seuil = toutes.getOrDefault(ParametresPlateforme.MAINTENANCE_ALERTES_JOURS, "7");
        resumeParametres.setText(nom + " · devise " + devise + " · thème " + theme
                + " · alertes abonnements à " + seuil + " jours.");
    }

    private static String texte(TextField champ) {
        return champ.getText() == null ? "" : champ.getText().trim();
    }

    private static boolean estVrai(String brut) {
        if (brut == null) {
            return false;
        }
        String v = brut.trim().toLowerCase(java.util.Locale.ROOT);
        return v.equals("true") || v.equals("oui") || v.equals("1");
    }

    private static String csv(String valeur) {
        if (valeur == null) {
            return "";
        }
        String propre = valeur.replace('\n', ' ').replace(';', ',');
        return propre;
    }

    private static String messageDe(Throwable cause) {
        if (cause == null) {
            return "cause inconnue.";
        }
        return cause.getMessage() == null ? cause.getClass().getSimpleName() : cause.getMessage();
    }
}
