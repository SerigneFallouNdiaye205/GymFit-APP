package com.sallesport.shell;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Labeled;
import javafx.scene.layout.Region;

public final class AuditScene {

    private static final Path DOSSIER = Paths.get(
            System.getProperty("java.io.tmpdir", "."), "gymfit-audit");

    private AuditScene() {
    }

    public static int auditer(Node racine, String nomEcran) {
        StringBuilder rapport = new StringBuilder();
        rapport.append("AUDIT ").append(nomEcran).append('\n');
        rapport.append("=".repeat(78)).append('\n');

        int[] anomalies = {0};
        parcourir(racine, 0, rapport, anomalies);

        rapport.append('\n').append("=".repeat(78)).append('\n');
        rapport.append("ANOMALIES : ").append(anomalies[0]).append('\n');

        ecrire(nomEcran, rapport.toString());
        return anomalies[0];
    }

    private static void parcourir(Node noeud, int profondeur, StringBuilder rapport, int[] anomalies) {
        // L'interieur d'un graphique se replace en une seconde passe et deborde
        // toujours a la premiere : le controler ici ne dirait rien de vrai.
        if (estInterneDeGraphique(noeud)) {
            rapport.append("  ".repeat(Math.min(profondeur, 12)))
                    .append("... ").append(noeud.getClass().getSimpleName())
                    .append(" (interieur de graphique, non audite)").append('\n');
            return;
        }

        StringBuilder ligne = new StringBuilder();
        ligne.append("  ".repeat(Math.min(profondeur, 12)));
        ligne.append(typeLisible(noeud));

        List<String> alertes = new ArrayList<>();
        decrire(noeud, ligne, alertes);

        rapport.append(ligne);
        if (!alertes.isEmpty()) {
            rapport.append("   <<< ").append(String.join(" | ", alertes));
            anomalies[0] += alertes.size();
        }
        rapport.append('\n');

        if (noeud instanceof Parent parent) {
            for (Node enfant : parent.getChildrenUnmodifiable()) {
                if (enfant.isVisible()) {
                    parcourir(enfant, profondeur + 1, rapport, anomalies);
                }
            }
        }
    }

    private static boolean estInterneDeGraphique(Node noeud) {
        Node courant = noeud;
        while (courant != null) {
            if (courant instanceof javafx.scene.chart.Chart) {
                return true;
            }
            if (courant.getStyleClass().contains("chart")) {
                return true;
            }
            courant = courant.getParent();
        }
        return false;
    }

    private static void decrire(Node noeud, StringBuilder ligne, List<String> alertes) {
        double x = noeud.getLayoutX();
        double y = noeud.getLayoutY();
        double w = noeud.getLayoutBounds().getWidth();
        double h = noeud.getLayoutBounds().getHeight();

        ligne.append(String.format("%-30s %7.0fx%-6.0f @(%5.0f,%5.0f)", nomClasse(noeud), w, h, x, y));

        if (noeud instanceof Labeled labeled && labeled.getText() != null && !labeled.getText().isBlank()) {
            String texte = labeled.getText().replace('\n', ' ');
            if (texte.length() > 34) {
                texte = texte.substring(0, 33) + "…";
            }
            ligne.append(" \"").append(texte).append('"');
        }

        // Un noeud plus large que son parent est un debordement reel, sauf si le
        // parent est un Pane sans contrainte (GridPane, HBox non dimensionne).
        if (noeud.getParent() != null) {
            Bounds parentBounds = noeud.getParent().getBoundsInLocal();
            Bounds mesBounds = noeud.getBoundsInParent();
            if (parentBounds.getWidth() > 0 && mesBounds.getMaxX() > parentBounds.getWidth() + 1.5) {
                alertes.add(String.format("DEBORDE-DROITE maxX=%.0f > %.0f",
                        mesBounds.getMaxX(), parentBounds.getWidth()));
            }
        }

        // Texte plus large que la place disponible (Label non wrappee)
        if (noeud instanceof Labeled labeled && !labeled.isWrapText()
                && labeled.getText() != null && !labeled.getText().isBlank()) {
            double besoin = labeled.prefWidth(-1);
            if (besoin > w + 1.5) {
                alertes.add(String.format("TEXTE-TRONQUE besoin=%.0f largeur=%.0f", besoin, w));
            }
        }

        // Région trop petite pour son contenu
        if (noeud instanceof Region region && region.getMinHeight() > 0
                && h < region.getMinHeight() - 1) {
            alertes.add(String.format("HAUTEUR-INSUFFISANTE %.0f < min %.0f", h, region.getMinHeight()));
        }
    }

    private static String typeLisible(Node noeud) {
        if (noeud instanceof Labeled labeled && labeled.getText() != null
                && !labeled.getText().isBlank()) {
            return "TEXTE";
        }
        return noeud.getClass().getSimpleName();
    }

    private static String nomClasse(Node noeud) {
        var styleClass = noeud.getStyleClass();
        return styleClass.isEmpty() ? "(sans style)" : String.join(".", styleClass);
    }

    private static void ecrire(String nomEcran, String contenu) {
        try {
            Files.createDirectories(DOSSIER);
            Path fichier = DOSSIER.resolve("audit-" + nomEcran + ".txt");
            try (PrintWriter redacteur = new PrintWriter(
                    Files.newBufferedWriter(fichier, StandardCharsets.UTF_8))) {
                redacteur.print(contenu);
            }
        } catch (IOException e) {
            System.err.println("Audit impossible : " + e.getMessage());
        }
    }
}
