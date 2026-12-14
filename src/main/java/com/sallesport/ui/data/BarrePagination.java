package com.sallesport.ui.data;

import java.util.List;

import org.kordamp.ikonli.javafx.FontIcon;

import com.sallesport.ui.form.Selects;

import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;

public class BarrePagination extends HBox {

    private final Label resume = new Label();
    private final HBox pages = new HBox(2);
    private final HBox choixTaille;
    private final ComboBox<Integer> taille = new ComboBox<>();

    private int total;
    private int courante;
    private Runnable onChangement = () -> { };

    public BarrePagination() {
        getStyleClass().add("pagination");
        setAlignment(Pos.CENTER_LEFT);
        setSpacing(16);

        resume.getStyleClass().add("pagination__resume");
        Region pousse = new Region();
        HBox.setHgrow(pousse, Priority.ALWAYS);

        taille.getItems().setAll(10, 20, 50, 100);
        taille.setValue(20);
        taille.getStyleClass().addAll("champ", "champ--compact");
        taille.setAccessibleText("Lignes par page");
        Selects.configurer(taille, String::valueOf);
        taille.valueProperty().addListener((o, a, n) -> {
            courante = 0;
            majAffichage();
            onChangement.run();
        });
        Label libelleTaille = new Label("Lignes par page");
        libelleTaille.getStyleClass().add("pagination__resume");
        choixTaille = new HBox(8, libelleTaille, taille);
        choixTaille.setAlignment(Pos.CENTER_LEFT);

        pages.setAlignment(Pos.CENTER_RIGHT);
        getChildren().addAll(resume, pousse, choixTaille, pages);
        majAffichage();
    }

    public void setTotal(int total) {
        this.total = Math.max(0, total);
        if (courante >= Pages.nombreDePages(this.total, getTaillePage())) {
            courante = 0;
        }
        majAffichage();
    }

    public void allerA(int page) {
        int max = Pages.nombreDePages(total, getTaillePage()) - 1;
        int cible = Math.max(0, Math.min(max, page));
        if (cible != courante) {
            courante = cible;
            majAffichage();
            onChangement.run();
        }
    }

    private void majAffichage() {
        resume.setText(Pages.resume(courante, getTaillePage(), total));
        int nombre = Pages.nombreDePages(total, getTaillePage());
        pages.getChildren().clear();
        choixTaille.setVisible(total > 10);
        choixTaille.setManaged(choixTaille.isVisible());
        if (nombre <= 1) {
            return;
        }
        pages.getChildren().add(fleche("fa-angle-left", "Page précédente", courante - 1, courante == 0));
        List<Integer> visibles = Pages.visibles(courante, nombre);
        for (int p : visibles) {
            if (p == Pages.ELLIPSE) {
                Label ellipse = new Label("…");
                ellipse.getStyleClass().add("pagination__ellipse");
                pages.getChildren().add(ellipse);
            } else {
                Button b = new Button(String.valueOf(p + 1));
                b.getStyleClass().setAll("pagination__page");
                if (p == courante) {
                    b.getStyleClass().add("pagination__page--active");
                    b.setAccessibleText("Page " + (p + 1) + ", page courante");
                } else {
                    b.setAccessibleText("Page " + (p + 1));
                }
                b.setOnAction(e -> allerA(p));
                pages.getChildren().add(b);
            }
        }
        pages.getChildren().add(fleche("fa-angle-right", "Page suivante", courante + 1, courante >= nombre - 1));
    }

    private Button fleche(String icone, String libelle, int cible, boolean desactive) {
        Button b = new Button();
        b.getStyleClass().setAll("pagination__page");
        FontIcon i = new FontIcon(icone);
        i.getStyleClass().add("pagination__fleche");
        b.setGraphic(i);
        b.setAccessibleText(libelle);
        b.setDisable(desactive);
        b.setOnAction(e -> allerA(cible));
        return b;
    }

    public int getPageCourante() {
        return courante;
    }

    public int getTaillePage() {
        return taille.getValue() == null ? 20 : taille.getValue();
    }

    public int getDebut() {
        return courante * getTaillePage();
    }

    public void setOnChangement(Runnable action) {
        this.onChangement = action == null ? () -> { } : action;
    }
}
