package com.sallesport.shared.enums;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Tests de conversion du code de rôle stocké en base.
 *
 * <p>La base contient historiquement la valeur {@code ADMINISTRATEUR} alors que
 * la spécification nomme le rôle {@code ADMIN}. Ces deux écritures doivent
 * désigner le même rôle, faute de quoi un administrateur se voit refuser l'accès
 * ou, pire, est traité comme un rôle inconnu.</p>
 */
class RoleTest {

    @Test
    @DisplayName("Chaque code stocké en base désigne le bon rôle")
    void chaqueCodeStockeEnBaseDesigneLeBonRole() {
        assertEquals(Role.ADMINISTRATEUR, Role.depuisCode("ADMINISTRATEUR"));
        assertEquals(Role.RECEPTIONNISTE, Role.depuisCode("RECEPTIONNISTE"));
        assertEquals(Role.COACH, Role.depuisCode("COACH"));
        assertEquals(Role.MEMBRE, Role.depuisCode("MEMBRE"));
    }

    @Test
    @DisplayName("Le code court ADMIN désigne l'administrateur")
    void leCodeCourtAdminDesigneLAdministrateur() {
        assertEquals(Role.ADMINISTRATEUR, Role.depuisCode("ADMIN"));
    }

    @Test
    @DisplayName("La casse et les espaces ne changent pas le rôle trouvé")
    void laCasseEtLesEspacesNeChangentPasLeRoleTrouve() {
        assertEquals(Role.COACH, Role.depuisCode("coach"));
        assertEquals(Role.COACH, Role.depuisCode("  Coach  "));
    }

    @Test
    @DisplayName("Un code inconnu ne correspond à aucun rôle")
    void unCodeInconnuNeCorrespondAAucunRole() {
        // Préférable à une valeur par défaut : un rôle inventé ne doit pas
        // se voir accorder les droits du premier rôle de la liste.
        assertNull(Role.depuisCode("SUPER_ADMIN"));
        assertNull(Role.depuisCode(""));
        assertNull(Role.depuisCode(null));
    }

    @Test
    @DisplayName("La liste des rôles est fermée à quatre")
    void laListeDesRolesEstFermeeAQuatre() {
        assertEquals(4, Role.values().length);
    }
}
