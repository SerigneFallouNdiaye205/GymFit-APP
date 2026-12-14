package com.sallesport.ui.theme;

import org.junit.jupiter.api.Test;
import org.kordamp.ikonli.fontawesome.FontAwesome;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * Chaque icone citee dans le code ou un FXML doit exister dans le pack
 * Ikonli installe.
 *
 * <p>Une description inconnue ne dégrade pas l'écran : {@code FontIcon} lève
 * une {@code IllegalArgumentException} au constructeur, ce qui peut vider une
 * carte entière. Ce test transforme une erreur d'exécution silencieuse en
 * échec de compilation.</p>
 */
class IconesTest {

    private static final Pattern DESCRIPTION = Pattern.compile("fa-[a-z0-9-]+");

    @Test
    void toutesLesIconesExistentDansLePackInstalle() throws IOException {
        Set<String> descriptions = new LinkedHashSet<>();
        try (Stream<Path> fichiers = Files.walk(Path.of("src/main"))) {
            for (Path fichier : fichiers.filter(IconesTest::source).toList()) {
                Matcher trouveur = DESCRIPTION.matcher(
                        Files.readString(fichier, StandardCharsets.UTF_8));
                while (trouveur.find()) {
                    descriptions.add(trouveur.group());
                }
            }
        }

        assertTrue(descriptions.size() > 20, "le scan doit voir les icones du projet");
        List<String> inconnues = new ArrayList<>();
        for (String description : descriptions) {
            try {
                FontAwesome.valueOf(constante(description));
            } catch (IllegalArgumentException inconnue) {
                inconnues.add(description);
            }
        }
        if (!inconnues.isEmpty()) {
            fail("Icônes absentes du pack FontAwesome 4 : " + inconnues);
        }
    }

    /** {@code fa-calendar-check-o} devient {@code CALENDAR_CHECK_O}. */
    private static String constante(String description) {
        String constante = description.substring("fa-".length())
                .replace('-', '_')
                .toUpperCase(Locale.ROOT);
        return Character.isDigit(constante.charAt(0)) ? "FA_" + constante : constante;
    }

    private static boolean source(Path fichier) {
        String nom = fichier.getFileName().toString();
        return nom.endsWith(".java") || nom.endsWith(".fxml");
    }
}
