package com.sallesport.ui.data;

import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.Stop;

public class MiniCourbe extends Region {

    private static final double MARGE = 3.0;
    private static final double TETE = 5.0;
    private final Canvas toile = new Canvas();
    private final double[] valeurs;
    private final Region sonde = new Region();
    private final double epaisseurTrait;

    public MiniCourbe(double largeur, double hauteur, double... valeurs) {
        this(largeur, hauteur, 1.6, valeurs);
    }

    /**
     * Mini-courbe avec une épaisseur de trait explicite, sans ambiguïté avec
     * le constructeur à valeurs variables.
     */
    public static MiniCourbe avecTrait(
            double largeur, double hauteur, double epaisseur, double... valeurs) {
        return new MiniCourbe(largeur, hauteur, epaisseur, valeurs);
    }

    private MiniCourbe(
            double largeur, double hauteur, double epaisseur, double[] valeurs) {
        getStyleClass().add("sparkline");
        setMinSize(largeur, hauteur);
        setPrefSize(largeur, hauteur);
        setMaxSize(largeur, hauteur);

        this.epaisseurTrait = epaisseur > 0 ? epaisseur : 1.6;
        this.valeurs = valeurs == null ? new double[0] : valeurs.clone();

        toile.setWidth(largeur);
        toile.setHeight(hauteur);
        toile.setMouseTransparent(true);

        sonde.getStyleClass().add("sparkline__sonde");
        sonde.setMaxSize(0, 0);
        sonde.setMouseTransparent(true);

        getChildren().addAll(sonde, toile);

        // Tant que la feuille n'a pas resolu la couleur de la sonde, la
        // peinture repart avec le repli ; des que la sonde obtient son
        // fond, on repeint avec la vraie teinte du theme actif.
        sonde.backgroundProperty().addListener((obs, avant, apres) -> dessiner());
        dessiner();
    }

    private Color couleurCourbe() {
        if (sonde.getBackground() != null && !sonde.getBackground().getFills().isEmpty()
                && sonde.getBackground().getFills().get(0).getFill() instanceof Color c) {
            return c;
        }
        return Color.web("#2563EB");   // repli : le temps de la resolution CSS
    }

    private void dessiner() {
        double w = toile.getWidth();
        double h = toile.getHeight();
        GraphicsContext g = toile.getGraphicsContext2D();
        g.clearRect(0, 0, w, h);

        if (valeurs.length < 2 || w <= 2 * MARGE || h <= TETE + 2 * MARGE) {
            return;
        }

        double min = Double.MAX_VALUE;
        double max = -Double.MAX_VALUE;
        for (double v : valeurs) {
            min = Math.min(min, v);
            max = Math.max(max, v);
        }
        double portee = max - min;
        if (portee == 0) {
            // Courbe plate : honest quand le total ne bouge pas. On lui
            // laisse le milieu du cadre pour qu'elle reste dessinee.
            portee = 1;
        }

        int n = valeurs.length;
        double pas = (w - 2 * MARGE) / (n - 1);
        double[] x = new double[n];
        double[] y = new double[n];
        for (int i = 0; i < n; i++) {
            x[i] = MARGE + i * pas;
            double rel = portee == 0 ? 0.5 : (valeurs[i] - min) / portee;
            y[i] = TETE + (1 - rel) * (h - TETE - 2 * MARGE);
        }

        Color base = couleurCourbe();
        Color voile = Color.color(base.getRed(), base.getGreen(), base.getBlue(), 0.30);
        Color transp = Color.color(base.getRed(), base.getGreen(), base.getBlue(), 0.0);

        // Voile sous la courbe : le meme degrade qui s'eteint que le
        // grand graphique, a l'echelle de la carte.
        g.setFill(new LinearGradient(0, TETE, 0, h, false, CycleMethod.NO_CYCLE,
                new Stop(0, voile), new Stop(1, transp)));
        g.beginPath();
        g.moveTo(x[0], h - MARGE);
        for (int i = 0; i < n; i++) {
            g.lineTo(x[i], y[i]);
        }
        g.lineTo(x[n - 1], h - MARGE);
        g.closePath();
        g.fill();

        // Le trait porte la lecture, comme la grande courbe.
        g.setStroke(base);
        g.setLineWidth(epaisseurTrait);
        g.setLineCap(javafx.scene.shape.StrokeLineCap.ROUND);
        g.beginPath();
        g.moveTo(x[0], y[0]);
        for (int i = 1; i < n; i++) {
            g.lineTo(x[i], y[i]);
        }
        g.stroke();

        // Point final : rond 8px, centre blanc, contour bleu #2563eb 2px
        double cx = x[n - 1];
        double cy = y[n - 1];
        g.setFill(base);
        g.fillOval(cx - 4, cy - 4, 8, 8);
        g.setFill(Color.WHITE);
        g.fillOval(cx - 2, cy - 2, 4, 4);
    }
}
