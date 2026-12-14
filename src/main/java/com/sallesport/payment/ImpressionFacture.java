package com.sallesport.payment;

import javafx.geometry.Bounds;
import javafx.print.PageLayout;
import javafx.print.PrinterJob;
import javafx.scene.Node;
import javafx.scene.transform.Scale;
import javafx.stage.Window;

/**
 * Impression d'une facture sur une page A4.
 * Le composant 760 px est mis à l'échelle pour tenir dans la zone imprimable.
 */
public final class ImpressionFacture {

    private ImpressionFacture() {
    }

    /**
     * Ouvre la boîte de dialogue d'impression, puis imprime la carte.
     *
     * @return true si l'utilisateur a imprimé, false s'il a annulé
     * @throws PrinterException si aucune imprimante n'est disponible ou si
     *         l'impression échoue
     */
    public static boolean imprimer(Node carte, Window proprietaire) throws PrinterException {
        if (carte == null) {
            throw new PrinterException("Aucun aperçu de facture à imprimer.");
        }
        PrinterJob job = PrinterJob.createPrinterJob();
        if (job == null) {
            throw new PrinterException(
                    "Aucune imprimante n'est disponible. Vérifiez l'imprimante par défaut.");
        }
        try {
            if (!job.showPrintDialog(proprietaire)) {
                return false;
            }
            PageLayout page = job.getJobSettings().getPageLayout();
            Bounds limites = carte.getBoundsInParent();
            double largeur = Math.max(1, limites.getWidth());
            double hauteur = Math.max(1, limites.getHeight());
            double echelle = Math.min(
                    page.getPrintableWidth() / largeur,
                    page.getPrintableHeight() / hauteur);

            Scale transformation = new Scale(echelle, echelle, 0, 0);
            carte.getTransforms().add(transformation);
            try {
                boolean imprime = job.printPage(page, carte);
                if (imprime) {
                    job.endJob();
                }
                return imprime;
            } finally {
                carte.getTransforms().remove(transformation);
            }
        } finally {
            // Le job est déjà terminé en cas de succès ; cette libération
            // couvre les erreurs et les annulations.
            job.endJob();
        }
    }

    /** Exception d'impression avec un message directement affichable. */
    public static final class PrinterException extends Exception {
        public PrinterException(String message) {
            super(message);
        }

        public PrinterException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
