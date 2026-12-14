package com.sallesport.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

public class LigneSeance {

    private static final DateTimeFormatter HEURE = DateTimeFormatter.ofPattern("HH:mm");

    private final int id;
    private final int coachId;
    private final String nom;
    private final String type;
    private final String niveau;
    private final String nomCoach;
    private final LocalDate dateSeance;
    private final LocalTime heureDebut;
    private final LocalTime heureFin;
    private final String salle;
    private final int capacite;
    private final int inscrits;
    private final int enAttente;
    private final boolean annulee;

    public LigneSeance(int id, int coachId, String nom, String type, String niveau, String nomCoach,
                       LocalDate dateSeance, LocalTime heureDebut, LocalTime heureFin, String salle,
                       int capacite, int inscrits, int enAttente, boolean annulee) {
        this.id = id;
        this.coachId = coachId;
        this.nom = nom;
        this.type = type;
        this.niveau = niveau;
        this.nomCoach = nomCoach;
        this.dateSeance = dateSeance;
        this.heureDebut = heureDebut;
        this.heureFin = heureFin;
        this.salle = salle;
        this.capacite = capacite;
        this.inscrits = inscrits;
        this.enAttente = enAttente;
        this.annulee = annulee;
    }

    public int getId() { return id; }
    public int getCoachId() { return coachId; }
    public String getNom() { return nom; }
    public String getType() { return type; }
    public String getNiveau() { return niveau; }
    public String getNomCoach() { return nomCoach; }
    public LocalDate getDateSeance() { return dateSeance; }
    public LocalTime getHeureDebut() { return heureDebut; }
    public LocalTime getHeureFin() { return heureFin; }
    public String getSalle() { return salle; }
    public int getCapacite() { return capacite; }
    public int getInscrits() { return inscrits; }
    public int getEnAttente() { return enAttente; }
    public boolean isAnnulee() { return annulee; }

    public String getHoraire() {
        return heureDebut.format(HEURE) + " – " + heureFin.format(HEURE);
    }

    public String getPlaces() {
        return inscrits + "/" + capacite;
    }

    public int getPlacesLibres() {
        return Math.max(0, capacite - inscrits);
    }

    /** Statut calculé à l'affichage : annulée, terminée, en cours, complète ou à venir. */
    public String getStatut() {
        if (annulee) {
            return "Annulée";
        }
        LocalDateTime maintenant = LocalDateTime.now();
        if (maintenant.isAfter(LocalDateTime.of(dateSeance, heureFin))) {
            return "Terminée";
        }
        if (!maintenant.isBefore(LocalDateTime.of(dateSeance, heureDebut))) {
            return "En cours";
        }
        if (inscrits >= capacite) {
            return "Complète";
        }
        return "À venir";
    }
}

