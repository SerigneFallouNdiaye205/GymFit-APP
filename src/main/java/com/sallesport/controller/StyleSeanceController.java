package com.sallesport.controller;

import java.util.List;

final class StylesSeance {

    static final List<String> TYPES =
            List.of("Fitness", "Cardio", "Musculation", "Yoga", "Pilates", "Danse", "Boxe", "CrossFit");
    static final List<String> NIVEAUX = List.of("Tous niveaux", "Débutant", "Intermédiaire", "Avancé");

    private StylesSeance() {
    }

    static String couleurType(String type) {
        return switch (type == null ? "" : type) {
            case "Yoga" -> "#8b5cf6";
            case "Cardio" -> "#ef4444";
            case "Musculation" -> "#f59e0b";
            case "Fitness" -> "#3b82f6";
            case "Pilates" -> "#14b8a6";
            case "Danse" -> "#ec4899";
            case "Boxe" -> "#dc2626";
            case "CrossFit" -> "#f97316";
            default -> "#6b7280";
        };
    }

    static String couleurStatut(String statut) {
        return switch (statut == null ? "" : statut) {
            case "En cours" -> "#16a34a";
            case "Complète" -> "#d97706";
            case "Terminée" -> "#6b7280";
            case "Annulée" -> "#dc2626";
            default -> "#2563eb";
        };
    }
}
