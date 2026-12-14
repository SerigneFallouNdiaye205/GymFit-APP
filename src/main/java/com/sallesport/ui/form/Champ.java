package com.sallesport.ui.form;

import java.util.function.Supplier;

import org.kordamp.ikonli.javafx.FontIcon;

import javafx.beans.DefaultProperty;
import javafx.beans.InvalidationListener;
import javafx.beans.Observable;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyStringProperty;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.css.PseudoClass;
import javafx.event.Event;
import javafx.event.EventType;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.ComboBoxBase;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextFormatter;
import javafx.scene.control.TextInputControl;
import javafx.scene.control.Toggle;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

@DefaultProperty("controle")
public class Champ extends VBox {

    public static final EventType<Event> MODIFIE = new EventType<>(Event.ANY, "GYMFIT_CHAMP_MODIFIE");

    private static final PseudoClass ERREUR = PseudoClass.getPseudoClass("erreur");
    private static final PseudoClass VALIDE = PseudoClass.getPseudoClass("valide");

    private static final double SEUIL_COMPTEUR = 0.9;

    private final Label libelle = new Label();
    private final Label marqueRequis = new Label("*");
    private final StackPane zone = new StackPane();
    private final FontIcon iconeSucces = new FontIcon("fa-check");
    private final FontIcon iconeGauche = new FontIcon();
    private HBox boite;
    private final Label aide = new Label();
    private final Label texteErreur = new Label();
    private final HBox erreurBloc;
    private final Label compteur = new Label();
    private final HBox message;

    private final StringProperty label = new SimpleStringProperty(this, "label", "");
    private final StringProperty icone = new SimpleStringProperty(this, "icone", "");
    private final BooleanProperty requis = new SimpleBooleanProperty(this, "requis", false);
    private final StringProperty aideTexte = new SimpleStringProperty(this, "aide", "");
    private final IntegerProperty longueurMax = new SimpleIntegerProperty(this, "longueurMax", 0);
    private final BooleanProperty succesVisible = new SimpleBooleanProperty(this, "succesVisible", false);
    private final ObjectProperty<Node> controle = new SimpleObjectProperty<>(this, "controle");
    private final ReadOnlyStringWrapper erreur = new ReadOnlyStringWrapper(this, "erreur");

    private Supplier<String> regle = () -> null;
    private boolean touche;
    private boolean modifie;
    private boolean styleAjoute;
    private Observable valeurSuivie;

    private final InvalidationListener surValeur = o -> valeurModifiee();
    private final InvalidationListener surFocus = o -> focusChange();

    public Champ() {
        getStyleClass().add("champ-groupe");

        libelle.getStyleClass().add("champ__label");
        libelle.textProperty().bind(label);
        marqueRequis.getStyleClass().add("champ__requis");
        lierVisibilite(marqueRequis, requis);
        HBox entete = new HBox(libelle, marqueRequis);
        entete.getStyleClass().add("champ-groupe__entete");
        lierVisibilite(entete, label.isNotEmpty());

        iconeSucces.getStyleClass().add("champ__succes");
        iconeSucces.setMouseTransparent(true);
        iconeSucces.setVisible(false);
        StackPane.setAlignment(iconeSucces, Pos.CENTER_RIGHT);
        StackPane.setMargin(iconeSucces, new Insets(0, 14, 0, 0));
        zone.setAlignment(Pos.CENTER_LEFT);
        zone.getChildren().add(iconeSucces);

        aide.getStyleClass().add("champ__aide");
        aide.textProperty().bind(aideTexte);
        aide.setWrapText(true);
        aide.setMinWidth(0);
        aide.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(aide, Priority.ALWAYS);

        FontIcon iconeErreur = new FontIcon("fa-exclamation-circle");
        iconeErreur.getStyleClass().add("champ__erreur-icone");
        iconeErreur.setTranslateY(2);
        texteErreur.getStyleClass().add("champ__erreur");
        texteErreur.setWrapText(true);
        texteErreur.setMinWidth(0);
        texteErreur.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(texteErreur, Priority.ALWAYS);
        erreurBloc = new HBox(6, iconeErreur, texteErreur);
        erreurBloc.setAlignment(Pos.TOP_LEFT);
        erreurBloc.setMinWidth(0);
        erreurBloc.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(erreurBloc, Priority.ALWAYS);

        compteur.getStyleClass().add("champ__compteur");
        compteur.setMinWidth(Region.USE_PREF_SIZE);

        Region pousse = new Region();
        HBox.setHgrow(pousse, Priority.SOMETIMES);
        message = new HBox(aide, erreurBloc, pousse, compteur);
        message.getStyleClass().add("champ-groupe__message");

        getChildren().addAll(entete, zone, message);

        controle.addListener((o, ancien, nouveau) -> attacher(ancien, nouveau));
        // FXML attache le controle (enfant par defaut) avant de lire
        // l'attribut icone : sans ce relancement, la boite a icone ne se
        // formerait jamais sur un Champ declare en FXML.
        icone.addListener((o, ancien, nouveau) -> {
            if (controle.get() != null
                    && (ancien == null || ancien.isBlank())
                    && nouveau != null && !nouveau.isBlank()) {
                Node c = controle.get();
                attacher(c, c);
            }
        });
        longueurMax.addListener(o -> {
            appliquerLimite();
            majCompteur();
            majMessage();
        });
        aideTexte.addListener(o -> majMessage());
        succesVisible.addListener(o -> afficher(erreur.get()));
        majMessage();
    }

    public Champ(String label, Node controle) {
        this();
        setLabel(label);
        setControle(controle);
    }

    // ------------------------------------------------------------ validation

    public void setRegle(Supplier<String> regle) {
        this.regle = regle == null ? () -> null : regle;
    }

    public boolean valider() {
        touche = true;
        return evaluer();
    }


    public void afficherErreur(String message) {
        touche = true;
        afficher(message);
    }

    public void effacerErreur() {
        afficher(null);
    }

    public void reinitialiser() {
        touche = false;
        modifie = false;
        afficher(null);
    }

    public void marquerPropre() {
        modifie = false;
    }

    public boolean isModifie() {
        return modifie;
    }

    public boolean estEnErreur() {
        return erreur.get() != null;
    }

    public void focaliser() {
        Node c = getControle();
        if (c == null) {
            return;
        }
        Node cible = c instanceof ControleDeChamp compose ? compose.cibleFocus() : c;
        cible.requestFocus();
    }

    private boolean evaluer() {
        String e = regle.get();
        if (e == null && getLongueurMax() > 0 && getControle() instanceof TextInputControl saisie) {
            e = Regles.longueurMax(saisie.getText(), getLongueurMax());
        }
        afficher(e);
        return e == null;
    }

    private void afficher(String e) {
        erreur.set(e);
        pseudoClassStateChanged(ERREUR, e != null);
        texteErreur.setText(e == null ? "" : e);

        boolean valide = e == null && isSuccesVisible() && touche && !estVide();
        pseudoClassStateChanged(VALIDE, valide);
        iconeSucces.setVisible(valide);

        Node c = getControle();
        if (c != null) {
            // Le lecteur d'ecran lit l'erreur, sinon l'aide, avec le champ.
            c.setAccessibleHelp(e != null ? e : aideTexte.get());
        }
        majMessage();
    }

    private void valeurModifiee() {
        modifie = true;
        majCompteur();
        fireEvent(new Event(MODIFIE));
        if (erreur.get() != null || (isSuccesVisible() && touche)) {
            evaluer();
        }
    }

    private void focusChange() {
        Node c = getControle();
        if (c != null && !c.isFocusWithin() && modifie) {
            touche = true;
            evaluer();
        }
    }

    private boolean estVide() {
        Node c = getControle();
        if (c instanceof ControleDeChamp compose) {
            // Champ compose (ChampMotDePasse, ChampMontant, ChampRecherche...) :
            // la valeur vit dans le controle, pas dans un TextInputControl natif.
            if (compose.valeurObservable() instanceof StringProperty valeur) {
                String texte = valeur.get();
                return texte == null || texte.isBlank();
            }
            return false;
        }
        if (c instanceof TextInputControl saisie) {
            return saisie.getText() == null || saisie.getText().isBlank();
        }
        if (c instanceof ComboBoxBase<?> liste) {
            return liste.getValue() == null;
        }
        return false;
    }

    // ------------------------------------------------------------- controle

    private void attacher(Node ancien, Node nouveau) {
        if (ancien != null) {
            zone.getChildren().remove(boite != null ? boite : ancien);
            boite = null;
            ancien.getStyleClass().remove("champ-saisie");
            ancien.focusWithinProperty().removeListener(surFocus);
            if (valeurSuivie != null) {
                valeurSuivie.removeListener(surValeur);
            }
            if (styleAjoute) {
                ancien.getStyleClass().remove("champ");
            }
        }
        valeurSuivie = null;
        styleAjoute = false;
        if (nouveau == null) {
            return;
        }

        if (nouveau instanceof Region r) {
            r.setMaxWidth(Double.MAX_VALUE);
        }
        boolean natif = nouveau instanceof TextInputControl || nouveau instanceof ComboBoxBase<?>;

        Node affiche = nouveau;
        if (!icone.get().isBlank()) {
            // Icone portee a gauche de la saisie, dans une boite du form
            // system : c'est la boite qui porte le cadre, la saisie
            // dedans devient transparente (.champ-boite > .champ-saisie).
            iconeGauche.setIconLiteral(icone.get());
            iconeGauche.getStyleClass().setAll("champ__icone");
            iconeGauche.setMouseTransparent(true);
            if (nouveau instanceof Region r) {
                HBox.setHgrow(r, Priority.ALWAYS);
            }
            if (natif) {
                nouveau.getStyleClass().remove("champ");
                nouveau.getStyleClass().add("champ-saisie");
            }
            boite = new HBox(8, iconeGauche, nouveau);
            boite.getStyleClass().add("champ-boite");
            boite.setMaxWidth(Double.MAX_VALUE);
            boite.setOnMouseClicked(e -> {
                if (e.getTarget() != nouveau) {
                    nouveau.requestFocus();
                }
            });
            affiche = boite;
        } else if (natif && !nouveau.getStyleClass().contains("champ")) {
            nouveau.getStyleClass().add("champ");
            styleAjoute = true;
        }
        zone.getChildren().add(0, affiche);
        if (nouveau instanceof TextArea zoneTexte) {
            zoneTexte.setWrapText(true);
            zoneTexte.setPrefRowCount(4);
        }
        libelle.setLabelFor(nouveau);
        nouveau.setAccessibleText(label.get());

        valeurSuivie = valeurDe(nouveau);
        if (valeurSuivie != null) {
            valeurSuivie.addListener(surValeur);
        }
        nouveau.focusWithinProperty().addListener(surFocus);
        appliquerLimite();
        majCompteur();
    }

    private static Observable valeurDe(Node n) {
        if (n instanceof ControleDeChamp compose) {
            return compose.valeurObservable();
        }
        if (n instanceof TextInputControl saisie) {
            return saisie.textProperty();
        }
        if (n instanceof ComboBoxBase<?> liste) {
            return liste.valueProperty();
        }
        if (n instanceof Toggle bascule) {
            return bascule.selectedProperty();
        }
        return null;
    }

    private void appliquerLimite() {
        int max = getLongueurMax();
        if (max <= 0 || !(getControle() instanceof TextInputControl saisie)
                || saisie.getTextFormatter() != null) {
            return;
        }
        saisie.setTextFormatter(new TextFormatter<String>(change -> {
            int exces = change.getControlNewText().length() - getLongueurMax();
            if (exces <= 0 || getLongueurMax() <= 0) {
                return change;
            }
            String ajout = change.getText();
            if (ajout.length() < exces) {
                return null;
            }
            String garde = ajout.substring(0, ajout.length() - exces);
            change.setText(garde);
            int position = change.getRangeStart() + garde.length();
            change.setCaretPosition(position);
            change.setAnchor(position);
            return change;
        }));
    }

    private void majCompteur() {
        int max = getLongueurMax();
        compteur.getStyleClass().removeAll("champ__compteur--proche", "champ__compteur--depasse");
        if (max <= 0 || !(getControle() instanceof TextInputControl saisie)) {
            return;
        }
        int n = saisie.getText() == null ? 0 : saisie.getText().length();
        compteur.setText(n + " / " + max);
        if (n > max) {
            compteur.getStyleClass().add("champ__compteur--depasse");
        } else if (n >= Math.ceil(max * SEUIL_COMPTEUR)) {
            compteur.getStyleClass().add("champ__compteur--proche");
        }
    }

    private void majMessage() {
        boolean enErreur = erreur.get() != null;
        boolean avecAide = aideTexte.get() != null && !aideTexte.get().isBlank();
        boolean avecCompteur = getLongueurMax() > 0;
        montrer(erreurBloc, enErreur);
        montrer(aide, !enErreur && avecAide);
        montrer(compteur, avecCompteur);
        montrer(message, enErreur || avecAide || avecCompteur);
    }

    private static void montrer(Node n, boolean visible) {
        n.setVisible(visible);
        n.setManaged(visible);
    }

    private static void lierVisibilite(Node n, javafx.beans.value.ObservableBooleanValue condition) {
        n.visibleProperty().bind(condition);
        n.managedProperty().bind(condition);
    }

    // ------------------------------------------------------------ proprietes

    public StringProperty labelProperty() { return label; }
    public String getLabel() { return label.get(); }
    public void setLabel(String valeur) { label.set(valeur); }

    public StringProperty iconeProperty() { return icone; }
    public String getIcone() { return icone.get(); }
    public void setIcone(String valeur) { icone.set(valeur); }

    public BooleanProperty requisProperty() { return requis; }
    public boolean isRequis() { return requis.get(); }
    public void setRequis(boolean valeur) { requis.set(valeur); }

    public StringProperty aideProperty() { return aideTexte; }
    public String getAide() { return aideTexte.get(); }
    public void setAide(String valeur) { aideTexte.set(valeur); }

    public IntegerProperty longueurMaxProperty() { return longueurMax; }
    public int getLongueurMax() { return longueurMax.get(); }
    public void setLongueurMax(int valeur) { longueurMax.set(valeur); }

    /** Affiche une coche verte quand la valeur est valide. A reserver aux cas ou c'est utile. */
    public BooleanProperty succesVisibleProperty() { return succesVisible; }
    public boolean isSuccesVisible() { return succesVisible.get(); }
    public void setSuccesVisible(boolean valeur) { succesVisible.set(valeur); }

    public ObjectProperty<Node> controleProperty() { return controle; }
    public Node getControle() { return controle.get(); }
    public void setControle(Node valeur) { controle.set(valeur); }

    public ReadOnlyStringProperty erreurProperty() { return erreur.getReadOnlyProperty(); }
    public String getErreur() { return erreur.get(); }
}
