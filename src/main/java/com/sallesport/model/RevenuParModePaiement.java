package com.sallesport.model;

import java.math.BigDecimal;

public class RevenuParModePaiement {

    private String modePaiement;
    private int nombrePaiements;
    private BigDecimal totalMontant;

    public RevenuParModePaiement() {
    }

    public RevenuParModePaiement(String modePaiement, int nombrePaiements, BigDecimal totalMontant) {
        this.modePaiement = modePaiement;
        this.nombrePaiements = nombrePaiements;
        this.totalMontant = totalMontant;
    }

    public String getModePaiement() { return modePaiement; }
    public void setModePaiement(String modePaiement) { this.modePaiement = modePaiement; }

    public int getNombrePaiements() { return nombrePaiements; }
    public void setNombrePaiements(int nombrePaiements) { this.nombrePaiements = nombrePaiements; }

    public BigDecimal getTotalMontant() { return totalMontant; }
    public void setTotalMontant(BigDecimal totalMontant) { this.totalMontant = totalMontant; }
}
