package com.sallesport.model;

public abstract class Utilisateur {

    private int id;
    private String username;
    private String statut;

    protected Utilisateur() {
    }

    protected Utilisateur(int id, String username, String statut) {
        this.id = id;
        this.username = username;
        this.statut = statut;
    }

    public abstract String getRole();

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getStatut() {
        return statut;
    }

    public void setStatut(String statut) {
        this.statut = statut;
    }
}
