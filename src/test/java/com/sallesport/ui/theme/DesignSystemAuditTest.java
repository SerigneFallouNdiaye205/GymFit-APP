package com.sallesport.ui.theme;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import javafx.fxml.FXML;

import com.sallesport.controller.AjouterAbonnementController;
import com.sallesport.controller.DashboardMembreController;
import com.sallesport.controller.GestionAbonnementsController;
import org.junit.jupiter.api.Test;

/**
 * Audit statique du design system.
 *
 * <p>Ce test n'est pas un test de fonctionnalite : c'est un test de
 * REGLE. Il garantit que l'application ne peut pas re-tomber dans le
 * bricolage, a savoir :
 *
 * <ul>
 *   <li>aucune classe ecrite dans un FXML ne reste sans regle CSS ;</li>
 *   <li>les ecrans migres (coquille, connexion, quatre tableaux de bord)
 *       ne dependent pas du pont v1 ({@code bridge.css}), qui doit
 *       disparaitre ;</li>
 *   <li>aucun FXML ne charge lui-meme une feuille de style
 *       ({@code stylesheets=}), le theme etant charge par
 *       {@link ThemeManager} uniquement.</li>
 * </ul>
 *
 * <p>Ces trois regles etaient deja formulees dans le cahier des charges.
 * Elles etaient simplement sans garde-fou : c'est pour cela que dix-sept
 * classes anglaises intermediaires ont pu vivre plusieurs semaines sans
 * style, masquees par le pont.
 */
class DesignSystemAuditTest {

    private static final Path RACINE = Path.of("src", "main", "resources");

    /** Recupere le contenu concatene de toutes les couches CSS. */
    private String cssConcatene() throws IOException {
        StringBuilder sb = new StringBuilder();
        try (var flux = Files.list(RACINE.resolve("css"))) {
            flux.filter(p -> p.toString().endsWith(".css")).sorted()
                .forEach(p -> {
                    try {
                        sb.append(Files.readString(p, StandardCharsets.UTF_8)).append('\n');
                    } catch (IOException e) {
                        throw new IllegalStateException(e);
                    }
                });
        }
        return sb.toString();
    }

    /** Couches du design system : tout sauf le pont v1. */
    private String cssSansLePont() throws IOException {
        StringBuilder sb = new StringBuilder();
        try (var flux = Files.list(RACINE.resolve("css"))) {
            flux.filter(p -> p.toString().endsWith(".css"))
                .filter(p -> !p.getFileName().toString().equals("bridge.css"))
                .sorted()
                .forEach(p -> {
                    try {
                        sb.append(Files.readString(p, StandardCharsets.UTF_8)).append('\n');
                    } catch (IOException e) {
                        throw new IllegalStateException(e);
                    }
                });
        }
        return sb.toString();
    }

    /** Tous les noms de classes presents dans les attributs styleClass d'un FXML. */
    private Set<String> classesDe(String contenuFxml) {
        Set<String> classes = new LinkedHashSet<>();
        Matcher m = Pattern.compile("styleClass=\"([^\"]+)\"").matcher(contenuFxml);
        while (m.find()) {
            for (String brut : m.group(1).split(",")) {
                String c = brut.trim();
                if (!c.isEmpty()) {
                    classes.add(c);
                }
            }
        }
        return classes;
    }

    static boolean regleExiste(String css, String classe) {
        // ^\.classe(?![\w-])  : le point debute la ligne, la classe est suivie
        // d'un saut de ligne, d'un espace ou d'{' - jamais d'un autre mot.
        for (String ligne : css.split("\n")) {
            if (ligne.startsWith("." + classe)) {
                String reste = ligne.substring(classe.length() + 1);
                if (reste.isEmpty() || !Character.isLetterOrDigit(reste.charAt(0))
                        && reste.charAt(0) != '-' && reste.charAt(0) != '_') {
                    return true;
                }
            }
        }
        return false;
    }

    @Test
    void aucuneClasseSansRegleCssDansAucunFxml() throws IOException {
        String css = cssConcatene();
        List<String> fautes = new ArrayList<>();
        try (var flux = Files.list(RACINE.resolve("fxml"))) {
            flux.filter(p -> p.toString().endsWith(".fxml")).sorted().forEach(p -> {
                try {
                    String contenu = Files.readString(p, StandardCharsets.UTF_8);
                    for (String classe : classesDe(contenu)) {
                        if (!regleExiste(css, classe)) {
                            fautes.add(p.getFileName() + " : " + classe);
                        }
                    }
                } catch (IOException e) {
                    throw new IllegalStateException(e);
                }
            });
        }
        assertEquals(List.of(), fautes,
                "Des classes FXML n'ont aucune regle CSS. Soit la regle manque, "
                + "soit l'ecran utilise encore un vocabulaire hors design system.");
    }

    @Test
    void ecransModernesSansDependanceAuPontV1() throws IOException {
        String css = cssSansLePont();
        List<String> ecrans = List.of(
                "shell.fxml", "login.fxml",
                "dashboard-admin.fxml", "dashboard-membre.fxml",
                "dashboard-coach.fxml", "dashboard-receptionniste.fxml",
                // Form system (etape 02) et data display (etape 03)
                "ajouter-membre.fxml", "ajouter-paiement.fxml", "gestion-membres.fxml",
                "ajouter-abonnement.fxml", "gestion-abonnements.fxml",
                // Data display (etape 04) : liste des paiements
                "gestion-paiements.fxml",
                "gestion-seances.fxml",
                "Programme.fxml", "Rapports.fxml",
                // Coachs : liste + fiche
                "gestion-coachs.fxml", "ajouter-coach.fxml",
                // Comptes utilisateurs : liste + creation
                "gestion-utilisateurs.fxml", "ajouter-utilisateur.fxml",
                // Carte d'adherent (ecran dedie)
                "carte-adherent.fxml");
        List<String> fautes = new ArrayList<>();
        for (String nom : ecrans) {
            Path p = RACINE.resolve("fxml").resolve(nom);
            assertTrue(Files.exists(p), "Fichier introuvable : " + p);
            String contenu = Files.readString(p, StandardCharsets.UTF_8);
            for (String classe : classesDe(contenu)) {
                if (!regleExiste(css, classe)) {
                    fautes.add(nom + " : " + classe);
                }
            }
        }
        assertEquals(List.of(), fautes,
                "Un ecran migre depend encore du pont v1. Migrer la classe vers "
                + "les couches du design system, puis supprimer la regle du pont.");
    }

    /**
     * Section 42 du form system : une seule famille d'icones vectorielles.
     * Un emoji ("🔍 Rechercher", "✎ Modifier") n'a ni la taille, ni la
     * couleur, ni le trait du reste de l'interface, et son rendu depend de
     * la police du poste.
     */
    @Test
    void aucunEmojiDansLesEcrans() throws IOException {
        List<String> fautes = new ArrayList<>();
        try (var flux = Files.list(RACINE.resolve("fxml"))) {
            flux.filter(p -> p.toString().endsWith(".fxml")).sorted().forEach(p -> {
                try {
                    String contenu = Files.readString(p, StandardCharsets.UTF_8);
                    contenu.codePoints()
                            .filter(DesignSystemAuditTest::estPictogramme)
                            .distinct()
                            .forEach(cp -> fautes.add(p.getFileName() + " : U+"
                                    + Integer.toHexString(cp).toUpperCase() + " " + new String(Character.toChars(cp))));
                } catch (IOException e) {
                    throw new IllegalStateException(e);
                }
            });
        }
        assertEquals(List.of(), fautes,
                "Emoji dans un ecran : remplacer par une FontIcon (ikonli), a la taille et "
                + "dans la couleur du texte voisin.");
    }

    /** Emojis (plans supplementaires) et pictogrammes/dingbats (U+2600-27BF). */
    static boolean estPictogramme(int cp) {
        return cp >= 0x1F000 || (cp >= 0x2600 && cp <= 0x27BF);
    }

    /** Chaque couche declaree dans ThemeManager existe dans les ressources. */
    @Test
    void lesCouchesDuThemeExistent() {
        for (String couche : List.of("tokens", "base", "layout", "components", "forms",
                "data", "states", "feedback", "pages")) {
            assertTrue(Files.exists(RACINE.resolve("css").resolve(couche + ".css")),
                    "Couche manquante : " + couche + ".css");
        }
    }

    @Test
    void leThemeSombreConserveLeBleuCommeCouleurPrimaire() throws IOException {
        String contenu = Files.readString(
                RACINE.resolve("css").resolve("tokens-sombre.css"), StandardCharsets.UTF_8);
        assertTrue(contenu.contains("-gy-primaire-500: #2563EB;"));
        assertTrue(contenu.contains("-gy-primaire-600: #2563EB;"));
        assertTrue(contenu.contains("-gy-primaire-700: #3B82F6;"));
    }

    @Test
    void lesEspacesDesRolesPartagentLaMemeStructureVisuelle() throws IOException {
        for (String nom : List.of("dashboard-admin.fxml", "dashboard-receptionniste.fxml",
                "dashboard-coach.fxml", "dashboard-membre.fxml")) {
            String contenu = Files.readString(RACINE.resolve("fxml").resolve(nom), StandardCharsets.UTF_8);
            assertTrue(contenu.contains("<ScrollPane"),
                    nom + " doit pouvoir defiler comme les autres espaces.");
            assertTrue(contenu.contains("fitToWidth=\"true\""),
                    nom + " doit suivre la largeur du contenu disponible.");
            assertTrue(contenu.contains("styleClass=\"coquille-contenu\""),
                    nom + " doit utiliser la meme surface de page.");
            assertTrue(contenu.contains("styleClass=\"carte--accueil\""),
                    nom + " doit utiliser le bandeau d'accueil commun.");
        }
    }

    @Test
    void lesActionsDesEcransProfilEtParametresOntUnGestionnaire() throws IOException {
        for (String nom : List.of("profil.fxml", "parametres-personnels.fxml", "parametres.fxml")) {
            String contenu = Files.readString(RACINE.resolve("fxml").resolve(nom), StandardCharsets.UTF_8);
            Matcher controleur = Pattern.compile("fx:controller=\"([^\"]+)\"").matcher(contenu);
            assertTrue(controleur.find(), nom + " doit declarer son controleur.");

            Class<?> typeControleur;
            try {
                typeControleur = Class.forName(controleur.group(1));
            } catch (ClassNotFoundException e) {
                throw new AssertionError("Controleur introuvable pour " + nom, e);
            }

            Matcher action = Pattern.compile("onAction=\"#([A-Za-z0-9_]+)\"").matcher(contenu);
            while (action.find()) {
                String nomMethode = action.group(1);
                boolean existe = java.util.Arrays.stream(typeControleur.getDeclaredMethods())
                        .anyMatch(methode -> methode.getName().equals(nomMethode));
                assertTrue(existe, nom + " référence une action sans méthode : " + nomMethode);
            }
        }
    }

    @Test
    void lesParametresPersonnelsContiennentUnFormulaireCompletEtDefilant() throws IOException {
        String contenu = Files.readString(
                RACINE.resolve("fxml").resolve("parametres-personnels.fxml"), StandardCharsets.UTF_8);
        assertTrue(contenu.startsWith("<?xml"));
        assertTrue(contenu.contains("<ScrollPane"));
        assertTrue(contenu.contains("styleClass=\"coquille-contenu\""));
        assertTrue(contenu.contains("fx:id=\"champActuel\""));
        assertTrue(contenu.contains("fx:id=\"champNouveau\""));
        assertTrue(contenu.contains("fx:id=\"champConfirmation\""));
        assertTrue(contenu.contains("fx:id=\"choixTheme\""));
        assertTrue(contenu.contains("text=\"Mettre à jour le mot de passe\""));
    }

    @Test
    void aucunFxmlNeChargeLuimemeUneFeuilleDeStyle() throws IOException {
        List<String> fautes = new ArrayList<>();
        try (var flux = Files.list(RACINE.resolve("fxml"))) {
            flux.filter(p -> p.toString().endsWith(".fxml")).sorted().forEach(p -> {
                try {
                    String contenu = Files.readString(p, StandardCharsets.UTF_8);
                    if (contenu.contains("stylesheets=")) {
                        fautes.add(p.getFileName().toString());
                    }
                } catch (IOException e) {
                    throw new IllegalStateException(e);
                }
            });
        }
        assertEquals(List.of(), fautes,
                "Un FXML charge sa propre feuille de style. Le theme se charge "
                + "exclusivement dans ThemeManager.");
    }

    @Test
    void fxmlMembreDeclareTousLesChampsInjectesParLeControleur() throws IOException {
        String contenu = Files.readString(RACINE.resolve("fxml").resolve("dashboard-membre.fxml"),
                StandardCharsets.UTF_8);
        Set<String> identifiants = new LinkedHashSet<>();
        Matcher matcher = Pattern.compile("fx:id=\"([^\"]+)\"").matcher(contenu);
        while (matcher.find()) {
            identifiants.add(matcher.group(1));
        }

        Set<String> champsInjectes = java.util.Arrays.stream(
                        DashboardMembreController.class.getDeclaredFields())
                .filter(champ -> champ.isAnnotationPresent(FXML.class))
                .map(Field::getName)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        Set<String> absents = new LinkedHashSet<>(champsInjectes);
        absents.removeAll(identifiants);

        assertTrue(absents.isEmpty(),
                "dashboard-membre.fxml doit fournir un fx:id pour chaque champ @FXML : " + absents);
    }

    @Test
    void lesEcransAbonnementsRelientChaqueChampAUnFxId() throws IOException {
        verifierCorrespondance("gestion-abonnements.fxml", GestionAbonnementsController.class);
        verifierCorrespondance("ajouter-abonnement.fxml", AjouterAbonnementController.class);
    }

    /**
     * FXMLLoader ne signale pas un fx:id sans champ ni un champ sans fx:id :
     * l'ecran se charge avec des noeuds null et echoue plus tard, a l'usage.
     */
    private void verifierCorrespondance(String fxml, Class<?> controleur) throws IOException {
        String contenu = Files.readString(RACINE.resolve("fxml").resolve(fxml),
                StandardCharsets.UTF_8);

        Set<String> identifiants = new LinkedHashSet<>();
        Matcher matcher = Pattern.compile("fx:id=\"([^\"]+)\"").matcher(contenu);
        while (matcher.find()) {
            identifiants.add(matcher.group(1));
        }

        Set<String> champs = java.util.Arrays.stream(controleur.getDeclaredFields())
                .filter(champ -> champ.isAnnotationPresent(FXML.class))
                .map(Field::getName)
                .collect(Collectors.toCollection(LinkedHashSet::new));

        Set<String> sansChamp = new LinkedHashSet<>(identifiants);
        sansChamp.removeAll(champs);
        assertTrue(sansChamp.isEmpty(),
                fxml + " : fx:id sans champ @FXML correspondant : " + sansChamp);

        Set<String> sansId = new LinkedHashSet<>(champs);
        sansId.removeAll(identifiants);
        assertTrue(sansId.isEmpty(),
                fxml + " : champ @FXML sans fx:id dans le FXML : " + sansId);
    }
}