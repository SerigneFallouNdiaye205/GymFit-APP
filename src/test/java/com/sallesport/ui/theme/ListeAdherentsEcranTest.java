package com.sallesport.ui.theme;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Verrouille la structure de l'ecran "Liste des adherents" exigece par la maquette. */
class ListeAdherentsEcranTest {

    private static final Path FXML = Path.of("src/main/resources/fxml/gestion-membres.fxml");

    @Test
    void troisCartesStatistiquesAvecLesBonsTons() throws IOException {
        String fxml = lire();
        assertTrue(fxml.contains("fx:id=\"kpiTotal\""));
        assertTrue(fxml.contains("fx:id=\"kpiActifs\""));
        assertTrue(fxml.contains("fx:id=\"kpiExpires\""));
        assertTrue(fxml.contains("Total adhérents"));
        assertTrue(fxml.contains("Actifs – abonnement valide"));
        assertTrue(fxml.contains("Expirés – à renouveler"));
        assertTrue(fxml.contains("carte-stat__icone-fond--succes"));
        assertTrue(fxml.contains("carte-stat__icone-fond--alerte"));
    }

    @Test
    void rechercheFiltreEtTroisBoutonsDaction() throws IOException {
        String fxml = lire();
        assertTrue(fxml.contains("Rechercher un adhérent…"));
        assertTrue(fxml.contains("fx:id=\"filtreStatut\""));
        assertTrue(lireController().contains("\"Tous les statuts\""));
        for (String action : new String[] {"#onImprimer", "#onExportPdf", "#onExportExcel"}) {
            assertTrue(fxml.contains("onAction=\"" + action + "\""), "Bouton manquant : " + action);
        }
        assertFalse(fxml.contains("#onEnvoyer"));
    }

    @Test
    void colonnesEtCompteurConformesALaMaquette() throws IOException {
        String fxml = lire();
        for (String id : new String[] {"colPhoto", "colIdentite", "colTelephone",
                "colObjectif", "colStatut", "colActions"}) {
            assertTrue(fxml.contains("fx:id=\"" + id + "\""), "Colonne manquante : " + id);
        }
        assertTrue(fxml.contains("text=\"Affichage de 0 adhérent(s)\""));
        assertTrue(fxml.contains("<BarrePagination fx:id=\"pagination\"/>"));
    }

    private static String lire() throws IOException {
        return Files.readString(FXML);
    }

    private static String lireController() throws IOException {
        return Files.readString(Path.of(
                "src/main/java/com/sallesport/controller/GestionMembresController.java"));
    }
}
