package com.sallesport.security;

import com.sallesport.exception.AuthorizationException;
import com.sallesport.shared.enums.Role;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MemberIdentityTest {

    @Test
    void accepteSeulementLeNumeroMembreDuRoleMembre() {
        assertEquals("GYM-000123", MemberIdentity.numeroMembre(
                new CurrentUser(8, "MB0123", Role.MEMBRE, "Membre")));
        assertEquals("GYM-000123", MemberIdentity.numeroMembre(
                new CurrentUser(8, "membre123", Role.MEMBRE, "Membre", "GYM-000123")));
    }

    @Test
    void refuseLesIdentitesNonMembreOuNonConformes() {
        assertThrows(AuthorizationException.class, () -> MemberIdentity.numeroMembre(
                new CurrentUser(8, "MB0123", Role.COACH, "Coach")));
        assertThrows(AuthorizationException.class, () -> MemberIdentity.numeroMembre(
                new CurrentUser(8, "ABC", Role.MEMBRE, "Membre")));
        assertThrows(AuthorizationException.class, () -> MemberIdentity.numeroMembre(null));
    }
}
