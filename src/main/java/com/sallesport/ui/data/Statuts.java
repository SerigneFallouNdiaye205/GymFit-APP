package com.sallesport.ui.data;

import java.util.Locale;

public final class Statuts {

    public enum Ton {
        SUCCES("badge--succes"), ALERTE("badge--alerte"), ERREUR("badge--erreur"),
        INFO("badge--info"), NEUTRE("badge--neutre");

        final String classe;

        Ton(String classe) {
            this.classe = classe;
        }
    }

    public record Rendu(String libelle, Ton ton) {
    }

    private Statuts() {
    }

    public static Rendu rendu(String code) {
        if (code == null || code.isBlank()) {
            return new Rendu("Inconnu", Ton.NEUTRE);
        }
        return switch (code.trim().toUpperCase(Locale.ROOT)) {
            case "ACTIF", "ACTIVE" -> new Rendu("Actif", Ton.SUCCES);
            case "INACTIF", "INACTIVE" -> new Rendu("Inactif", Ton.NEUTRE);
            case "EXPIRE", "EXPIRED" -> new Rendu("Expiré", Ton.ERREUR);
            case "SUSPENDU", "SUSPENDED" -> new Rendu("Suspendu", Ton.ALERTE);
            case "EN_ATTENTE", "PENDING" -> new Rendu("En attente", Ton.ALERTE);
            case "EN_ATTENTE_PAIEMENT" -> new Rendu("En attente de paiement", Ton.ALERTE);
            case "EN_ATTENTE_ACTIVATION" -> new Rendu("À activer", Ton.ALERTE);
            case "INITIATED" -> new Rendu("Initialisé", Ton.INFO);
            case "EXPIRE_BIENTOT" -> new Rendu("Expire bientôt", Ton.ALERTE);
            case "A_VENIR" -> new Rendu("À venir", Ton.INFO);
            case "VALIDE", "PAYE" -> new Rendu("Validé", Ton.SUCCES);
            case "SUCCESS" -> new Rendu("Réussi", Ton.SUCCES);
            case "ANNULE", "ANNULEE", "CANCELLED" -> new Rendu("Annulé", Ton.NEUTRE);
            case "REFUNDED" -> new Rendu("Remboursé", Ton.INFO);
            case "CONFIRMEE", "CONFIRME" -> new Rendu("Confirmé", Ton.SUCCES);
            case "REFUSEE" -> new Rendu("Refusée", Ton.ERREUR);
            case "ECHOUE", "REFUSE", "FAILED" -> new Rendu("Échoué", Ton.ERREUR);
            case "PLANNED", "SCHEDULED" -> new Rendu("Prévue", Ton.INFO);
            case "IN_PROGRESS" -> new Rendu("En cours", Ton.INFO);
            case "COMPLETED" -> new Rendu("Terminée", Ton.SUCCES);
            case "MISSED" -> new Rendu("Manquée", Ton.ERREUR);
            case "PARTIAL" -> new Rendu("Partielle", Ton.ALERTE);
            case "PAUSED" -> new Rendu("En pause", Ton.ALERTE);
            case "ACHIEVED" -> new Rendu("Atteint", Ton.SUCCES);
            case "ARCHIVE" -> new Rendu("Archivé", Ton.NEUTRE);
            // Disponibilite d'un coach : l'etat normal est calme et vert,
            // l'indisponibilite reste neutre (c'est une situation provisoire).
            case "DISPONIBLE" -> new Rendu("Disponible", Ton.SUCCES);
            case "INDISPONIBLE" -> new Rendu("Indisponible", Ton.NEUTRE);
            default -> {
                String brut = code.trim().replace('_', ' ').toLowerCase(Locale.ROOT);
                yield new Rendu(Character.toUpperCase(brut.charAt(0)) + brut.substring(1), Ton.NEUTRE);
            }
        };
    }
}
