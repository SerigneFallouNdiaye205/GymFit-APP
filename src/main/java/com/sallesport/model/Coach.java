package com.sallesport.model;

public class Coach extends Utilisateur {

    private String nom;
    private String prenom;
    private String telephone;
    private String email;
    private String specialite;
    private double salaire;
    private String disponibilite; // DISPONIBLE, INDISPONIBLE

    public Coach() {
        super();
    }

    public Coach(int id, String username, String statut,
                 String nom, String prenom, String telephone, String email,
                 String specialite, double salaire, String disponibilite) {
        super(id, username, statut);
        this.nom = nom;
        this.prenom = prenom;
        this.telephone = telephone;
        this.email = email;
        this.specialite = specialite;
        this.salaire = salaire;
        this.disponibilite = disponibilite;
    }

    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }

    public String getPrenom() { return prenom; }
    public void setPrenom(String prenom) { this.prenom = prenom; }

    public String getTelephone() { return telephone; }
    public void setTelephone(String telephone) { this.telephone = telephone; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getSpecialite() { return specialite; }
    public void setSpecialite(String specialite) { this.specialite = specialite; }

    public double getSalaire() { return salaire; }
    public void setSalaire(double salaire) { this.salaire = salaire; }

    public String getDisponibilite() { return disponibilite; }
    public void setDisponibilite(String disponibilite) { this.disponibilite = disponibilite; }

    @Override
    public String getRole() {
        return "COACH";
    }
}
