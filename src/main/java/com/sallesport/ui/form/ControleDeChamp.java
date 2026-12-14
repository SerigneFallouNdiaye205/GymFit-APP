package com.sallesport.ui.form;

import javafx.beans.Observable;
import javafx.scene.Node;

public interface ControleDeChamp {

    Observable valeurObservable();

    default Node cibleFocus() {
        return (Node) this;
    }
}
