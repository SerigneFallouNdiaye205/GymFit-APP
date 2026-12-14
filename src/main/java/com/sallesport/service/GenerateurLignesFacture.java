package com.sallesport.service;

import com.sallesport.model.LigneFacture;
import com.sallesport.ui.format.Formats;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Construction des lignes d'une facture à partir des données métier.
 * Classe pure (aucun accès base) : elle est directement testable en JUnit.
 *
 * <p>La facture reflète le montant réellement encaissé : une seule ligne
 * d'abonnement, dont le détail est la période couverte. Aucun frais
 * d'inscription n'est ajouté automatiquement.</p>
 */
public final class GenerateurLignesFacture {

    private GenerateurLignesFacture() {
    }

    /**
     * Ligne unique d'abonnement au montant payé.
     *
     * <p>Exemple : désignation « Abonnement mensuel », détail
     * « Du 27/11/2026 au 26/12/2026 ».</p>
     */
    public static List<LigneFacture> pourAbonnement(String typeFormule,
                                                    LocalDate dateDebut,
                                                    LocalDate dateFin,
                                                    double montantPaye) {
        String type = typeFormule == null || typeFormule.isBlank()
                ? ""
                : typeFormule.trim().toLowerCase(Locale.FRENCH).replace('_', ' ');
        String designation = type.isEmpty() ? "Abonnement" : "Abonnement " + type;
        return new ArrayList<>(List.of(LigneFacture.nouvelle(
                designation,
                periode(dateDebut, dateFin),
                1,
                montantPaye)));
    }

    /** Reprend les lignes d'une facture d'origine en montants négatifs. */
    public static List<LigneFacture> pourAvoir(List<LigneFacture> lignesOrigine) {
        List<LigneFacture> lignes = new ArrayList<>();
        if (lignesOrigine != null) {
            for (LigneFacture ligne : lignesOrigine) {
                lignes.add(ligne.enNegatif());
            }
        }
        return lignes;
    }

    private static String periode(LocalDate debut, LocalDate fin) {
        if (debut == null && fin == null) {
            return null;
        }
        return "Du " + Formats.dateCourte(debut) + " au " + Formats.dateCourte(fin);
    }
}
