package com.sallesport.export;

import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Font;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

import com.sallesport.ui.format.Formats;

/** Formats d'export de la liste des abonnements : PDF et CSV (Excel). */
public final class ListeAbonnementsExport {

    /** Une ligne telle qu'elle apparait dans le tableau. */
    public record Ligne(String matricule, String adherent, String telephone, String formule,
                        String montant, String debut, String fin, String dureeRestante,
                        String statut) { }

    private static final Color BLEU = new Color(37, 99, 235);
    private static final Color TEXTE = new Color(23, 25, 31);
    private static final Color SECONDAIRE = new Color(112, 119, 132);
    private static final Color BORDURE = new Color(229, 232, 238);

    private ListeAbonnementsExport() {
    }

    // ------------------------------------------------------------------
    // CSV + BOM UTF-8 : ouverture directe dans Excel, sans dependance.
    // ------------------------------------------------------------------
    public static String csv(List<Ligne> lignes) {
        StringBuilder contenu = new StringBuilder("\uFEFF");
        contenu.append("Matricule;Adherent;Telephone;Formule;Montant;Debut;Fin;Duree restante;Statut\n");
        for (Ligne l : lignes) {
            contenu.append(String.join(";",
                    csv(l.matricule()), csv(l.adherent()), csv(l.telephone()), csv(l.formule()),
                    csv(l.montant()), csv(l.debut()), csv(l.fin()), csv(l.dureeRestante()),
                    csv(l.statut())))
                    .append('\n');
        }
        return contenu.toString();
    }

    public static void ecrireCsv(Path fichier, List<Ligne> lignes) throws IOException {
        ecrire(fichier, csv(lignes).getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    private static String csv(String valeur) {
        if (valeur == null) {
            return "";
        }
        String propre = valeur.replace('\n', ' ').replace('\r', ' ');
        return propre.contains(";") || propre.contains("\"")
                ? "\"" + propre.replace("\"", "\"\"") + "\""
                : propre;
    }

    // ------------------------------------------------------------------
    // PDF paysage pour accueillir les neuf colonnes du tableau.
    // ------------------------------------------------------------------
    public static byte[] pdf(String titre, List<Ligne> lignes) throws IOException {
        ByteArrayOutputStream sortie = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A4.rotate(), 32, 32, 32, 32);
        try {
            PdfWriter.getInstance(document, sortie);
            document.open();

            Paragraph marque = new Paragraph("GYMFIT", police(20, Font.BOLD, BLEU));
            document.add(marque);

            Paragraph titreDoc = new Paragraph(titre, police(17, Font.BOLD, TEXTE));
            titreDoc.setSpacingBefore(6);
            document.add(titreDoc);

            Paragraph contexte = new Paragraph(
                    "Edite le " + LocalDate.now() + " · " + lignes.size()
                            + (lignes.size() > 1 ? " abonnements" : " abonnement"),
                    police(9, Font.NORMAL, SECONDAIRE));
            contexte.setSpacingAfter(14);
            document.add(contexte);

            PdfPTable table = new PdfPTable(new float[] {
                    1.1f, 2.1f, 1.2f, 1.2f, 1.2f, 1.0f, 1.0f, 1.2f, 1.0f
            });
            table.setWidthPercentage(100);
            for (String libelle : List.of("MATRICULE", "ADHERENT", "TELEPHONE", "FORMULE",
                    "MONTANT", "DEBUT", "FIN", "DUREE RESTANTE", "STATUT")) {
                PdfPCell cellule = new PdfPCell(new Phrase(libelle, police(8, Font.BOLD, Color.WHITE)));
                cellule.setBackgroundColor(BLEU);
                cellule.setBorder(Rectangle.NO_BORDER);
                cellule.setPadding(6);
                table.addCell(cellule);
            }
            table.setHeaderRows(1);

            for (Ligne l : lignes) {
                for (String valeur : List.of(l.matricule(), l.adherent(), l.telephone(), l.formule(),
                        l.montant(), l.debut(), l.fin(), l.dureeRestante(), l.statut())) {
                    PdfPCell cellule = new PdfPCell(new Phrase(Objects.toString(valeur, ""),
                            police(8, Font.NORMAL, TEXTE)));
                    cellule.setBorderColor(BORDURE);
                    cellule.setPadding(5);
                    table.addCell(cellule);
                }
            }
            document.add(table);
            document.close();
            return sortie.toByteArray();
        } catch (DocumentException e) {
            throw new IOException("La creation du PDF a echoue.", e);
        } finally {
            if (document.isOpen()) {
                document.close();
            }
        }
    }

    public static void ecrirePdf(Path fichier, String titre, List<Ligne> lignes) throws IOException {
        ecrire(fichier, pdf(titre, lignes));
    }

    private static void ecrire(Path fichier, byte[] contenu) throws IOException {
        Path parent = fichier.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Files.write(fichier, contenu, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
    }

    private static Font police(float taille, int style, Color couleur) {
        return new Font(Font.HELVETICA, taille, style, couleur);
    }

    /** Libelle de statut identique dans le tableau, le CSV et le PDF. */
    public static String libelleStatut(String code) {
        if (code == null || code.isBlank()) {
            return "Inconnu";
        }
        return switch (code.trim().toUpperCase(Locale.ROOT)) {
            case "ACTIF", "ACTIVE", "A_VENIR" -> "Actif";
            case "EXPIRE", "EXPIRED" -> "Expiré";
            case "SUSPENDU", "SUSPENDED" -> "Suspendu";
            default -> Formats.capitaliser(code.replace('_', ' '));
        };
    }
}
