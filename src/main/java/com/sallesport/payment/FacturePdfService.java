package com.sallesport.payment;

import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.Image;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.PdfContentByte;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPCellEvent;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.sallesport.model.FactureDetail;
import com.sallesport.model.LigneFacture;
import com.sallesport.model.StatutFacture;
import com.sallesport.ui.format.Formats;
import com.sallesport.util.QrUtil;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;

/**
 * Génération PDF de la facture GymFit avec OpenPDF.
 *
 * <p>Le PDF reprend le modèle de l'aperçu JavaFX : en-tête bleu, cartes
 * arrondies, tableau des lignes, bloc de total et QR code. Les polices TTF
 * DejaVu sont embarquées dans {@code resources/fonts} : les accents et
 * l'espace insécable des montants s'affichent correctement.</p>
 *
 * <p>Aucune requête base n'est exécutée ici. Le chemin du fichier est
 * enregistré ensuite dans {@code factures_paiement.chemin_pdf} par le
 * service appelant.</p>
 */
public class FacturePdfService {

    private static final Color BLEU_PRINCIPAL = new Color(0x21, 0x65, 0xA5);
    private static final Color BLEU_BANDE = new Color(0x8D, 0xB6, 0xE6);
    private static final Color BLEU_SEPARATEUR = new Color(0xB9, 0xD3, 0xEE);
    private static final Color FOND_CARTE = new Color(0xE7, 0xF1, 0xFA);
    private static final Color TEXTE_PRINCIPAL = new Color(0x33, 0x33, 0x33);
    private static final Color TEXTE_SECONDAIRE = new Color(0x5B, 0x6B, 0x7B);
    private static final Color BLANC = Color.WHITE;
    private static final Color ORANGE_ATTENTE = new Color(0xB4, 0x53, 0x09);
    private static final Color GRIS_ANNULE = new Color(0x4B, 0x55, 0x63);

    private static final float LARGEUR_MODELE = 760f;
    private static final float MARGE_PAGE = 15f * 72f / 25.4f;
    private static final float LARGEUR_UTILE = PageSize.A4.getWidth() - 2 * MARGE_PAGE;
    private static final float ECHELLE = LARGEUR_UTILE / LARGEUR_MODELE;
    private static final float LARGEUR_CONTENU = LARGEUR_UTILE - 2 * px(44);

    private final BaseFont policeNormale;
    private final BaseFont policeGrasse;

    public FacturePdfService() {
        try {
            this.policeNormale = chargerPolice("/fonts/DejaVuSans.ttf");
            this.policeGrasse = chargerPolice("/fonts/DejaVuSans-Bold.ttf");
        } catch (IOException | DocumentException e) {
            throw new IllegalStateException(
                    "Impossible de charger les polices TTF embarquées (resources/fonts).", e);
        }
    }

    /** Génère le PDF en mémoire. */
    public byte[] generer(FactureDetail detail) throws IOException {
        if (detail == null) {
            throw new IllegalArgumentException("La facture est obligatoire.");
        }
        ByteArrayOutputStream sortie = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A4, MARGE_PAGE, MARGE_PAGE, MARGE_PAGE, MARGE_PAGE);
        try {
            PdfWriter.getInstance(document, sortie);
            document.open();
            document.add(enTete(detail));
            PdfPTable cartes = inset(cartes(detail));
            cartes.setSpacingAfter(px(20));
            document.add(cartes);
            document.add(inset(tableau(detail)));
            document.add(totaux(detail));
            document.add(pied(detail));
            document.close();
            return sortie.toByteArray();
        } catch (DocumentException e) {
            throw new IOException("Impossible de construire le PDF de la facture.", e);
        } finally {
            if (document.isOpen()) {
                document.close();
            }
        }
    }

    /**
     * Enregistre le PDF dans {@code factures/AAAA/Facture-NUMERO.pdf}
     * sous le dossier de données GymFit.
     */
    public Path exporter(FactureDetail detail) throws IOException {
        Path racine = Path.of(System.getProperty("user.home"), "GymFit", "factures");
        return exporter(detail, racine);
    }

    /** Enregistre le PDF dans un dossier racine donné. */
    public Path exporter(FactureDetail detail, Path racine) throws IOException {
        LocalDate date = detail.getDateEmission() == null ? LocalDate.now() : detail.getDateEmission();
        Path dossier = racine.resolve(String.valueOf(date.getYear()));
        Files.createDirectories(dossier);
        Path fichier = dossier.resolve("Facture-" + detail.getNumero() + ".pdf");
        return exporterVers(detail, fichier);
    }

    /** Enregistre le PDF à l'emplacement choisi par l'utilisateur. */
    public Path exporterVers(FactureDetail detail, Path fichier) throws IOException {
        Path parent = fichier.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Files.write(fichier, generer(detail));
        return fichier;
    }

    // ------------------------------------------------------------------
    // En-tête
    // ------------------------------------------------------------------

    private PdfPTable enTete(FactureDetail detail) throws DocumentException {
        PdfPTable table = new PdfPTable(1);
        table.setWidthPercentage(100);
        table.setSpacingAfter(px(22));

        PdfPCell cellule = new PdfPCell();
        cellule.setBorder(Rectangle.NO_BORDER);
        cellule.setPadding(px(18));
        cellule.setPaddingLeft(px(44));
        cellule.setPaddingRight(px(44));
        cellule.setMinimumHeight(px(150));
        cellule.setCellEvent(new EnteteBleu());

        PdfPTable contenu = new PdfPTable(new float[]{0.575f, 0.425f});
        contenu.setWidthPercentage(100);

        PdfPCell gauche = new PdfPCell();
        gauche.setBorder(Rectangle.NO_BORDER);
        gauche.setPadding(0);
        gauche.setVerticalAlignment(Element.ALIGN_MIDDLE);
        gauche.addElement(blocMarque());

        PdfPCell droite = new PdfPCell();
        droite.setBorder(Rectangle.NO_BORDER);
        droite.setPadding(0);
        droite.setVerticalAlignment(Element.ALIGN_MIDDLE);
        droite.addElement(blocDocument(detail));

        contenu.addCell(gauche);
        contenu.addCell(droite);
        cellule.addElement(contenu);
        table.addCell(cellule);
        return table;
    }

    private PdfPTable blocMarque() throws DocumentException {
        // Largeurs relatives : un mélange de px() et de 1f serait interprété
        // comme des largeurs absolues par OpenPDF et ferait tenir le texte
        // dans une colonne d'un point.
        PdfPTable table = new PdfPTable(new float[]{0.20f, 0.80f});
        table.setWidthPercentage(100);

        PdfPCell cercle = new PdfPCell();
        cercle.setBorder(Rectangle.NO_BORDER);
        cercle.setPadding(0);
        cercle.setMinimumHeight(px(74));
        cercle.setCellEvent(new CercleBlanc());
        cercle.setHorizontalAlignment(Element.ALIGN_CENTER);
        cercle.setVerticalAlignment(Element.ALIGN_MIDDLE);
        try {
            Image logo = chargerImage("/images/logo-gymfit.png");
            logo.scaleToFit(px(50), px(50));
            logo.setAlignment(Element.ALIGN_CENTER);
            cercle.addElement(logo);
        } catch (IOException e) {
            Paragraph secours = new Paragraph("GF", police(20, Font.BOLD, BLEU_PRINCIPAL));
            secours.setAlignment(Element.ALIGN_CENTER);
            cercle.addElement(secours);
        }
        table.addCell(cercle);

        PdfPCell marque = new PdfPCell();
        marque.setBorder(Rectangle.NO_BORDER);
        marque.setPaddingLeft(px(16));
        marque.setPaddingTop(px(10));
        marque.setVerticalAlignment(Element.ALIGN_MIDDLE);

        Paragraph nom = new Paragraph("GYMFIT", police(36, Font.BOLD, BLANC));
        nom.setLeading(px(36) * 1.20f);
        marque.addElement(nom);

        Paragraph slogan = new Paragraph("Plus fort ensemble", police(16, Font.NORMAL, blancA(0.80f)));
        slogan.setLeading(px(16) * 1.35f);
        slogan.setSpacingBefore(px(2));
        marque.addElement(slogan);

        table.addCell(marque);
        return table;
    }

    private PdfPTable blocDocument(FactureDetail detail) {
        PdfPTable table = new PdfPTable(1);
        table.setWidthPercentage(100);
        table.setHorizontalAlignment(Element.ALIGN_RIGHT);

        Paragraph titre = new Paragraph(detail.titreDocument(), police(30, Font.BOLD, BLANC));
        titre.setAlignment(Element.ALIGN_RIGHT);
        titre.setLeading(px(30) * 1.05f);
        table.addCell(celluleSansBord(titre, Element.ALIGN_RIGHT));

        Paragraph numero = new Paragraph("N° " + detail.getNumero(), police(16, Font.NORMAL, blancA(0.80f)));
        numero.setAlignment(Element.ALIGN_RIGHT);
        numero.setLeading(px(16) * 1.3f);
        table.addCell(celluleSansBord(numero, Element.ALIGN_RIGHT));

        Paragraph date = new Paragraph(Formats.date(detail.getDateEmission()),
                police(16, Font.NORMAL, blancA(0.80f)));
        date.setAlignment(Element.ALIGN_RIGHT);
        date.setLeading(px(16) * 1.3f);
        table.addCell(celluleSansBord(date, Element.ALIGN_RIGHT));

        if (!detail.mentionAvoir().isBlank()) {
            Paragraph avoir = new Paragraph(detail.mentionAvoir(),
                    police(14, Font.NORMAL, blancA(0.80f)));
            avoir.setAlignment(Element.ALIGN_RIGHT);
            avoir.setLeading(px(14) * 1.3f);
            table.addCell(celluleSansBord(avoir, Element.ALIGN_RIGHT));
        }
        return table;
    }

    // ------------------------------------------------------------------
    // Cartes
    // ------------------------------------------------------------------

    private PdfPTable cartes(FactureDetail detail) throws DocumentException {
        PdfPTable table = new PdfPTable(new float[]{0.47f, 0.06f, 0.47f});
        table.setWidthPercentage(100);

        PdfPCell gauche = new PdfPCell();
        gauche.setBorder(Rectangle.NO_BORDER);
        gauche.setPadding(px(20));
        gauche.setMinimumHeight(px(126));
        gauche.setCellEvent(new FondArrondi(FOND_CARTE, px(12)));
        gauche.addElement(enteteCarte("/images/icone-utilisateur.png", "Facturé à"));

        Paragraph nom = new Paragraph(
                detail.nomAdherent().isBlank() ? "Adhérent" : detail.nomAdherent(),
                police(22, Font.BOLD, TEXTE_PRINCIPAL));
        nom.setLeading(px(22) * 1.2f);
        nom.setSpacingBefore(px(6));
        gauche.addElement(nom);

        String numero = detail.numeroAdherent().isBlank()
                ? "Matricule non renseigné"
                : "Adhérent n° " + detail.numeroAdherent();
        gauche.addElement(ligneSecondaire(numero));
        gauche.addElement(ligneSecondaire(detail.telephoneAdherent().isBlank()
                ? "Téléphone non renseigné" : detail.telephoneAdherent()));

        PdfPCell milieu = new PdfPCell();
        milieu.setBorder(Rectangle.NO_BORDER);
        milieu.setPadding(0);
        table.addCell(gauche);
        table.addCell(milieu);

        PdfPCell droite = new PdfPCell();
        droite.setBorder(Rectangle.NO_BORDER);
        droite.setPadding(px(20));
        droite.setMinimumHeight(px(126));
        droite.setCellEvent(new FondArrondi(FOND_CARTE, px(12)));
        droite.addElement(enteteCarte("/images/icone-portefeuille.png", "Paiement"));

        Paragraph mode = new Paragraph(detail.libelleModePaiement(),
                police(22, Font.BOLD, TEXTE_PRINCIPAL));
        mode.setLeading(px(22) * 1.2f);
        mode.setSpacingBefore(px(6));
        droite.addElement(mode);
        droite.addElement(ligneSecondaire(detail.referencePaiement().isBlank()
                ? "Réf. non renseignée" : "Réf. " + detail.referencePaiement()));
        droite.addElement(pastille(detail.getStatut()));

        table.addCell(droite);
        return table;
    }

    private PdfPTable enteteCarte(String cheminIcone, String libelle) throws DocumentException {
        PdfPTable table = new PdfPTable(new float[]{0.07f, 0.93f});
        table.setWidthPercentage(100);
        table.setHorizontalAlignment(Element.ALIGN_LEFT);

        PdfPCell icone = new PdfPCell();
        icone.setBorder(Rectangle.NO_BORDER);
        icone.setPadding(0);
        icone.setVerticalAlignment(Element.ALIGN_MIDDLE);
        try {
            Image image = chargerImage(cheminIcone);
            image.scaleToFit(px(16), px(16));
            icone.addElement(image);
        } catch (IOException ignore) {
            // L'icône est décorative : son absence ne doit pas bloquer la facture.
        }
        table.addCell(icone);

        PdfPCell texte = new PdfPCell();
        texte.setBorder(Rectangle.NO_BORDER);
        texte.setPadding(0);
        texte.setPaddingLeft(px(6));
        texte.setVerticalAlignment(Element.ALIGN_MIDDLE);
        texte.addElement(new Paragraph(libelle, police(16, Font.BOLD, BLEU_PRINCIPAL)));
        table.addCell(texte);
        return table;
    }

    private Paragraph ligneSecondaire(String texte) {
        Paragraph paragraph = new Paragraph(texte, police(15, Font.NORMAL, TEXTE_SECONDAIRE));
        paragraph.setLeading(px(15) * 1.35f);
        return paragraph;
    }

    private PdfPTable pastille(StatutFacture statut) {
        Color couleur = statut == StatutFacture.EN_ATTENTE
                ? ORANGE_ATTENTE
                : statut == StatutFacture.ANNULEE ? GRIS_ANNULE : BLEU_PRINCIPAL;
        String texte = statut.getLibelle();
        float largeur = Math.max(px(74), policeGrasse.getWidthPoint(texte, px(13)) + px(24));

        PdfPTable table = new PdfPTable(1);
        table.setTotalWidth(largeur);
        table.setLockedWidth(true);
        table.setHorizontalAlignment(Element.ALIGN_LEFT);
        table.setSpacingBefore(px(7));

        PdfPCell cellule = new PdfPCell(new Phrase(texte, police(13, Font.BOLD, BLANC)));
        cellule.setBorder(Rectangle.NO_BORDER);
        cellule.setPadding(px(3));
        cellule.setPaddingLeft(px(10));
        cellule.setPaddingRight(px(10));
        cellule.setHorizontalAlignment(Element.ALIGN_CENTER);
        cellule.setCellEvent(new FondArrondi(couleur, px(20)));
        table.addCell(cellule);
        return table;
    }

    // ------------------------------------------------------------------
    // Tableau des lignes
    // ------------------------------------------------------------------

    private PdfPTable tableau(FactureDetail detail) throws DocumentException {
        PdfPTable table = new PdfPTable(new float[]{0.68f, 0.08f, 0.24f});
        table.setWidthPercentage(100);
        table.setSpacingBefore(0);

        PdfPCell entete = new PdfPCell();
        entete.setBorder(Rectangle.NO_BORDER);
        entete.setColspan(3);
        entete.setPadding(0);
        entete.setMinimumHeight(px(60));
        entete.setCellEvent(new FondArrondi(BLEU_PRINCIPAL, px(10)));

        PdfPTable contenuEntete = new PdfPTable(new float[]{0.68f, 0.08f, 0.24f});
        contenuEntete.setWidthPercentage(100);
        contenuEntete.addCell(celluleEntete("Désignation", Element.ALIGN_LEFT, px(16)));
        contenuEntete.addCell(celluleEntete("Qté", Element.ALIGN_CENTER, px(4)));
        contenuEntete.addCell(celluleEntete("Prix", Element.ALIGN_RIGHT, px(10)));
        entete.addElement(contenuEntete);
        table.addCell(entete);

        if (detail.getLignes().isEmpty()) {
            PdfPCell vide = new PdfPCell(new Phrase("Aucune ligne sur cette facture.",
                    police(15, Font.NORMAL, TEXTE_SECONDAIRE)));
            vide.setColspan(3);
            vide.setBorder(Rectangle.NO_BORDER);
            vide.setPadding(px(14));
            table.addCell(vide);
            return table;
        }

        for (int index = 0; index < detail.getLignes().size(); index++) {
            LigneFacture ligne = detail.getLignes().get(index);
            boolean derniere = index == detail.getLignes().size() - 1;

            PdfPCell designation = new PdfPCell();
            designation.setBorder(derniere ? Rectangle.NO_BORDER : Rectangle.BOTTOM);
            designation.setBorderColor(BLEU_SEPARATEUR);
            designation.setBorderWidth(0.8f);
            designation.setPadding(px(14));
            designation.setPaddingLeft(px(16));
            designation.setPaddingRight(px(16));

            Paragraph titre = new Paragraph(ligne.getDesignation(),
                    police(20, Font.BOLD, TEXTE_PRINCIPAL));
            titre.setLeading(px(20) * 1.15f);
            designation.addElement(titre);
            if (ligne.aUnDetail()) {
                Paragraph detailLigne = new Paragraph(ligne.getDetail(),
                        police(15, Font.NORMAL, TEXTE_SECONDAIRE));
                detailLigne.setLeading(px(15) * 1.3f);
                designation.addElement(detailLigne);
            }

            PdfPCell quantite = new PdfPCell(new Phrase(
                    String.valueOf(ligne.getQuantite()),
                    police(17, Font.NORMAL, TEXTE_PRINCIPAL)));
            quantite.setBorder(derniere ? Rectangle.NO_BORDER : Rectangle.BOTTOM);
            quantite.setBorderColor(BLEU_SEPARATEUR);
            quantite.setBorderWidth(0.8f);
            quantite.setPadding(px(14));
            quantite.setPaddingLeft(px(4));
            quantite.setPaddingRight(px(4));
            quantite.setHorizontalAlignment(Element.ALIGN_CENTER);
            quantite.setVerticalAlignment(Element.ALIGN_MIDDLE);

            PdfPCell prix = new PdfPCell(new Phrase(
                    Formats.montant(ligne.montant()),
                    police(17, Font.BOLD, TEXTE_PRINCIPAL)));
            prix.setBorder(derniere ? Rectangle.NO_BORDER : Rectangle.BOTTOM);
            prix.setBorderColor(BLEU_SEPARATEUR);
            prix.setBorderWidth(0.8f);
            prix.setPadding(px(14));
            prix.setPaddingLeft(px(10));
            prix.setPaddingRight(px(10));
            prix.setHorizontalAlignment(Element.ALIGN_RIGHT);
            prix.setVerticalAlignment(Element.ALIGN_MIDDLE);

            table.addCell(designation);
            table.addCell(quantite);
            table.addCell(prix);
        }
        return table;
    }

    private PdfPCell celluleEntete(String texte, int alignement, float margeLaterale) {
        PdfPCell cellule = new PdfPCell(new Phrase(texte, police(16, Font.BOLD, BLANC)));
        cellule.setBorder(Rectangle.NO_BORDER);
        cellule.setPadding(0);
        cellule.setPaddingLeft(margeLaterale);
        cellule.setPaddingRight(margeLaterale);
        cellule.setHorizontalAlignment(alignement);
        cellule.setVerticalAlignment(Element.ALIGN_MIDDLE);
        return cellule;
    }

    // ------------------------------------------------------------------
    // Totaux
    // ------------------------------------------------------------------

    private PdfPTable totaux(FactureDetail detail) throws DocumentException {
        float largeur = LARGEUR_CONTENU * 0.55f;
        PdfPTable table = new PdfPTable(new float[]{0.47f, 0.53f});
        table.setTotalWidth(largeur);
        table.setLockedWidth(true);
        table.setHorizontalAlignment(Element.ALIGN_RIGHT);
        table.setSpacingBefore(px(20));
        table.setSpacingAfter(0);

        table.addCell(celluleTotal("Sous-total", police(17, Font.NORMAL, TEXTE_SECONDAIRE), Element.ALIGN_LEFT));
        table.addCell(celluleTotal(Formats.montant(detail.getSousTotal()),
                police(17, Font.BOLD, TEXTE_PRINCIPAL), Element.ALIGN_RIGHT));
        table.addCell(celluleTotal("Remise", police(17, Font.NORMAL, TEXTE_SECONDAIRE), Element.ALIGN_LEFT));
        table.addCell(celluleTotal(Formats.montant(detail.getRemise()),
                police(17, Font.NORMAL, TEXTE_SECONDAIRE), Element.ALIGN_RIGHT));

        PdfPCell bloc = new PdfPCell();
        bloc.setColspan(2);
        bloc.setBorder(Rectangle.NO_BORDER);
        bloc.setPadding(0);
        bloc.setMinimumHeight(px(76));
        bloc.setVerticalAlignment(Element.ALIGN_MIDDLE);
        bloc.setCellEvent(new FondArrondi(BLEU_PRINCIPAL, px(12)));

        // Le modèle prévoit 20 px de marge intérieure de chaque côté. Les
        // libellés longs ("Total remboursé") et les montants négatifs doivent
        // tenir sur une seule ligne : on réduit légèrement la police si besoin.
        float disponible = largeur - 2 * px(20);
        String libelleTexte = detail.libelleTotal();
        String montantTexte = Formats.montant(detail.getTotal());
        float ecart = px(12);
        float tailleModele = 26;
        while (tailleModele > 15) {
            float taillePt = px(tailleModele);
            float encombrement = policeGrasse.getWidthPoint(libelleTexte, taillePt)
                    + policeGrasse.getWidthPoint(montantTexte, taillePt) + ecart;
            if (encombrement <= disponible) {
                break;
            }
            tailleModele -= 0.5f;
        }
        float taillePt = px(tailleModele);
        float largeurLibelle = policeGrasse.getWidthPoint(libelleTexte, taillePt) + ecart / 2;
        float largeurMontant = policeGrasse.getWidthPoint(montantTexte, taillePt) + ecart / 2;

        PdfPTable contenu = new PdfPTable(new float[]{largeurLibelle, largeurMontant});
        contenu.setTotalWidth(disponible);
        contenu.setLockedWidth(true);
        contenu.setHorizontalAlignment(Element.ALIGN_CENTER);

        PdfPCell libelle = new PdfPCell(new Phrase(libelleTexte,
                police(tailleModele, Font.BOLD, BLANC)));
        libelle.setBorder(Rectangle.NO_BORDER);
        libelle.setPadding(0);
        libelle.setNoWrap(true);
        libelle.setVerticalAlignment(Element.ALIGN_MIDDLE);

        PdfPCell montant = new PdfPCell(new Phrase(montantTexte,
                police(tailleModele, Font.BOLD, BLANC)));
        montant.setBorder(Rectangle.NO_BORDER);
        montant.setPadding(0);
        montant.setNoWrap(true);
        montant.setHorizontalAlignment(Element.ALIGN_RIGHT);
        montant.setVerticalAlignment(Element.ALIGN_MIDDLE);

        contenu.addCell(libelle);
        contenu.addCell(montant);
        bloc.addElement(contenu);
        table.addCell(bloc);
        return table;
    }

    private PdfPCell celluleTotal(String texte, Font police, int alignement) {
        PdfPCell cellule = new PdfPCell(new Phrase(texte, police));
        cellule.setBorder(Rectangle.NO_BORDER);
        cellule.setPadding(px(3));
        cellule.setPaddingLeft(px(2));
        cellule.setPaddingRight(px(2));
        cellule.setHorizontalAlignment(alignement);
        return cellule;
    }

    // ------------------------------------------------------------------
    // Pied
    // ------------------------------------------------------------------

    private PdfPTable pied(FactureDetail detail) throws DocumentException {
        PdfPTable table = new PdfPTable(new float[]{0.85f, 0.15f});
        table.setWidthPercentage(100);
        table.setSpacingBefore(px(20));

        PdfPCell gauche = new PdfPCell();
        gauche.setBorder(Rectangle.TOP);
        gauche.setBorderColor(BLEU_SEPARATEUR);
        gauche.setBorderWidth(0.8f);
        gauche.setPadding(px(20));
        gauche.setPaddingLeft(px(44));
        gauche.setPaddingRight(px(44));

        Paragraph merci = new Paragraph("Merci pour votre confiance",
                police(18, Font.BOLD, BLEU_PRINCIPAL));
        merci.setLeading(px(18) * 1.25f);
        gauche.addElement(merci);
        Paragraph texte = new Paragraph(detail.textePied(),
                police(15, Font.NORMAL, TEXTE_SECONDAIRE));
        texte.setLeading(px(15) * 1.35f);
        gauche.addElement(texte);

        PdfPCell droite = new PdfPCell();
        droite.setBorder(Rectangle.TOP);
        droite.setBorderColor(BLEU_SEPARATEUR);
        droite.setBorderWidth(0.8f);
        droite.setPadding(px(20));
        droite.setPaddingRight(px(20));
        droite.setHorizontalAlignment(Element.ALIGN_RIGHT);
        droite.setVerticalAlignment(Element.ALIGN_MIDDLE);
        try {
            byte[] qr = QrUtil.genererPng(detail.getNumero(), 256);
            Image image = Image.getInstance(qr);
            image.scaleToFit(px(64), px(64));
            droite.addElement(image);
        } catch (IOException e) {
            droite.addElement(new Paragraph("QR indisponible",
                    police(10, Font.NORMAL, TEXTE_SECONDAIRE)));
        }

        table.addCell(gauche);
        table.addCell(droite);
        return table;
    }

    // ------------------------------------------------------------------
    // Outils de mise en page
    // ------------------------------------------------------------------

    private static float px(double pixels) {
        return (float) (pixels * ECHELLE);
    }

    private static Font police(BaseFont base, float taillePx, Color couleur) {
        return new Font(base, px(taillePx), Font.NORMAL, couleur);
    }

    private Font police(float taillePx, int style, Color couleur) {
        BaseFont base = (style & Font.BOLD) != 0 ? policeGrasse : policeNormale;
        return new Font(base, px(taillePx), style, couleur);
    }

    private static Color blancA(float alpha) {
        return new Color(255, 255, 255, Math.round(alpha * 255));
    }

    private static PdfPCell celluleSansBord(Element contenu, int alignement) {
        PdfPCell cellule = new PdfPCell();
        cellule.setBorder(Rectangle.NO_BORDER);
        cellule.setPadding(0);
        cellule.setHorizontalAlignment(alignement);
        cellule.addElement(contenu);
        return cellule;
    }

    /** Tableau transparent qui applique les marges latérales de 44 px du modèle. */
    private PdfPTable inset(Element contenu) {
        PdfPTable wrapper = new PdfPTable(new float[]{px(44), LARGEUR_CONTENU, px(44)});
        wrapper.setTotalWidth(LARGEUR_UTILE);
        wrapper.setLockedWidth(true);

        PdfPCell videGauche = new PdfPCell();
        videGauche.setBorder(Rectangle.NO_BORDER);
        videGauche.setPadding(0);
        wrapper.addCell(videGauche);

        PdfPCell centre = new PdfPCell();
        centre.setBorder(Rectangle.NO_BORDER);
        centre.setPadding(0);
        centre.addElement(contenu);
        wrapper.addCell(centre);

        PdfPCell videDroite = new PdfPCell();
        videDroite.setBorder(Rectangle.NO_BORDER);
        videDroite.setPadding(0);
        wrapper.addCell(videDroite);
        return wrapper;
    }

    private BaseFont chargerPolice(String chemin) throws IOException, DocumentException {
        try (InputStream flux = FacturePdfService.class.getResourceAsStream(chemin)) {
            if (flux == null) {
                throw new IOException("Police introuvable : " + chemin);
            }
            byte[] octets = flux.readAllBytes();
            return BaseFont.createFont(chemin, BaseFont.IDENTITY_H,
                    BaseFont.EMBEDDED, true, octets, null);
        }
    }

    private Image chargerImage(String chemin) throws IOException {
        try (InputStream flux = FacturePdfService.class.getResourceAsStream(chemin)) {
            if (flux == null) {
                throw new IOException("Image introuvable : " + chemin);
            }
            return Image.getInstance(flux.readAllBytes());
        }
    }

    // ------------------------------------------------------------------
    // Événements de cellules (fonds arrondis, cercle, en-tête)
    // ------------------------------------------------------------------

    private final class EnteteBleu implements PdfPCellEvent {
        @Override
        public void cellLayout(PdfPCell cell, Rectangle position, PdfContentByte[] canvases) {
            float x = position.getLeft();
            float y = position.getBottom();
            float w = position.getWidth();
            float h = position.getHeight();
            float rayon = px(12);

            PdfContentByte cb = canvases[PdfPTable.BACKGROUNDCANVAS];
            cb.saveState();
            // Pas de clip() : OpenPDF ne l'applique pas toujours au calque de
            // fond des cellules. On dessine le rectangle arrondi dans la
            // cellule puis on carre le bas avant de poser la bande claire.
            cb.setColorFill(BLEU_PRINCIPAL);
            cb.roundRectangle(x, y, w, h, rayon);
            cb.fill();
            cb.rectangle(x, y, w, rayon);
            cb.fill();
            cb.setColorFill(BLEU_BANDE);
            cb.rectangle(x, y, w, px(6));
            cb.fill();
            cb.restoreState();
        }
    }

    private static final class FondArrondi implements PdfPCellEvent {
        private final Color couleur;
        private final float rayon;

        private FondArrondi(Color couleur, float rayon) {
            this.couleur = couleur;
            this.rayon = rayon;
        }

        @Override
        public void cellLayout(PdfPCell cell, Rectangle position, PdfContentByte[] canvases) {
            PdfContentByte cb = canvases[PdfPTable.BACKGROUNDCANVAS];
            cb.setColorFill(couleur);
            cb.roundRectangle(position.getLeft(), position.getBottom(),
                    position.getWidth(), position.getHeight(), rayon);
            cb.fill();
        }
    }

    private static final class CercleBlanc implements PdfPCellEvent {
        @Override
        public void cellLayout(PdfPCell cell, Rectangle position, PdfContentByte[] canvases) {
            PdfContentByte cb = canvases[PdfPTable.BACKGROUNDCANVAS];
            float diametre = Math.min(position.getWidth(), position.getHeight());
            float x = position.getLeft() + (position.getWidth() - diametre) / 2;
            float y = position.getBottom() + (position.getHeight() - diametre) / 2;
            cb.setColorFill(BLANC);
            cb.circle(x + diametre / 2, y + diametre / 2, diametre / 2);
            cb.fill();
        }
    }
}
