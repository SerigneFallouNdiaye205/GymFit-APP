package com.sallesport.export;

import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.Image;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.sallesport.ui.format.Formats;

import javafx.scene.image.PixelReader;
import javafx.scene.image.WritableImage;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDate;

/**
 * Export de la carte adherent : PDF format carte bancaire (85,6 x 54 mm) et PNG.
 */
public final class CarteAdherentExport {

    /** Donnees affichees sur la carte. */
    public record Donnees(
            String matriculeAffiche,
            String matriculeQr,
            String nomComplet,
            String telephone,
            String email,
            String adresse,
            LocalDate dateNaissance,
            LocalDate dateInscription,
            WritableImage photo,
            WritableImage qr
    ) {}

    private static final Rectangle FORMAT_CARTE = new Rectangle(242.64f, 153f); // 85.6 x 54 mm
    private static final java.awt.Color BLEU = new java.awt.Color(37, 99, 235);
    private static final java.awt.Color BLEU_FONCE = new java.awt.Color(30, 64, 175);
    private static final java.awt.Color TEXTE = new java.awt.Color(23, 25, 31);
    private static final java.awt.Color SECONDAIRE = new java.awt.Color(112, 119, 132);
    private static final java.awt.Color BLANC = java.awt.Color.WHITE;

    private CarteAdherentExport() {}

    public static byte[] pdf(Donnees d) throws IOException {
        ByteArrayOutputStream sortie = new ByteArrayOutputStream();
        Document document = new Document(FORMAT_CARTE, 6, 6, 8, 8);
        try {
            PdfWriter.getInstance(document, sortie);
            document.open();

            // Trois colonnes : identite, informations, QR. Le QR garde une
            // largeur utile de 60 pt (minimum exige pour un scan fiable sur
            // une carte au format 85,6 x 54 mm). La colonne centrale est
            // elargie pour eviter les retours a la ligne parasites.
            PdfPTable racine = new PdfPTable(new float[] {62f, 100f, 64f});
            racine.setWidthPercentage(100);

            // Panneau gauche
            PdfPCell gauche = new PdfPCell();
            gauche.setBackgroundColor(BLEU_FONCE);
            gauche.setBorder(Rectangle.NO_BORDER);
            gauche.setPadding(6);
            gauche.setVerticalAlignment(Element.ALIGN_TOP);

            Paragraph marque = new Paragraph("GymFit", police(12, Font.BOLD, BLANC));
            gauche.addElement(marque);
            Paragraph sousTitre = new Paragraph("Gestion de salle de sport", police(5.5f, Font.NORMAL,
                    new java.awt.Color(219, 234, 254)));
            sousTitre.setSpacingAfter(6);
            gauche.addElement(sousTitre);

            if (d.photo() != null) {
                Image photo = image(d.photo(), 50f, 50f);
                photo.setAlignment(Element.ALIGN_CENTER);
                gauche.addElement(photo);
            } else {
                Paragraph avatar = new Paragraph(initiales(d.nomComplet()), police(18, Font.BOLD, BLANC));
                avatar.setAlignment(Element.ALIGN_CENTER);
                avatar.setSpacingBefore(8);
                avatar.setSpacingAfter(8);
                gauche.addElement(avatar);
            }

            Paragraph badge = new Paragraph("ADHÉRENT", police(6, Font.BOLD, new java.awt.Color(254, 243, 199)));
            badge.setAlignment(Element.ALIGN_CENTER);
            badge.setSpacingBefore(8);
            gauche.addElement(badge);
            racine.addCell(gauche);

            // Panneau droit
            PdfPCell droite = new PdfPCell();
            droite.setBackgroundColor(new java.awt.Color(248, 250, 252));
            droite.setBorder(Rectangle.NO_BORDER);
            droite.setPadding(5);

            droite.addElement(ligne("N° ADHÉRENT", d.matriculeAffiche(), true));
            droite.addElement(ligne("Nom complet", tronquer(valeur(d.nomComplet())), false));
            droite.addElement(ligne("Téléphone", tronquer(valeur(d.telephone())), false));
            droite.addElement(ligne("Email", tronquer(valeur(d.email())), false));
            droite.addElement(ligne("Naissance / Inscription",
                    tronquer(valeur(Formats.date(d.dateNaissance())) + " / "
                            + valeur(Formats.date(d.dateInscription()))), false));
            racine.addCell(droite);

            // Colonne QR separee : 60 x 60 pt minimum, alignee en haut pour
            // ne pas etre comprimee par les lignes d'information.
            PdfPCell qrCell = new PdfPCell();
            qrCell.setBackgroundColor(new java.awt.Color(248, 250, 252));
            qrCell.setBorder(Rectangle.NO_BORDER);
            qrCell.setPadding(2);
            qrCell.setVerticalAlignment(Element.ALIGN_TOP);
            if (d.qr() != null) {
                Image qr = image(d.qr(), 60f, 60f);
                qr.setAlignment(Element.ALIGN_CENTER);
                qrCell.addElement(qr);
                Paragraph legende = new Paragraph("SCAN ACCUEIL",
                        police(4.5f, Font.BOLD, SECONDAIRE));
                legende.setAlignment(Element.ALIGN_CENTER);
                legende.setSpacingBefore(2);
                qrCell.addElement(legende);
            }
            racine.addCell(qrCell);

            document.add(racine);
            document.close();
            return sortie.toByteArray();
        } catch (DocumentException e) {
            throw new IOException("La création du PDF carte adhérent a échoué.", e);
        } finally {
            if (document.isOpen()) {
                document.close();
            }
        }
    }

    public static void ecrirePdf(Path fichier, Donnees donnees) throws IOException {
        ecrire(fichier, pdf(donnees));
    }

    public static void ecrirePng(Path fichier, WritableImage snapshot) throws IOException {
        BufferedImage buffered = depuisFxImage(snapshot);
        Path parent = fichier.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        ImageIO.write(buffered, "png", fichier.toFile());
    }

    private static BufferedImage depuisFxImage(WritableImage image) {
        int largeur = (int) image.getWidth();
        int hauteur = (int) image.getHeight();
        BufferedImage buffered = new BufferedImage(largeur, hauteur, BufferedImage.TYPE_INT_ARGB);
        PixelReader reader = image.getPixelReader();
        for (int y = 0; y < hauteur; y++) {
            for (int x = 0; x < largeur; x++) {
                buffered.setRGB(x, y, reader.getArgb(x, y));
            }
        }
        return buffered;
    }

    private static Image image(WritableImage fxImage, float maxLargeur, float maxHauteur) throws IOException {
        BufferedImage buffered = depuisFxImage(fxImage);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(buffered, "png", out);
        try {
            Image image = Image.getInstance(out.toByteArray());
            image.scaleToFit(maxLargeur, maxHauteur);
            return image;
        } catch (Exception e) {
            throw new IOException("Image PDF invalide.", e);
        }
    }

    private static Paragraph ligne(String libelle, String valeur, boolean accent) {
        Font policeLibelle = police(4.6f, Font.BOLD, SECONDAIRE);
        Font policeValeur = police(accent ? 7.5f : 5.6f, accent ? Font.BOLD : Font.NORMAL,
                accent ? BLEU_FONCE : TEXTE);
        Paragraph p = new Paragraph();
        p.setLeading(accent ? 8.4f : 6.8f);
        p.add(new Phrase(libelle.toUpperCase() + "\n", policeLibelle));
        p.add(new Phrase(valeur, policeValeur));
        p.setSpacingAfter(1.2f);
        return p;
    }

    private static String valeur(String valeur) {
        return valeur == null || valeur.isBlank() ? "—" : valeur.trim();
    }

    /**
     * Borne le texte pour tenir sur une seule ligne dans la colonne
     * d'informations. Sans cela, une adresse ou un nom tres long déborde et
     * provoque une seconde page PDF.
     */
    private static String tronquer(String texte) {
        final int maximum = 30;
        if (texte == null || texte.length() <= maximum) {
            return texte;
        }
        return texte.substring(0, maximum - 1).trim() + "…";
    }

    private static String initiales(String nomComplet) {
        if (nomComplet == null || nomComplet.isBlank()) {
            return "A";
        }
        String[] parties = nomComplet.trim().split("\\s+");
        String premiere = parties[0].substring(0, 1).toUpperCase();
        String seconde = parties.length > 1 ? parties[parties.length - 1].substring(0, 1).toUpperCase() : "";
        return premiere + seconde;
    }

    private static void ecrire(Path fichier, byte[] contenu) throws IOException {
        Path parent = fichier.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Files.write(fichier, contenu, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
    }

    private static Font police(float taille, int style, java.awt.Color couleur) {
        return new Font(Font.HELVETICA, taille, style, couleur);
    }
}
