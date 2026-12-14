package com.sallesport.model;

public class Receptionniste extends Utilisateur {

    public Receptionniste() {
        super();
    }

    public Receptionniste(int id, String username, String statut) {
        super(id, username, statut);
    }

    @Override
    public String getRole() {
        return "RECEPTIONNISTE";
    }
}
