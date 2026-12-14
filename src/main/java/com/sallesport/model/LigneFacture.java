package com.sallesport.model;

import java.util.Objects;

/**
 * Ligne d'une facture. Le montant d'une ligne est
 * {@code quantite * prixUnitaire}. Pour un avoir, le prix unitaire est
 * négatif afin que le total soit lui aussi négatif.
 */
public final class LigneFacture {

    private final int id;
    private final int factureId;
    private final String designation;
    private final String detail;
    private final int quantite;
    private final double prixUnitaire;

    public LigneFacture(int id, int factureId, String designation, String detail,
                        int quantite, double prixUnitaire) {
        this.id = id;
        this.factureId = factureId;
        this.designation = Objects.requireNonNull(designation, "designation");
        this.detail = detail;
        this.quantite = quantite;
        this.prixUnitaire = prixUnitaire;
    }

    /** Ligne neuve, pas encore enregistrée. */
    public static LigneFacture nouvelle(String designation, String detail,
                                        int quantite, double prixUnitaire) {
        return new LigneFacture(0, 0, designation, detail, quantite, prixUnitaire);
    }

    public int getId() {
        return id;
    }

    public int getFactureId() {
        return factureId;
    }

    public String getDesignation() {
        return designation;
    }

    public String getDetail() {
        return detail;
    }

    public boolean aUnDetail() {
        return detail != null && !detail.isBlank();
    }

    public int getQuantite() {
        return quantite;
    }

    public double getPrixUnitaire() {
        return prixUnitaire;
    }

    public double montant() {
        return quantite * prixUnitaire;
    }

    /** Retourne la même ligne avec un prix unitaire inversé (avoir). */
    public LigneFacture enNegatif() {
        return new LigneFacture(id, factureId, designation, detail, quantite, -prixUnitaire);
    }
}
