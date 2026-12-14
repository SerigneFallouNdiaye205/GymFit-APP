package com.sallesport.model;

import java.time.LocalDateTime;

public class Paiement {

    private int id;
    private int membreId;
    private String nomMembre;
    private String prenomMembre;
    private int abonnementId;
    private double montant;
    private LocalDateTime datePaiement;
    private String modePaiement; // ESPECES, WAVE, ORANGE_MONEY, CARTE_BANCAIRE
    private String statut; // EN_ATTENTE, PAYE, ANNULE, ECHEC, EXPIRE (VALIDE legacy accepté)
    private String reference;
    private String tokenPaydunya;
    private String urlPaydunya;

    public Paiement() {
    }

    public Paiement(int id, int membreId, int abonnementId, double montant,
                     LocalDateTime datePaiement, String modePaiement, String statut, String reference) {
        this.id = id;
        this.membreId = membreId;

        this.abonnementId = abonnementId;
        this.montant = montant;
        this.datePaiement = datePaiement;
        this.modePaiement = modePaiement;
        this.statut = statut;
        this.reference = reference;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public int getMembreId() { return membreId; }
    public void setMembreId(int membreId) { this.membreId = membreId; }

    public String getNomMembre() { return nomMembre; }
    public void setNomMembre(String nomMembre) { this.nomMembre = nomMembre; }

    public String getPrenomMembre() { return prenomMembre; }
    public void setPrenomMembre(String prenomMembre) { this.prenomMembre = prenomMembre; }

    public int getAbonnementId() { return abonnementId; }
    public void setAbonnementId(int abonnementId) { this.abonnementId = abonnementId; }

    public double getMontant() { return montant; }
    public void setMontant(double montant) { this.montant = montant; }

    public LocalDateTime getDatePaiement() { return datePaiement; }
    public void setDatePaiement(LocalDateTime datePaiement) { this.datePaiement = datePaiement; }

    public String getModePaiement() { return modePaiement; }
    public void setModePaiement(String modePaiement) { this.modePaiement = modePaiement; }

    public String getStatut() { return statut; }
    public void setStatut(String statut) { this.statut = statut; }

    public String getReference() { return reference; }
    public void setReference(String reference) { this.reference = reference; }

    public String getTokenPaydunya() { return tokenPaydunya; }
    public void setTokenPaydunya(String tokenPaydunya) { this.tokenPaydunya = tokenPaydunya; }

    public String getUrlPaydunya() { return urlPaydunya; }
    public void setUrlPaydunya(String urlPaydunya) { this.urlPaydunya = urlPaydunya; }

    @Override
    public String toString() {
        String membre = (prenomMembre != null ? prenomMembre : "") + " " + (nomMembre != null ? nomMembre : "");
        if (membre.isBlank()) {
            membre = String.valueOf(membreId);
        }
        return "Paiement #" + id + " - " + membre + " (" + montant + ")";
    }
}
