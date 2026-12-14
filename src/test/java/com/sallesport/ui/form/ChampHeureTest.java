package com.sallesport.ui.form;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.time.LocalTime;
import java.util.List;

import org.junit.jupiter.api.Test;

/** Saisie d'heure toleree : on ne punit pas qui tape "18h30". */
class ChampHeureTest {

    @Test
    void litLesFormesUsuelles() {
        assertEquals(LocalTime.of(18, 30), SaisieHeure.lire("18:30"));
        assertEquals(LocalTime.of(18, 30), SaisieHeure.lire("18h30"));
        assertEquals(LocalTime.of(18, 30), SaisieHeure.lire("1830"));
        assertEquals(LocalTime.of(9, 30), SaisieHeure.lire("930"));
        assertEquals(LocalTime.of(18, 0), SaisieHeure.lire("18h"));
        assertEquals(LocalTime.of(7, 5), SaisieHeure.lire(" 7:05 "));
    }

    @Test
    void refuseLesHeuresImpossibles() {
        assertNull(SaisieHeure.lire("25:00"));
        assertNull(SaisieHeure.lire("18:75"));
        assertNull(SaisieHeure.lire("midi"));
        assertNull(SaisieHeure.lire(""));
    }

    @Test
    void creneauxParPas() {
        List<LocalTime> c = SaisieHeure.creneaux(LocalTime.of(6, 0), LocalTime.of(7, 0), 15);
        assertEquals(List.of(LocalTime.of(6, 0), LocalTime.of(6, 15), LocalTime.of(6, 30),
                LocalTime.of(6, 45), LocalTime.of(7, 0)), c);
    }
}
