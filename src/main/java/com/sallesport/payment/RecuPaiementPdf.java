package com.sallesport.payment;

import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.sallesport.model.Abonnement;
import com.sallesport.model.Membre;
import com.sallesport.model.Paiement;
import com.sallesport.ui.format.Formats;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public final class RecuPaiementPdf {

    private static final Color BLEU = new Color(37, 99, 235);
    private static final Color TEXTE = new Color(23, 25, 31);
    private static final Color SECONDAIRE = new Color(112, 119, 132);
    private static final Color FOND_LIBELLE = new Color(245, 246, 248);
    private static final Color BORDURE = new Color(229, 232, 238);
    private static final DateTimeFormatter HORODATAGE_FICHIER =
            DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    private RecuPaiementPdf() {
    }

    public static Path generer(Paiement paiement, Membre membre, Abonnement abonnement) throws IOException {
        return generer(paiement, membre, abonnement, dossierParDefaut());
    }

    static Path generer(Paiement paiement, Membre membre, Abonnement abonnement, Path dossier)
            throws IOException {
        if (paiement == null || !estStatutPaye(paiement.getStatut())) {
            throw new IllegalArgumentException("Un reçu ne peut être généré que pour un paiement validé.");
        }

        Files.createDirectories(dossier);
        byte[] pdf = construirePdf(paiement, membre, abonnement);
        String prefixe = "Recu-" + nettoyerNom(paiement.getReference()) + "-";
        Path fichier = Files.createTempFile(dossier, prefixe, ".pdf");
        try {
            Files.write(fichier, pdf, StandardOpenOption.TRUNCATE_EXISTING);
            return fichier;
        } catch (IOException e) {
            try {
                Files.deleteIfExists(fichier);
            } catch (IOException nettoyage) {
                e.addSuppressed(nettoyage);
            }
            throw e;
        }
    }

    private static Path dossierParDefaut() throws IOException {
        String domicile = System.getProperty("user.home");
        if (domicile == null || domicile.isBlank()) {
            throw new IOException("Le dossier personnel de l'utilisateur est introuvable.");
        }
        return Path.of(domicile, "Documents", "GymFit", "Reçus");
    }

    private static byte[] construirePdf(Paiement paiement, Membre membre, Abonnement abonnement)
            throws IOException {
        ByteArrayOutputStream sortie = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A4, 52, 52, 48, 48);
        try {
            PdfWriter.getInstance(document, sortie);
            document.open();

            Paragraph marque = new Paragraph("GYMFIT", police(22, Font.BOLD, BLEU));
            marque.setAlignment(Element.ALIGN_CENTER);
            document.add(marque);

            Paragraph sousTitre = new Paragraph("GESTION DE SALLE DE SPORT",
                    police(9, Font.BOLD, SECONDAIRE));
            sousTitre.setAlignment(Element.ALIGN_CENTER);
            sousTitre.setSpacingAfter(24);
            document.add(sousTitre);

            PdfPTable accent = new PdfPTable(1);
            accent.setWidthPercentage(100);
            PdfPCell barre = new PdfPCell(new Phrase(""));
            barre.setBorder(Rectangle.NO_BORDER);
            barre.setBackgroundColor(BLEU);
            barre.setFixedHeight(3);
            accent.addCell(barre);
            accent.setSpacingAfter(22);
            document.add(accent);

            Paragraph titre = new Paragraph("REÇU DE PAIEMENT", police(18, Font.BOLD, TEXTE));
            titre.setAlignment(Element.ALIGN_CENTER);
            titre.setSpacingAfter(8);
            document.add(titre);

            String reference = paiement.getReference() == null || paiement.getReference().isBlank()
                    ? "PAY-" + HORODATAGE_FICHIER.format(LocalDateTime.now())
                    : paiement.getReference();
            Paragraph referenceDoc = new Paragraph("Référence : " + reference,
                    police(10, Font.NORMAL, SECONDAIRE));
            referenceDoc.setAlignment(Element.ALIGN_CENTER);
            referenceDoc.setSpacingAfter(24);
            document.add(referenceDoc);

            PdfPTable details = new PdfPTable(new float[] {1.2f, 2.8f});
            details.setWidthPercentage(100);
            ajouterLigne(details, "DATE DU RÈGLEMENT", datePaiement(paiement));
            ajouterLigne(details, "ADHÉRENT", nomMembre(paiement, membre));
            if (membre != null && membre.getNumeroMembre() != null
                    && !membre.getNumeroMembre().isBlank()) {
                ajouterLigne(details, "N° ADHÉRENT", membre.getNumeroMembre());
            }
            ajouterLigne(details, "ABONNEMENT", abonnement(abonnement, paiement));
            ajouterLigne(details, "MODE DE PAIEMENT", Formats.modePaiement(paiement.getModePaiement()));
            ajouterLigne(details, "STATUT", "Payé et validé");
            document.add(details);

            PdfPTable total = new PdfPTable(1);
            total.setWidthPercentage(100);
            total.setSpacingBefore(24);
            PdfPCell montant = new PdfPCell(new Phrase(
                    "MONTANT REÇU     " + Formats.montant(paiement.getMontant()),
                    police(15, Font.BOLD, Color.WHITE)));
            montant.setHorizontalAlignment(Element.ALIGN_RIGHT);
            montant.setBackgroundColor(BLEU);
            montant.setBorder(Rectangle.NO_BORDER);
            montant.setPadding(16);
            total.addCell(montant);
            document.add(total);

            Paragraph merci = new Paragraph("Merci pour votre confiance.",
                    police(11, Font.NORMAL, SECONDAIRE));
            merci.setAlignment(Element.ALIGN_CENTER);
            merci.setSpacingBefore(34);
            document.add(merci);

            document.close();
            return sortie.toByteArray();
        } catch (DocumentException e) {
            throw new IOException("La création du document PDF a échoué.", e);
        } finally {
            if (document.isOpen()) {
                document.close();
            }
        }
    }

    private static void ajouterLigne(PdfPTable table, String libelle, String valeur) {
        PdfPCell celluleLibelle = new PdfPCell(new Phrase(libelle, police(9, Font.BOLD, SECONDAIRE)));
        celluleLibelle.setBackgroundColor(FOND_LIBELLE);
        celluleLibelle.setPadding(10);
        celluleLibelle.setBorderColor(BORDURE);

        PdfPCell celluleValeur = new PdfPCell(new Phrase(valeur, police(10, Font.NORMAL, TEXTE)));
        celluleValeur.setPadding(10);
        celluleValeur.setBorderColor(BORDURE);

        table.addCell(celluleLibelle);
        table.addCell(celluleValeur);
    }

    private static Font police(float taille, int style, Color couleur) {
        return new Font(Font.HELVETICA, taille, style, couleur);
    }

    private static String datePaiement(Paiement paiement) {
        return paiement.getDatePaiement() == null
                ? Formats.VIDE
                : Formats.dateCourte(paiement.getDatePaiement().toLocalDate())
                        + " à " + Formats.HEURE.format(paiement.getDatePaiement());
    }

    private static String nomMembre(Paiement paiement, Membre membre) {
        String nom = membre == null
                ? Formats.nomComplet(paiement.getPrenomMembre(), paiement.getNomMembre())
                : Formats.nomComplet(membre.getPrenom(), membre.getNom());
        return nom.isBlank() ? "Adhérent" : nom;
    }

    private static String abonnement(Abonnement abonnement, Paiement paiement) {
        return abonnement == null
                ? "Abonnement #" + paiement.getAbonnementId()
                : Formats.capitaliser(abonnement.getType()) + " · du "
                        + Formats.dateCourte(abonnement.getDateDebut()) + " au "
                        + Formats.dateCourte(abonnement.getDateFin());
    }

    private static boolean estStatutPaye(String statut) {
        return "VALIDE".equalsIgnoreCase(statut) || "PAYE".equalsIgnoreCase(statut);
    }

    private static String nettoyerNom(String valeur) {
        String nettoye = valeur == null ? "" : valeur.replaceAll("[^A-Za-z0-9._-]", "-");
        if (nettoye.isBlank()) {
            return "paiement-" + HORODATAGE_FICHIER.format(LocalDateTime.now());
        }
        return nettoye.length() > 48 ? nettoye.substring(0, 48) : nettoye;
    }
}
