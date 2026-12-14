package com.sallesport.service;

import com.sallesport.model.Abonnement;

import java.time.LocalDate;
import java.util.Collection;

/**
 * Règles métier centralisées pour le statut d'un adhérent/abonnement.
 * <p>
 * Un seul endroit pour éviter les incohérences entre les écrans (liste adhérents,
 * liste abonnements, carte, etc.).
 */
public final class StatutAdherentService {

    public static final String ACTIF = "ACTIF";
    public static final String EXPIRE = "EXPIRE";
    public static final String INACTIF = "INACTIF";

    private StatutAdherentService() {
    }

    /**
     * Statut affiché dans la liste des adhérents.
     * Actif = abonnement non expiré et statut ACTIF/null.
     * Expiré = dernier abonnement expiré.
     * Inactif = aucun abonnement exploitable.
     */
    public static String codeStatut(Abonnement dernierAbonnement) {
        return codeStatut(dernierAbonnement, LocalDate.now());
    }

    static String codeStatut(Abonnement dernierAbonnement, LocalDate aujourdHui) {
        boolean abonnementActif = dernierAbonnement != null
                && dernierAbonnement.getDateFin() != null
                && !dernierAbonnement.getDateFin().isBefore(aujourdHui)
                && (dernierAbonnement.getStatut() == null
                        || "ACTIF".equalsIgnoreCase(dernierAbonnement.getStatut()));
        if (abonnementActif) {
            return ACTIF;
        }
        boolean dernierExpire = dernierAbonnement != null
                && dernierAbonnement.getDateFin() != null
                && dernierAbonnement.getDateFin().isBefore(aujourdHui);
        if (dernierExpire) {
            return EXPIRE;
        }
        return INACTIF;
    }

    /**
     * Indique si un abonnement expiré a été remplacé par un contrat plus récent
     * pour le même adhérent.
     */
    public static boolean estRenouvele(Abonnement courant, Collection<Abonnement> abonnementsDuMembre) {
        if (courant == null || courant.getMembreId() <= 0 || courant.getDateFin() == null) {
            return false;
        }
        for (Abonnement autre : abonnementsDuMembre) {
            if (autre == null || autre.getId() == courant.getId()) {
                continue;
            }
            if (autre.getMembreId() != courant.getMembreId()) {
                continue;
            }
            if (autre.getDateFin() != null && autre.getDateFin().isAfter(courant.getDateFin())) {
                return true;
            }
        }
        return false;
    }
}
