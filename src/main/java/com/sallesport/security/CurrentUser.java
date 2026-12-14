package com.sallesport.security;

import com.sallesport.shared.enums.Role;

public record CurrentUser(
        int id,
        String username,
        Role role,
        String nomAffiche,
        String numeroMembre,
        boolean changementMotDePasseRequis
) {

    public CurrentUser(int id, String username, Role role, String nomAffiche, String numeroMembre) {
        this(id, username, role, nomAffiche, numeroMembre, false);
    }

    public CurrentUser(int id, String username, Role role, String nomAffiche) {
        this(id, username, role, nomAffiche, null, false);
    }
}
