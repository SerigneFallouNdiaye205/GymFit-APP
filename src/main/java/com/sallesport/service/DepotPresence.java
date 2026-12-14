package com.sallesport.service;

import java.time.LocalDateTime;
import java.util.Optional;

/**
 * Contrat minimal dont dépend {@link PresenceService}. L'implémentation JDBC
 * vit dans {@code PresencePhysiqueDAO} ; les tests peuvent fournir un faux
 * dépôt sans base de données.
 *
 * <p>Les méthodes de lecture et d'écriture ont une valeur par défaut : un faux
 * dépôt de test n'a pas à connaître la configuration, les compteurs ou les
 * notifications pour vérifier les règles de pointage.</p>
 */
public interface DepotPresence {

    /** Données utiles au pointage d'un adhérent. */
    record AdherentQr(
            int id,
            String numeroMembre,
            String nom,
            String prenom,
            String telephone,
            String photo,
            String statutAffiche,
            int joursRestants,
            String formule
    ) {
        public String nomComplet() {
            return ((prenom == null ? "" : prenom) + " " + (nom == null ? "" : nom)).trim();
        }

        public boolean actif() {
            return "ACTIF".equalsIgnoreCase(statutAffiche);
        }
    }

    /** Compteurs affichés en tête de l'écran Présences. */
    record CompteursPresence(int presents, int passages, int refuses, int abonnementsActifs) {
        public static CompteursPresence vides() {
            return new CompteursPresence(0, 0, 0, 0);
        }
    }

    Optional<AdherentQr> trouverParQr(String numeroMembre, String jeton);

    Optional<AdherentQr> trouverParMatricule(String numeroMembre);

    /** Dernière présence enregistrée, toutes sources confondues. */
    LocalDateTime dernierePresence(int membreId);

    void enregistrerScan(int membreId, int utilisateurId, String source);

    /**
     * Pointage accepté avec son résultat et son motif. La surcharge par défaut
     * retombe sur l'écriture minimale : les dépôts de test restent valides.
     */
    default void enregistrerScan(int membreId, int utilisateurId, String source,
                                 String resultat, String motif) {
        enregistrerScan(membreId, utilisateurId, source);
    }

    /**
     * Trace un scan, accepté ou refusé. L'échec de journalisation ne doit pas
     * empêcher le pointage : l'implémentation ne propage pas les erreurs SQL.
     */
    void journaliserScan(String contenu, String statut, String motif,
                         Integer membreId, int utilisateurId);

    /** Fenêtre anti-doublon lue dans la configuration ; 5 minutes par défaut. */
    default int fenetreDoublonMinutes() {
        return 5;
    }

    /** Prévient les administrateurs qu'un pointage vient d'être refusé. */
    default void notifierRefus(String contenu, String motif, Integer membreId, int utilisateurId) {
        // Sans effet par défaut : l'écran et les tests restent utilisables.
    }

    default int compterPresencesDuJour() {
        return 0;
    }

    default int compterPassagesDuJour() {
        return 0;
    }

    default int compterRefusDuJour() {
        return 0;
    }

    default int compterAbonnementsActifs() {
        return 0;
    }

    default CompteursPresence compteurs() {
        return new CompteursPresence(
                compterPresencesDuJour(),
                compterPassagesDuJour(),
                compterRefusDuJour(),
                compterAbonnementsActifs());
    }
}
