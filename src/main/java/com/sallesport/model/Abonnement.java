package com.sallesport.model;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

public class Abonnement {

    public static final String EN_ATTENTE_PAIEMENT = "EN_ATTENTE_PAIEMENT";
    public static final String EN_ATTENTE_ACTIVATION = "EN_ATTENTE_ACTIVATION";

    private int id;
    private int membreId;
    private String nomMembre;
    private String prenomMembre;
    private String type; // JOURNALIER, HEBDOMADAIRE, MENSUEL, TRIMESTRIEL, SEMESTRIEL, ANNUEL
    private double prix;
    private LocalDate dateDebut;
    private LocalDate dateFin;
    private String statut; // ACTIF, EXPIRE, SUSPENDU, EN_ATTENTE_PAIEMENT, EN_ATTENTE_ACTIVATION

    public Abonnement() {
    }

    public Abonnement(int id, int membreId, String type, double prix,
                       LocalDate dateDebut, LocalDate dateFin, String statut) {
        this.id = id;
        this.membreId = membreId;
        this.type = type;
        this.prix = prix;
        this.dateDebut = dateDebut;
        this.dateFin = dateFin;
        this.statut = statut;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public int getMembreId() { return membreId; }
    public void setMembreId(int membreId) { this.membreId = membreId; }
    public String getNomMembre() { return nomMembre; }
    public void setNomMembre(String nomMembre) { this.nomMembre = nomMembre; }

    public String getPrenomMembre() { return prenomMembre; }
    public void setPrenomMembre(String prenomMembre) { this.prenomMembre = prenomMembre; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public double getPrix() { return prix; }
    public void setPrix(double prix) { this.prix = prix; }

    public LocalDate getDateDebut() { return dateDebut; }
    public void setDateDebut(LocalDate dateDebut) { this.dateDebut = dateDebut; }

    public LocalDate getDateFin() { return dateFin; }
    public void setDateFin(LocalDate dateFin) { this.dateFin = dateFin; }

    public String getStatut() { return statut; }
    public void setStatut(String statut) { this.statut = statut; }

    public long getJoursRestants() {
        return getJoursRestants(LocalDate.now());
    }

    public long getJoursRestants(LocalDate reference) {
        if (dateFin == null) {
            return 0;
        }
        return ChronoUnit.DAYS.between(reference, dateFin);
    }

    /** Duree contractuelle en jours, bornes incluses. */
    public long getDureeJours() {
        if (dateDebut == null || dateFin == null) {
            return 0;
        }
        return Math.max(1, ChronoUnit.DAYS.between(dateDebut, dateFin) + 1);
    }

    public boolean estSuspendu() {
        return "SUSPENDU".equalsIgnoreCase(statut);
    }

    public boolean estActif() {
        return estActif(LocalDate.now());
    }

    public boolean estActif(LocalDate reference) {
        return "ACTIF".equalsIgnoreCase(statut)
                && (dateDebut == null || !reference.isBefore(dateDebut))
                && (dateFin == null || !reference.isAfter(dateFin));
    }

    public boolean estExpire() {
        return estExpire(LocalDate.now());
    }

    public boolean estExpire(LocalDate reference) {
        return !"SUSPENDU".equalsIgnoreCase(statut)
                && ("EXPIRE".equalsIgnoreCase(statut)
                || dateFin != null && reference.isAfter(dateFin));
    }

    public boolean estAVenir(LocalDate reference) {
        return "ACTIF".equalsIgnoreCase(statut)
                && dateDebut != null
                && reference.isBefore(dateDebut)
                && (dateFin == null || !reference.isAfter(dateFin));
    }

    public String getStatutEffectif(LocalDate reference) {
        if ("SUSPENDU".equalsIgnoreCase(statut)) {
            return "SUSPENDU";
        }
        if (estExpire(reference)) {
            return "EXPIRE";
        }
        if (estAVenir(reference)) {
            return "A_VENIR";
        }
        return statut;
    }

    public String statutApresReactivation(LocalDate reference) {
        return dateFin != null && dateFin.isBefore(reference) ? "EXPIRE" : "ACTIF";
    }

    /** La date de fin est incluse dans la periode de validite. */
    public static LocalDate dateFinPourDuree(LocalDate debut, int dureeJours) {
        if (debut == null) {
            throw new IllegalArgumentException("La date de debut est obligatoire.");
        }
        if (dureeJours < 1) {
            throw new IllegalArgumentException("La duree doit etre d'au moins un jour.");
        }
        return debut.plusDays(dureeJours - 1L);
    }

    @Override
    public String toString() {
        String membre = (prenomMembre != null ? prenomMembre : "") + " " + (nomMembre != null ? nomMembre : "");
        if (membre.isBlank()) {
            membre = String.valueOf(membreId);
        }
        return "Abonnement #" + id + " - " + membre + " (" + type + ")";
    }
}
