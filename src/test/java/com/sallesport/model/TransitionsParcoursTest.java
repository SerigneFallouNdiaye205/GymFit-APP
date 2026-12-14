package com.sallesport.model;

import com.sallesport.exception.ConflictException;
import com.sallesport.shared.enums.StatutEntrainement;
import com.sallesport.shared.enums.StatutObjectif;
import com.sallesport.shared.enums.StatutProgramme;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TransitionsParcoursTest {

    @Test
    void programmePublieUneNouvellePrescriptionPuisPeutEtreArchive() {
        assertDoesNotThrow(() -> TransitionsParcours.exiger(
                StatutProgramme.DRAFT, StatutProgramme.PUBLISHED));
        assertDoesNotThrow(() -> TransitionsParcours.exiger(
                StatutProgramme.PUBLISHED, StatutProgramme.ARCHIVED));
        assertThrows(ConflictException.class, () -> TransitionsParcours.exiger(
                StatutProgramme.ARCHIVED, StatutProgramme.PUBLISHED));
    }

    @Test
    void entrainementTermineNePeutPasEtreReouvert() {
        assertDoesNotThrow(() -> TransitionsParcours.exiger(
                StatutEntrainement.IN_PROGRESS, StatutEntrainement.COMPLETED));
        assertThrows(ConflictException.class, () -> TransitionsParcours.exiger(
                StatutEntrainement.COMPLETED, StatutEntrainement.IN_PROGRESS));
    }

    @Test
    void objectifActifPeutEtreMisEnPauseEtReprisMaisPasRouvreDepuisTermine() {
        assertDoesNotThrow(() -> TransitionsParcours.exiger(
                StatutObjectif.ACTIVE, StatutObjectif.PAUSED));
        assertDoesNotThrow(() -> TransitionsParcours.exiger(
                StatutObjectif.PAUSED, StatutObjectif.ACTIVE));
        assertThrows(ConflictException.class, () -> TransitionsParcours.exiger(
                StatutObjectif.ACHIEVED, StatutObjectif.ACTIVE));
    }
}
