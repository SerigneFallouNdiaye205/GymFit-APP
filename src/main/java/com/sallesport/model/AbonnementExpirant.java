package com.sallesport.model;

import java.time.LocalDate;

public class AbonnementExpirant {

    private String numeroMembre;
    private String nom;
    private String prenom;
    private String type;
    private LocalDate dateFin;
    private int joursRestants;

    public AbonnementExpirant() {
    }

    public AbonnementExpirant(String numeroMembre, String nom, String prenom,
                               String type, LocalDate dateFin, int joursRestants) {
        this.numeroMembre = numeroMembre;
        this.nom = nom;
        this.prenom = prenom;
        this.type = type;
        this.dateFin = dateFin;
        this.joursRestants = joursRestants;
    }

    public String getNumeroMembre() { return numeroMembre; }
    public void setNumeroMembre(String numeroMembre) { this.numeroMembre = numeroMembre; }

    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }

    public String getPrenom() { return prenom; }
    public void setPrenom(String prenom) { this.prenom = prenom; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public LocalDate getDateFin() { return dateFin; }
    public void setDateFin(LocalDate dateFin) { this.dateFin = dateFin; }

    public int getJoursRestants() { return joursRestants; }
    public void setJoursRestants(int joursRestants) { this.joursRestants = joursRestants; }
}
