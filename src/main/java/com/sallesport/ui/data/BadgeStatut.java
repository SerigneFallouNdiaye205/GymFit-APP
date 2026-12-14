package com.sallesport.ui.data;

import javafx.scene.control.Label;

public class BadgeStatut extends Label {

    public BadgeStatut() {
        getStyleClass().add("badge");
        setMinWidth(USE_PREF_SIZE);
    }

    public BadgeStatut(String code) {
        this();
        setStatut(code);
    }

    public BadgeStatut(String libelle, Statuts.Ton ton) {
        this();
        appliquer(new Statuts.Rendu(libelle, ton));
    }

    public void setStatut(String code) {
        appliquer(Statuts.rendu(code));
    }

    private void appliquer(Statuts.Rendu r) {
        for (Statuts.Ton t : Statuts.Ton.values()) {
            getStyleClass().remove(t.classe);
        }
        getStyleClass().add(r.ton().classe);
        setText(r.libelle());
        setAccessibleText("Statut : " + r.libelle());
    }
}
