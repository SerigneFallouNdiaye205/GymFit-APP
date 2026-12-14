package com.sallesport.model;

import java.time.LocalDate;

/** Entité facture telle qu'elle est stockée dans {@code factures_paiement}. */
public final class FacturePaiement {

    private int id;
    private String numeroFacture;
    private LocalDate dateEmission;
    private TypeFacture typeFacture;
    private StatutFacture statut;
    private double montantTotal;
    private double sousTotal;
    private double remise;
    private int paiementId;
    private Integer factureOrigineId;
    private String cheminPdf;

    public FacturePaiement() {
    }

    public FacturePaiement(String numeroFacture, LocalDate dateEmission, TypeFacture typeFacture,
                           StatutFacture statut, double montantTotal, double sousTotal,
                           double remise, int paiementId, Integer factureOrigineId) {
        this.numeroFacture = numeroFacture;
        this.dateEmission = dateEmission;
        this.typeFacture = typeFacture;
        this.statut = statut;
        this.montantTotal = montantTotal;
        this.sousTotal = sousTotal;
        this.remise = remise;
        this.paiementId = paiementId;
        this.factureOrigineId = factureOrigineId;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getNumeroFacture() {
        return numeroFacture;
    }

    public void setNumeroFacture(String numeroFacture) {
        this.numeroFacture = numeroFacture;
    }

    public LocalDate getDateEmission() {
        return dateEmission;
    }

    public void setDateEmission(LocalDate dateEmission) {
        this.dateEmission = dateEmission;
    }

    public TypeFacture getTypeFacture() {
        return typeFacture;
    }

    public void setTypeFacture(TypeFacture typeFacture) {
        this.typeFacture = typeFacture;
    }

    public StatutFacture getStatut() {
        return statut;
    }

    public void setStatut(StatutFacture statut) {
        this.statut = statut;
    }

    public double getMontantTotal() {
        return montantTotal;
    }

    public void setMontantTotal(double montantTotal) {
        this.montantTotal = montantTotal;
    }

    public double getSousTotal() {
        return sousTotal;
    }

    public void setSousTotal(double sousTotal) {
        this.sousTotal = sousTotal;
    }

    public double getRemise() {
        return remise;
    }

    public void setRemise(double remise) {
        this.remise = remise;
    }

    public int getPaiementId() {
        return paiementId;
    }

    public void setPaiementId(int paiementId) {
        this.paiementId = paiementId;
    }

    public Integer getFactureOrigineId() {
        return factureOrigineId;
    }

    public void setFactureOrigineId(Integer factureOrigineId) {
        this.factureOrigineId = factureOrigineId;
    }

    public String getCheminPdf() {
        return cheminPdf;
    }

    public void setCheminPdf(String cheminPdf) {
        this.cheminPdf = cheminPdf;
    }
}
