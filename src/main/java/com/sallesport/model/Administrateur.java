package com.sallesport.model;


public class Administrateur extends Utilisateur {

    public Administrateur() {
        super();
    }

    public Administrateur(int id, String username, String statut) {
        super(id, username, statut);
    }

    @Override
    public String getRole() {
        return "ADMINISTRATEUR";
    }
}
