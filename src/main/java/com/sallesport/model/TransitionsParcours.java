package com.sallesport.model;

import com.sallesport.exception.ConflictException;
import com.sallesport.shared.enums.StatutEntrainement;
import com.sallesport.shared.enums.StatutObjectif;
import com.sallesport.shared.enums.StatutProgramme;

public final class TransitionsParcours {

    private TransitionsParcours() {
    }

    public static void exiger(StatutProgramme actuel, StatutProgramme suivant) {
        if (actuel == null || suivant == null
                || !(actuel == StatutProgramme.DRAFT
                && (suivant == StatutProgramme.PUBLISHED || suivant == StatutProgramme.ARCHIVED)
                || actuel == StatutProgramme.PUBLISHED && suivant == StatutProgramme.ARCHIVED)) {
            throw new ConflictException("Transition de programme interdite.");
        }
    }

    public static void exiger(StatutEntrainement actuel, StatutEntrainement suivant) {
        if (actuel != StatutEntrainement.IN_PROGRESS
                || suivant == null
                || !(suivant == StatutEntrainement.COMPLETED || suivant == StatutEntrainement.CANCELLED)) {
            throw new ConflictException("Transition d'entrainement interdite.");
        }
    }

    public static void exiger(StatutObjectif actuel, StatutObjectif suivant) {
        boolean autorisee = actuel == StatutObjectif.ACTIVE
                && (suivant == StatutObjectif.PAUSED || suivant == StatutObjectif.ACHIEVED
                || suivant == StatutObjectif.CANCELLED)
                || actuel == StatutObjectif.PAUSED
                && (suivant == StatutObjectif.ACTIVE || suivant == StatutObjectif.CANCELLED);
        if (!autorisee) {
            throw new ConflictException("Transition d'objectif interdite.");
        }
    }
}
