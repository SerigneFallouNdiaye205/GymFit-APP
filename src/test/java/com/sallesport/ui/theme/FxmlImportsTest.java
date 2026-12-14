package com.sallesport.ui.theme;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

/**
 * Garde-fou sur les imports FXML.
 *
 * <p>FXMLLoader resout les balises avec les imports explicites du fichier.
 * Une balise utilise sans import leve « X is not a valid type » a l'execution,
 * alors que les tests unitaires classiques passent. Deux cas reels sont deja
 * survenus : {@code ImageView} dans le tableau de bord membre (carte
 * d'adherent) et {@code TextField} dans le tableau de bord receptionniste
 * (pointage des presences).</p>
 *
 * <p>Ce test REFUSE toute balise JavaFX dont la classe n'est pas importee.
 * Il couvre les futurs ecrans, pas seulement les deux deja corriges.</p>
 */
class FxmlImportsTest {

    private static final Path DOSSIER =
            Path.of("src", "main", "resources", "fxml");

    private static final Pattern IMPORT =
            Pattern.compile("<\\?import\\s+([\\w.]+)\\s*\\?>");

    private static final Pattern BALISE =
            Pattern.compile("<([A-Z][A-Za-z0-9_]*)(?=[\\s/>])");

    @Test
    void touteBaliseFxmlPossedeUnImport() throws IOException {
        List<String> fautes = new ArrayList<>();

        try (Stream<Path> fichiers = Files.list(DOSSIER)) {
            for (Path fichier : fichiers
                    .filter(p -> p.toString().endsWith(".fxml"))
                    .sorted()
                    .toList()) {

                String contenu = Files.readString(fichier, StandardCharsets.UTF_8);
                Set<String> classesImportees = new HashSet<>();

                Matcher importateur = IMPORT.matcher(contenu);
                while (importateur.find()) {
                    String fqn = importateur.group(1);
                    if (fqn.endsWith(".*")) {
                        classesImportees.add("*");
                    } else {
                        classesImportees.add(
                                fqn.substring(fqn.lastIndexOf('.') + 1));
                    }
                }

                Matcher balises = BALISE.matcher(contenu);
                while (balises.find()) {
                    String nom = balises.group(1);
                    if (!classesImportees.contains("*")
                            && !classesImportees.contains(nom)) {
                        fautes.add(fichier.getFileName() + " : <" + nom + ">");
                    }
                }
            }
        }

        assertTrue(fautes.isEmpty(),
                "Balises FXML sans import (FXMLLoader les refuserait) : " + fautes);
    }
}
