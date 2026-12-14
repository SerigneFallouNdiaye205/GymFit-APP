package com.sallesport.ui.overlay;

import com.sallesport.exception.AuthorizationException;
import com.sallesport.model.FactureDetail;
import com.sallesport.payment.FacturePdfService;
import com.sallesport.payment.ImpressionFacture;
import com.sallesport.security.CurrentUser;
import com.sallesport.security.SessionManager;
import com.sallesport.service.FactureService;
import com.sallesport.shared.enums.Role;
import com.sallesport.ui.facture.FactureView;
import com.sallesport.ui.theme.ThemeManager;

import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.stage.FileChooser;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Boîte de dialogue d'aperçu d'une facture.
 *
 * <p>Trois actions sont toujours disponibles : imprimer en A4, exporter en
 * PDF et fermer. Un administrateur dispose en plus de l'annulation de la
 * facture, avec confirmation et trace dans {@code logs_actions}.</p>
 *
 * <p>Toutes les opérations longues (export, annulation) passent par une
 * {@link Task} : le thread JavaFX n'exécute jamais de requête JDBC ni
 * d'écriture disque.</p>
 */
public final class FactureDialogue {

    private FactureDialogue() {
    }

    /**
     * Ouvre l'aperçu en modal.
     *
     * @param source         nœud appelant (fenêtre parente et support des toasts)
     * @param detail         facture à afficher
     * @param service        service des factures ; peut être nul pour un aperçu
     *                       de démonstration sans base de données
     * @param apresChangement action exécutée après une annulation réussie
     */
    public static void afficher(Node source, FactureDetail detail, FactureService service,
                                Runnable apresChangement) {
        Objects.requireNonNull(detail, "detail");

        FactureView vue = new FactureView();
        vue.afficher(detail);

        Window proprietaire = source == null || source.getScene() == null
                ? null : source.getScene().getWindow();

        Stage stage = new Stage();
        if (proprietaire != null) {
            stage.initOwner(proprietaire);
        }
        stage.initModality(Modality.WINDOW_MODAL);
        stage.setTitle("Facture N° " + detail.getNumero());
        stage.setMinWidth(820);
        stage.setMinHeight(640);

        ScrollPane defilement = new ScrollPane(vue);
        defilement.setFitToWidth(true);
        defilement.setPannable(true);
        defilement.getStyleClass().add("defilement-facture");

        Button boutonImprimer = new Button("Imprimer");
        boutonImprimer.getStyleClass().addAll("btn", "btn--primaire");
        boutonImprimer.setDefaultButton(true);

        Button boutonExporter = new Button("Exporter en PDF");
        boutonExporter.getStyleClass().addAll("btn", "btn--secondaire");

        Button boutonFermer = new Button("Fermer");
        boutonFermer.getStyleClass().addAll("btn", "btn--secondaire");

        Button boutonAnnuler = new Button("Annuler la facture");
        boutonAnnuler.getStyleClass().addAll("btn", "btn--danger");
        boolean peutAnnuler = service != null
                && estAdministrateur()
                && !detail.estAnnulee()
                && !detail.estAvoir();
        boutonAnnuler.setVisible(peutAnnuler);
        boutonAnnuler.setManaged(peutAnnuler);

        Region espace = new Region();
        HBox.setHgrow(espace, Priority.ALWAYS);

        HBox barreActions = new HBox(10, boutonAnnuler, espace,
                boutonExporter, boutonImprimer, boutonFermer);
        barreActions.setAlignment(Pos.CENTER_LEFT);
        barreActions.setPadding(new Insets(12, 20, 12, 20));
        barreActions.getStyleClass().add("barre-actions");

        BorderPane racine = new BorderPane(defilement);
        racine.setBottom(barreActions);
        racine.getStyleClass().add("dialogue-facture");

        Scene scene = new Scene(racine, 980, 980);
        ThemeManager.appliquer(scene);
        stage.setScene(scene);

        ExecutorService executant = Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(runnable, "gymfit-facture-dialogue");
            thread.setDaemon(true);
            return thread;
        });
        stage.setOnHidden(evenement -> executant.shutdownNow());

        boutonFermer.setOnAction(evenement -> stage.close());

        boutonImprimer.setOnAction(evenement -> {
            try {
                boolean imprime = ImpressionFacture.imprimer(vue.getCarteFacture(), stage);
                if (imprime) {
                    Toast.succes(source, "Facture de " + detail.getNumero()
                            + " envoyée à l'imprimante.");
                }
            } catch (ImpressionFacture.PrinterException | RuntimeException erreur) {
                Toast.erreur(source, message(erreur));
            }
        });

        boutonExporter.setOnAction(evenement -> {
            File cible = choisirFichier(stage, detail);
            if (cible == null) {
                return;
            }
            Path chemin = avecExtensionPdf(cible.toPath());

            Task<Path> tache = new Task<>() {
                @Override
                protected Path call() throws Exception {
                    Path fichier = new FacturePdfService().exporterVers(detail, chemin);
                    if (service != null && detail.getId() > 0) {
                        service.enregistrerCheminPdf(detail.getId(), fichier.toString());
                    }
                    return fichier;
                }
            };

            desactiver(boutonImprimer, boutonExporter, boutonAnnuler);
            tache.setOnSucceeded(evenementTache -> {
                reactiver(boutonImprimer, boutonExporter, boutonAnnuler);
                Toast.succes(source, "Facture PDF exportée : " + tache.getValue());
            });
            tache.setOnFailed(evenementTache -> {
                reactiver(boutonImprimer, boutonExporter, boutonAnnuler);
                Toast.erreur(source, "Export impossible : " + message(tache.getException()));
            });
            executant.execute(tache);
        });

        boutonAnnuler.setOnAction(evenement ->
                demanderAnnulation(source, stage, service, detail, apresChangement,
                        executant, boutonImprimer, boutonExporter, boutonAnnuler));

        stage.showAndWait();
    }

    private static boolean estAdministrateur() {
        try {
            CurrentUser utilisateur = SessionManager.getUtilisateur();
            return utilisateur != null && utilisateur.role() == Role.ADMINISTRATEUR;
        } catch (AuthorizationException e) {
            return false;
        }
    }

    private static File choisirFichier(Window proprietaire, FactureDetail detail) {
        FileChooser choix = new FileChooser();
        choix.setTitle("Exporter la facture en PDF");
        choix.setInitialFileName("Facture-" + detail.getNumero() + ".pdf");
        choix.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("Document PDF", "*.pdf"));

        Path dossier = Path.of(System.getProperty("user.home"), "GymFit", "factures");
        if (Files.isDirectory(dossier)) {
            choix.setInitialDirectory(dossier.toFile());
        }
        return choix.showSaveDialog(proprietaire);
    }

    private static Path avecExtensionPdf(Path chemin) {
        String nom = chemin.toString();
        if (nom.toLowerCase(Locale.ROOT).endsWith(".pdf")) {
            return chemin;
        }
        return Path.of(nom + ".pdf");
    }

    private static void demanderAnnulation(Node source, Stage stage, FactureService service,
                                           FactureDetail detail, Runnable apresChangement,
                                           ExecutorService executant, Node... boutons) {
        if (service == null || !estAdministrateur()) {
            return;
        }

        boolean confirme = Dialogue.confirmer(source, Dialogue.Ton.DANGER,
                "Annuler la facture N° " + detail.getNumero() + " ?",
                "Cette action est définitive et sera enregistrée dans le journal des actions. "
                        + "Si un remboursement est nécessaire, créez ensuite un avoir.",
                "Annuler la facture", "Conserver la facture");
        if (!confirme) {
            return;
        }

        Task<Void> tache = new Task<>() {
            @Override
            protected Void call() {
                service.annuler(detail.getId());
                return null;
            }
        };

        desactiver(boutons);
        tache.setOnSucceeded(evenement -> {
            reactiver(boutons);
            stage.close();
            if (apresChangement != null) {
                apresChangement.run();
            }
            Toast.succes(source, "Facture N° " + detail.getNumero() + " annulée.");
        });
        tache.setOnFailed(evenement -> {
            reactiver(boutons);
            Toast.erreur(source, "Annulation impossible : " + message(tache.getException()));
        });
        executant.execute(tache);
    }

    private static void desactiver(Node... noeuds) {
        for (Node noeud : noeuds) {
            if (noeud != null) {
                noeud.setDisable(true);
            }
        }
    }

    private static void reactiver(Node... noeuds) {
        for (Node noeud : noeuds) {
            if (noeud != null) {
                noeud.setDisable(false);
            }
        }
    }

    private static String message(Throwable erreur) {
        if (erreur == null) {
            return "Une erreur inconnue est survenue.";
        }
        Throwable cause = erreur;
        while (cause.getCause() != null && cause.getCause() != cause) {
            cause = cause.getCause();
        }
        String texte = cause.getMessage();
        return texte == null || texte.isBlank()
                ? cause.getClass().getSimpleName()
                : texte;
    }
}
