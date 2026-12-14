package com.sallesport.service;

import com.sallesport.exception.ValidationException;
import com.sallesport.model.LigneFacture;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * Calculs monétaires d'une facture.
 *
 * <p>Règle unique : {@code total = sous_total - remise}. Le montant encaissé
 * doit égaler ce total au centime près, sinon la transaction est annulée.</p>
 */
public final class FactureCalculs {

    private static final double TOLERANCE = 0.01d;

    private FactureCalculs() {
    }

    public static double sousTotal(List<LigneFacture> lignes) {
        double somme = 0d;
        if (lignes != null) {
            for (LigneFacture ligne : lignes) {
                somme += ligne.montant();
            }
        }
        return arrondir(somme);
    }

    public static double total(double sousTotal, double remise) {
        return arrondir(sousTotal - remise);
    }

    public static Totaux calculer(List<LigneFacture> lignes, double remise) {
        double sousTotal = sousTotal(lignes);
        return new Totaux(sousTotal, arrondir(remise), total(sousTotal, remise));
    }

    /** Refuse un paiement dont le montant ne correspond pas au total. */
    public static void verifierMontant(double montantPaiement, double totalFacture) {
        if (Math.abs(arrondir(montantPaiement) - arrondir(totalFacture)) > TOLERANCE) {
            throw new ValidationException(
                    "Le montant encaissé ne correspond pas au total de la facture.");
        }
    }

    public static double arrondir(double valeur) {
        return BigDecimal.valueOf(valeur)
                .setScale(2, RoundingMode.HALF_UP)
                .doubleValue();
    }

    public record Totaux(double sousTotal, double remise, double total) {
    }
}
