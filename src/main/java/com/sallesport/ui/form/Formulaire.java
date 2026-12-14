package com.sallesport.ui.form;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

import org.kordamp.ikonli.javafx.FontIcon;

import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.concurrent.Task;
import javafx.geometry.Bounds;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

public class Formulaire extends VBox {

    private static final long DUREE_MIN_CHARGEMENT_MS = 350;

    private final VBox bandeau = new VBox(2);
    private final Label titreBandeau = new Label();
    private final Label texteBandeau = new Label();
    private final StringProperty objet = new SimpleStringProperty(this, "objet", "");
    private final BooleanProperty modifie = new SimpleBooleanProperty(this, "modifie", false);
    private final BooleanProperty enCours = new SimpleBooleanProperty(this, "enCours", false);

    public Formulaire() {
        getStyleClass().add("formulaire");

        titreBandeau.getStyleClass().add("formulaire-erreur-global__titre");
        texteBandeau.getStyleClass().add("formulaire-erreur-global__liste");
        texteBandeau.setWrapText(true);
        FontIcon icone = new FontIcon("fa-exclamation-triangle");
        icone.getStyleClass().add("champ__erreur-icone");
        VBox textes = new VBox(2, titreBandeau, texteBandeau);
        HBox ligne = new HBox(10, icone, textes);
        ligne.setAlignment(Pos.TOP_LEFT);
        bandeau.getChildren().add(ligne);
        bandeau.getStyleClass().add("formulaire-erreur-global");
        bandeau.setAccessibleRoleDescription("Alerte");
        montrerBandeau(false);
        getChildren().add(bandeau);

        addEventHandler(Champ.MODIFIE, e -> modifie.set(true));
    }

    // ---------------------------------------------------------- validation

    public boolean validerTout() {
        List<Champ> fautifs = new ArrayList<>();
        for (Champ champ : champs()) {
            if (!champ.valider()) {
                fautifs.add(champ);
            }
        }
        if (fautifs.isEmpty()) {
            masquerErreur();
            return true;
        }
        String quoi = objet.get() == null || objet.get().isBlank() ? "" : " " + objet.get();
        afficherErreur("Impossible d'enregistrer" + quoi,
                fautifs.size() == 1
                        ? "Vérifiez l'information signalée ci-dessous."
                        : "Vérifiez les " + fautifs.size() + " informations signalées ci-dessous.");
        Champ premier = fautifs.get(0);
        premier.focaliser();
        // Le bandeau dit "signalees ci-dessous" : on le montre avec le premier
        // champ fautif quand les deux tiennent dans la vue, sinon le champ.
        applyCss();
        layout();
        rendreVisible(tiennentEnsemble(bandeau, premier) ? bandeau : premier);
        return false;
    }

    public void afficherErreur(String titre, String texte) {
        titreBandeau.setText(titre);
        texteBandeau.setText(texte);
        texteBandeau.setVisible(texte != null && !texte.isBlank());
        texteBandeau.setManaged(texteBandeau.isVisible());
        montrerBandeau(true);
        rendreVisible(bandeau);
    }

    public void masquerErreur() {
        montrerBandeau(false);
    }

    private void montrerBandeau(boolean visible) {
        bandeau.setVisible(visible);
        bandeau.setManaged(visible);
    }

    /** Tous les champs actifs du formulaire, dans l'ordre de l'arbre. */
    public List<Champ> champs() {
        List<Champ> resultat = new ArrayList<>();
        collecter(this, resultat);
        return resultat;
    }

    private static void collecter(Parent parent, List<Champ> resultat) {
        for (Node n : parent.getChildrenUnmodifiable()) {
            if (!n.isVisible() || !n.isManaged() || n.isDisabled()) {
                continue;
            }
            if (n instanceof Champ champ) {
                resultat.add(champ);
            } else if (n instanceof Parent p) {
                collecter(p, resultat);
            }
        }
    }

    public void marquerPropre() {
        champs().forEach(Champ::marquerPropre);
        modifie.set(false);
    }

    public void reinitialiserValidation() {
        champs().forEach(Champ::reinitialiser);
        masquerErreur();
    }

    // -------------------------------------------------------------- envoi

    public <T> void soumettre(Button bouton, String libelleEnCours, Callable<T> travail,
                              Consumer<T> succes, Consumer<Throwable> echec) {
        if (enCours.get() || !validerTout()) {
            return;
        }
        masquerErreur();
        enCours.set(true);
        Runnable restaurer = EtatBouton.enCours(bouton, libelleEnCours);

        Task<T> tache = new Task<>() {
            @Override
            protected T call() throws Exception {
                long debut = System.currentTimeMillis();
                T resultat = travail.call();
                long reste = DUREE_MIN_CHARGEMENT_MS - (System.currentTimeMillis() - debut);
                if (reste > 0) {
                    Thread.sleep(reste);
                }
                return resultat;
            }
        };
        tache.setOnSucceeded(e -> {
            restaurer.run();
            enCours.set(false);
            succes.accept(tache.getValue());
        });
        tache.setOnFailed(e -> {
            restaurer.run();
            enCours.set(false);
            echec.accept(tache.getException());
        });
        Thread fil = new Thread(tache, "gymfit-envoi-formulaire");
        fil.setDaemon(true);
        fil.start();
    }

    // ---------------------------------------------------------- defilement

    private static ScrollPane defilementDe(Node cible) {
        Node n = cible.getParent();
        while (n != null && !(n instanceof ScrollPane)) {
            n = n.getParent();
        }
        return n instanceof ScrollPane s && s.getContent() != null ? s : null;
    }

    /** Vrai si le haut de {@code a} et le bas de {@code b} tiennent dans la vue. */
    private static boolean tiennentEnsemble(Node a, Node b) {
        ScrollPane defilement = defilementDe(a);
        if (defilement == null) {
            return true;
        }
        Bounds ba = a.localToScene(a.getBoundsInLocal());
        Bounds bb = b.localToScene(b.getBoundsInLocal());
        return bb.getMaxY() - ba.getMinY() + 48 <= defilement.getViewportBounds().getHeight();
    }

    static void rendreVisible(Node cible) {
        ScrollPane defilement = defilementDe(cible);
        if (defilement == null) {
            return;
        }
        Node contenu = defilement.getContent();
        Bounds dansContenu = contenu.sceneToLocal(cible.localToScene(cible.getBoundsInLocal()));
        double hauteurContenu = contenu.getBoundsInLocal().getHeight();
        double hauteurVue = defilement.getViewportBounds().getHeight();
        if (dansContenu == null || hauteurContenu <= hauteurVue) {
            return;
        }
        double haut = Math.max(0, dansContenu.getMinY() - 24);
        defilement.setVvalue(haut / (hauteurContenu - hauteurVue));
    }

    // ------------------------------------------------------------ proprietes

    public StringProperty objetProperty() { return objet; }
    public String getObjet() { return objet.get(); }
    public void setObjet(String valeur) { objet.set(valeur); }

    public BooleanProperty modifieProperty() { return modifie; }
    public boolean isModifie() { return modifie.get(); }

    public BooleanProperty enCoursProperty() { return enCours; }
    public boolean isEnCours() { return enCours.get(); }
}
