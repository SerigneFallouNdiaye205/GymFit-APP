package com.sallesport.ui.facture;

import com.sallesport.model.FactureDetail;
import com.sallesport.model.LigneFacture;
import com.sallesport.model.StatutFacture;
import com.sallesport.ui.format.Formats;
import com.sallesport.util.QrUtil;

import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.Text;

import java.util.List;

/**
 * Contrôleur de l'aperçu de facture (facture-view.fxml).
 * Le composant est réutilisable : il suffit d'appeler
 * {@link #afficher(FactureDetail)}.
 */
public class FactureViewController {

    private static final String CLASSE_PAYEE = "pastille-payee";
    private static final String CLASSE_ATTENTE = "pastille-attente";
    private static final String CLASSE_ANNULEE = "pastille-annulee";

    @FXML
    private VBox carteFacture;
    @FXML
    private Label titreDocument;
    @FXML
    private Label numeroFacture;
    @FXML
    private Label dateFacture;
    @FXML
    private Label mentionAvoir;
    @FXML
    private Label adherentNom;
    @FXML
    private Label adherentNumero;
    @FXML
    private Label adherentTelephone;
    @FXML
    private Label modePaiement;
    @FXML
    private Label referencePaiement;
    @FXML
    private Label statutPill;
    @FXML
    private VBox conteneurLignes;
    @FXML
    private Label sousTotal;
    @FXML
    private Label remise;
    @FXML
    private Label libelleTotal;
    @FXML
    private Label montantTotal;
    @FXML
    private Label piedTexte;
    @FXML
    private ImageView qrCode;

    /** Remplit la vue avec une facture complète. */
    public void afficher(FactureDetail detail) {
        if (detail == null) {
            throw new IllegalArgumentException("La facture à afficher est obligatoire.");
        }

        titreDocument.setText(detail.titreDocument());
        numeroFacture.setText("N° " + detail.getNumero());
        dateFacture.setText(Formats.date(detail.getDateEmission()));

        String avoir = detail.mentionAvoir();
        mentionAvoir.setText(avoir);
        mentionAvoir.setVisible(!avoir.isBlank());
        mentionAvoir.setManaged(!avoir.isBlank());

        adherentNom.setText(detail.nomAdherent().isBlank() ? "Adhérent" : detail.nomAdherent());
        adherentNumero.setText(detail.numeroAdherent().isBlank()
                ? "Matricule non renseigné"
                : "Adhérent n° " + detail.numeroAdherent());
        adherentTelephone.setText(detail.telephoneAdherent().isBlank()
                ? "Téléphone non renseigné"
                : detail.telephoneAdherent());

        modePaiement.setText(detail.libelleModePaiement());
        referencePaiement.setText(detail.referencePaiement().isBlank()
                ? "Réf. non renseignée"
                : "Réf. " + detail.referencePaiement());

        appliquerStatut(detail.getStatut());

        construireLignes(detail.getLignes());

        sousTotal.setText(Formats.montant(detail.getSousTotal()));
        remise.setText(Formats.montant(detail.getRemise()));
        libelleTotal.setText(detail.libelleTotal());
        montantTotal.setText(Formats.montant(detail.getTotal()));
        ajusterTailleTotaux(detail.libelleTotal(), Formats.montant(detail.getTotal()));

        piedTexte.setText(detail.textePied());

        if (detail.getNumero() != null && !detail.getNumero().isBlank()) {
            qrCode.setImage(QrUtil.versImageFx(detail.getNumero(), 256));
        } else {
            qrCode.setImage(null);
        }
    }

    /**
     * Le bloc de total mesure 370 px avec 20 px de marge de chaque côté.
     * "Total remboursé" et les montants négatifs sont plus larges : on réduit
     * légèrement la police pour qu'ils restent sur une seule ligne, comme
     * dans le PDF.
     */
    private void ajusterTailleTotaux(String libelle, String montant) {
        double disponible = 370 - 2 * 20;
        double taille = 26;
        while (taille > 15 && encombrement(libelle, montant, taille) > disponible) {
            taille -= 0.5;
        }
        String style = "-fx-font-size: " + taille + "px;";
        libelleTotal.setStyle(style);
        montantTotal.setStyle(style);
    }

    private static double encombrement(String libelle, String montant, double taille) {
        Text texteLibelle = new Text(libelle);
        texteLibelle.setFont(Font.font("Segoe UI", FontWeight.BOLD, taille));
        Text texteMontant = new Text(montant);
        texteMontant.setFont(Font.font("Segoe UI", FontWeight.BOLD, taille));
        return texteLibelle.getLayoutBounds().getWidth()
                + texteMontant.getLayoutBounds().getWidth() + 8;
    }

    private void appliquerStatut(StatutFacture statut) {
        statutPill.getStyleClass().removeAll(CLASSE_PAYEE, CLASSE_ATTENTE, CLASSE_ANNULEE);
        statutPill.setText(statut.getLibelle());
        if (statut == StatutFacture.EN_ATTENTE) {
            statutPill.getStyleClass().add(CLASSE_ATTENTE);
        } else if (statut == StatutFacture.ANNULEE) {
            statutPill.getStyleClass().add(CLASSE_ANNULEE);
        } else {
            statutPill.getStyleClass().add(CLASSE_PAYEE);
        }
    }

    private void construireLignes(List<LigneFacture> lignes) {
        conteneurLignes.getChildren().clear();
        if (lignes == null || lignes.isEmpty()) {
            Label vide = new Label("Aucune ligne sur cette facture.");
            vide.getStyleClass().add("ligne-detail");
            vide.setPadding(new Insets(14, 16, 14, 16));
            conteneurLignes.getChildren().add(vide);
            return;
        }

        for (int index = 0; index < lignes.size(); index++) {
            LigneFacture ligne = lignes.get(index);

            VBox designation = new VBox(2);
            designation.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(designation, Priority.ALWAYS);

            Label titre = new Label(ligne.getDesignation());
            titre.getStyleClass().add("ligne-designation");
            titre.setWrapText(true);
            designation.getChildren().add(titre);

            if (ligne.aUnDetail()) {
                Label detail = new Label(ligne.getDetail());
                detail.getStyleClass().add("ligne-detail");
                detail.setWrapText(true);
                designation.getChildren().add(detail);
            }

            Label quantite = new Label(String.valueOf(ligne.getQuantite()));
            quantite.getStyleClass().add("ligne-quantite");
            quantite.setPrefWidth(70);
            quantite.setMinWidth(70);
            quantite.setAlignment(Pos.CENTER);

            Label prix = new Label(Formats.montant(ligne.montant()));
            prix.getStyleClass().add("ligne-prix");
            prix.setPrefWidth(160);
            prix.setMinWidth(160);
            prix.setAlignment(Pos.CENTER_RIGHT);

            HBox rangee = new HBox(designation, quantite, prix);
            rangee.getStyleClass().add("ligne-facture");
            rangee.setAlignment(Pos.CENTER_LEFT);
            conteneurLignes.getChildren().add(rangee);

            if (index < lignes.size() - 1) {
                Region separateur = new Region();
                separateur.getStyleClass().add("separateur-ligne");
                separateur.setMinHeight(1);
                separateur.setPrefHeight(1);
                separateur.setMaxHeight(1);
                conteneurLignes.getChildren().add(separateur);
            }
        }
    }

    /** Carte blanche 760 px, utilisée pour l'impression A4. */
    public Node getCarteFacture() {
        return carteFacture;
    }

    public VBox getCarte() {
        return carteFacture;
    }
}
