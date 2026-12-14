package com.sallesport.ui.form;

import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

public class SectionFormulaire extends VBox {

    private final StringProperty titre = new SimpleStringProperty(this, "titre", "");
    private final StringProperty description = new SimpleStringProperty(this, "description", "");

    public SectionFormulaire() {
        getStyleClass().add("formulaire-section");

        Label labelTitre = new Label();
        labelTitre.getStyleClass().add("formulaire-section__titre");
        labelTitre.textProperty().bind(titre);

        Label labelDescription = new Label();
        labelDescription.getStyleClass().add("formulaire-section__description");
        labelDescription.setWrapText(true);
        labelDescription.textProperty().bind(description);
        labelDescription.visibleProperty().bind(description.isNotEmpty());
        labelDescription.managedProperty().bind(labelDescription.visibleProperty());

        VBox entete = new VBox(labelTitre, labelDescription);
        entete.getStyleClass().add("formulaire-section__entete");
        getChildren().add(entete);
    }

    public StringProperty titreProperty() { return titre; }
    public String getTitre() { return titre.get(); }
    public void setTitre(String valeur) { titre.set(valeur); }

    public StringProperty descriptionProperty() { return description; }
    public String getDescription() { return description.get(); }
    public void setDescription(String valeur) { description.set(valeur); }
}
