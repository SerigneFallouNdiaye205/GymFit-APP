package com.sallesport.controller;

import com.sallesport.controller.GestionMembresController.Ligne;
import com.sallesport.model.Abonnement;
import com.sallesport.model.Membre;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Le statut affiche depend de l'echeance reelle, pas de la seule fiche membre. */
class StatutAdherentTest {

    @Test
    void abonnementEnCoursEtFicheActiveEstActif() {
        Membre membre = membre("ACTIF");
        assertEquals("ACTIF", GestionMembresController.codeStatut(ligne(membre,abonnement(LocalDate.now().plusDays(5)))));
    }

    @Test
    void abonnementEcheancEstExpire() {
        assertEquals("EXPIRE",
                GestionMembresController.codeStatut(ligne(membre("ACTIF"),abonnement(LocalDate.now().minusDays(1)))));
    }

    @Test
    void absenceDabonnementEstInactif() {
        assertEquals("INACTIF", GestionMembresController.codeStatut(ligne(membre("ACTIF"), null)));
    }

    @Test
    void abonnementActifNonExpireEstActif() {
        assertEquals("ACTIF", GestionMembresController.codeStatut(
                ligne(membre("INACTIF"), abonnement(LocalDate.now().plusDays(10)))));
    }

    private static Membre membre(String statut) {
        Membre membre = new Membre();
        membre.setNumeroMembre("MB0001");
        membre.setStatut(statut);
        return membre;
    }

    private static Abonnement abonnement(LocalDate fin) {
        Abonnement abonnement = new Abonnement();
        abonnement.setDateFin(fin);
        return abonnement;
    }

    private static Ligne ligne(Membre membre, Abonnement abonnement) {
        return new Ligne(membre, abonnement);
    }
}
