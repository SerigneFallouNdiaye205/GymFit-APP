package com.sallesport.model;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

public class Seance {

    private static final DateTimeFormatter FORMAT_HEURE = DateTimeFormatter.ofPattern("HH:mm");

    private int id;
    private int coachId;
    private String nom;
    private String type;
    private String niveau;
    private String nomCoach;
    private String prenomCoach;
    private LocalDate dateSeance;
    private LocalTime heureDebut;
    private LocalTime heureFin;
    private String salle;
    private int capacite;
    private int inscrits;
    private int enAttente;
    private boolean annulee;

    public Seance() {
    }

    public Seance(int id, int coachId, String nom, LocalDate dateSeance,
                  LocalTime heureDebut, LocalTime heureFin, String salle, int capacite) {
        this.id = id;
        this.coachId = coachId;
        this.nom = nom;
        this.dateSeance = dateSeance;
        this.heureDebut = heureDebut;
        this.heureFin = heureFin;
        this.salle = salle;
        this.capacite = capacite;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public int getCoachId() { return coachId; }
    public void setCoachId(int coachId) { this.coachId = coachId; }

    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public String getNiveau() { return niveau; }
    public void setNiveau(String niveau) { this.niveau = niveau; }

    public String getNomCoach() { return nomCoach; }
    public void setNomCoach(String nomCoach) { this.nomCoach = nomCoach; }

    public String getPrenomCoach() { return prenomCoach; }
    public void setPrenomCoach(String prenomCoach) { this.prenomCoach = prenomCoach; } 

    public LocalDate getDateSeance() { return dateSeance; }
    public void setDateSeance(LocalDate dateSeance) { this.dateSeance = dateSeance; }

    public LocalTime getHeureDebut() { return heureDebut; }
    public void setHeureDebut(LocalTime heureDebut) { this.heureDebut = heureDebut; }

    public LocalTime getHeureFin() { return heureFin; }
    public void setHeureFin(LocalTime heureFin) { this.heureFin = heureFin; }

    public String getHoraire() {
        if (heureDebut == null || heureFin == null) {
            return "Horaire à confirmer";
        }
        return heureDebut.format(FORMAT_HEURE) + " – " + heureFin.format(FORMAT_HEURE);
    }

    public String getSalle() { return salle; }
    public void setSalle(String salle) { this.salle = salle; }

    public int getCapacite() { return capacite; }
    public void setCapacite(int capacite) { this.capacite = capacite; }

    public int getInscrits() { return inscrits; }
    public void setInscrits(int inscrits) { this.inscrits = inscrits; }

    public int getEnAttente() { return enAttente; }
    public void setEnAttente(int enAttente) { this.enAttente = enAttente; }

    public boolean isAnnulee() { return annulee; }
    public void setAnnulee(boolean annulee) { this.annulee = annulee; }
}
