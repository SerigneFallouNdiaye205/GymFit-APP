package com.sallesport.ui.data;

import java.util.List;
import java.util.function.Consumer;

import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;

public class PileAvatars extends HBox {

    private int maxVisibles = 4;
    private Avatar.Taille taille = Avatar.Taille.NORMAL;
    private Consumer<Personne> onPersonne = p -> { };
    private Runnable onVoirTout = () -> { };
    private final Label vide = new Label("Aucun participant");

    public PileAvatars() {
        getStyleClass().add("avatar-pile");
        setAlignment(Pos.CENTER_LEFT);
        // Chevauchement : chaque avatar recouvre le precedent de 8 px.
        setSpacing(-8);
        vide.getStyleClass().add("avatar-pile__vide");
    }

    public void setPersonnes(List<Personne> personnes) {
        getChildren().clear();
        if (personnes == null || personnes.isEmpty()) {
            setSpacing(0);
            getChildren().add(vide);
            setAccessibleText(vide.getText());
            return;
        }
        setSpacing(-8);
        int visibles = Math.min(maxVisibles, personnes.size());
        for (int i = 0; i < visibles; i++) {
            Personne p = personnes.get(i);
            Avatar avatar = Avatar.de(p, taille).avecInfobulle(p.nom());
            StackPane anneau = new StackPane(avatar);
            anneau.getStyleClass().add("avatar-pile__item");
            anneau.setFocusTraversable(true);
            anneau.setAccessibleText(p.nom());
            anneau.setOnMouseClicked(e -> {
                onPersonne.accept(p);
                e.consume();
            });
            anneau.setOnKeyPressed(e -> {
                if (e.getCode() == KeyCode.ENTER || e.getCode() == KeyCode.SPACE) {
                    onPersonne.accept(p);
                    e.consume();
                }
            });
            getChildren().add(anneau);
        }
        int reste = personnes.size() - visibles;
        if (reste > 0) {
            Button plus = new Button("+" + reste);
            plus.getStyleClass().setAll("avatar-pile__plus");
            plus.setTooltip(new Tooltip("Voir les " + personnes.size() + " personnes"));
            plus.setOnAction(e -> onVoirTout.run());
            getChildren().add(plus);
        }
        setAccessibleText(Personne.resume(personnes));
    }

    public void setMaxVisibles(int max) {
        this.maxVisibles = Math.max(1, max);
    }

    public void setTaille(Avatar.Taille taille) {
        this.taille = taille;
    }

    public void setOnPersonne(Consumer<Personne> action) {
        this.onPersonne = action == null ? p -> { } : action;
    }

    public void setOnVoirTout(Runnable action) {
        this.onVoirTout = action == null ? () -> { } : action;
    }

    public void setTexteVide(String texte) {
        vide.setText(texte);
    }
}
