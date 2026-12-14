package com.sallesport.model;

import com.sallesport.shared.enums.SourcePerformance;
import com.sallesport.shared.enums.StatutEntrainement;
import com.sallesport.shared.enums.StatutValidationPerformance;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Formules des KPI de progression, sans base ni interface. */
class ProgressionServiceTest {

    private static final LocalDate AUJOURDHUI = LocalDate.of(2026, 11, 18);
    private static final LocalDate LUNDI = LocalDate.of(2026, 11, 16);
    private final ProgressionService service = new ProgressionService();

    @Test
    void seulesLesSeancesTermineesDeLaFenetreComptent() {
        ProgressionService.Progression progression = service.analyser(List.of(
                seance(AUJOURDHUI, StatutEntrainement.COMPLETED),
                seance(AUJOURDHUI.minusDays(29), StatutEntrainement.COMPLETED),
                seance(AUJOURDHUI.minusDays(30), StatutEntrainement.COMPLETED),
                seance(AUJOURDHUI.plusDays(1), StatutEntrainement.COMPLETED),
                seance(AUJOURDHUI, StatutEntrainement.IN_PROGRESS)
        ), List.of(), AUJOURDHUI);

        assertEquals(2, progression.seancesTerminees30Jours());
        assertEquals(12, progression.seancesParSemaine12().size());
    }

    @Test
    void leVolumeNeCompteQueLaChargeExterneDeclaree() {
        ProgressionService.Progression progression = service.analyser(List.of(
                seance(LUNDI, StatutEntrainement.COMPLETED,
                        exercice(10, "50", "CHARGE"),
                        exercice(5, null, "CHARGE"),
                        exercice(8, "0", "CHARGE"),
                        exercice(null, "40", "CHARGE"))
        ), List.of(), AUJOURDHUI);

        assertEquals(0, new BigDecimal("500").compareTo(progression.volumeSemaineCourante()));
        assertEquals(0, BigDecimal.ZERO.compareTo(progression.volumeSemainePrecedente()));
        assertNull(ProgressionService.variationVolume(progression),
                "sans semaine précédente, aucune variation honnête");
    }

    @Test
    void laVariationCompareLaSemainePrecedente() {
        ProgressionService.Progression progression = service.analyser(List.of(
                seance(LUNDI, StatutEntrainement.COMPLETED, exercice(10, "50", "CHARGE")),
                seance(LUNDI.minusWeeks(1), StatutEntrainement.COMPLETED,
                        exercice(10, "40", "CHARGE"))
        ), List.of(), AUJOURDHUI);

        assertEquals(0, new BigDecimal("25").compareTo(
                ProgressionService.variationVolume(progression)));
        assertEquals(8, progression.volumes8().size());
    }

    @Test
    void uneSeanceNonTermineeNeComptePasDansLeVolume() {
        ProgressionService.Progression progression = service.analyser(List.of(
                seance(LUNDI, StatutEntrainement.IN_PROGRESS, exercice(10, "50", "CHARGE")),
                seance(LUNDI, StatutEntrainement.CANCELLED, exercice(10, "50", "CHARGE"))
        ), List.of(), AUJOURDHUI);

        assertEquals(0, BigDecimal.ZERO.compareTo(progression.volumeSemaineCourante()));
    }

    @Test
    void laRegulariteCompteLesSemainesActivesSurHuit() {
        ProgressionService.Progression progression = service.analyser(List.of(
                seance(LUNDI, StatutEntrainement.COMPLETED),
                seance(LUNDI.minusWeeks(3), StatutEntrainement.COMPLETED),
                seance(LUNDI.minusWeeks(3).plusDays(2), StatutEntrainement.COMPLETED),
                seance(LUNDI.minusWeeks(7), StatutEntrainement.COMPLETED),
                seance(LUNDI.minusWeeks(8), StatutEntrainement.COMPLETED)
        ), List.of(), AUJOURDHUI);

        assertEquals(3, progression.semainesActives8(),
                "une semaine à deux séances reste une semaine active");
    }

    @Test
    void laSparklinePlaceChaqueSeanceDansSaSemaine() {
        ProgressionService.Progression progression = service.analyser(List.of(
                seance(LUNDI, StatutEntrainement.COMPLETED),
                seance(LUNDI.plusDays(1), StatutEntrainement.COMPLETED),
                seance(LUNDI.minusWeeks(11), StatutEntrainement.COMPLETED)
        ), List.of(), AUJOURDHUI);

        List<Integer> points = progression.seancesParSemaine12();
        assertEquals(1, points.get(0), "il y a 11 semaines : premier point");
        assertEquals(2, points.get(11), "semaine courante : dernier point");
        assertTrue(progression.aUneTendanceDeSeances());
    }

    @Test
    void lesRecordsPrennentLeMaximumParExerciceEtMetrique() {
        ProgressionService.Progression progression = service.analyser(List.of(), List.of(
                performance("Développé couché", "CHARGE", "70", "kg",
                        LocalDateTime.of(2026, 9, 1, 10, 0)),
                performance("Développé couché", "CHARGE", "80", "kg",
                        LocalDateTime.of(2026, 10, 1, 10, 0)),
                performance("Développé couché", "REPETITIONS", "10", "reps",
                        LocalDateTime.of(2026, 9, 15, 10, 0)),
                performance("Squat barre", "CHARGE", "100", "kg",
                        LocalDateTime.of(2026, 9, 20, 10, 0)),
                performance("Squat barre", "CHARGE", null, "kg",
                        LocalDateTime.of(2026, 9, 21, 10, 0))
        ), AUJOURDHUI);

        assertEquals(3, progression.nombreRecords());
        ProgressionService.RecordPersonnel couche = progression.records().stream()
                .filter(record -> record.exercice().equals("Développé couché")
                        && record.codeMetrique().equals("CHARGE"))
                .findFirst().orElseThrow();
        assertEquals(0, new BigDecimal("80").compareTo(couche.valeur()));
        assertEquals("kg", couche.unite());
        assertEquals(3, progression.records().size());
        assertEquals("Développé couché", progression.records().get(0).exercice(),
                "les records sont triés du plus récent au plus ancien");
    }

    @Test
    void lesRecordsSontBornesAAffichageMaisTousComptes() {
        List<ParcoursMembre.Performance> beaucoup = new java.util.ArrayList<>();
        for (int index = 0; index < 12; index++) {
            beaucoup.add(performance("Exercice " + index, "CHARGE", "10", "kg",
                    LocalDateTime.of(2026, 9, 1, 10, 0).plusDays(index)));
        }

        ProgressionService.Progression progression = service.analyser(List.of(), beaucoup, AUJOURDHUI);

        assertEquals(12, progression.nombreRecords());
        assertEquals(ProgressionService.RECORDS_AFFICHES, progression.records().size());
    }

    @Test
    void lesMesuresNonValideesNeComptentNiDansLesRecordsNiDansLesCourbes() {
        LocalDateTime hier = LocalDateTime.of(2026, 11, 17, 10, 0);
        ProgressionService.Progression progression = service.analyser(List.of(), List.of(
                performance("Développé couché", "CHARGE", "70", "kg", hier),
                performance("Développé couché", "CHARGE", "90", "kg", hier.plusDays(1),
                        StatutValidationPerformance.EN_ATTENTE, SourcePerformance.MEMBRE),
                performance("Développé couché", "CHARGE", "95", "kg", hier.plusDays(2),
                        StatutValidationPerformance.REFUSEE, SourcePerformance.MEMBRE)
        ), AUJOURDHUI);

        assertEquals(1, progression.nombreRecords(),
                "seule la mesure validée peut être un record");
        ProgressionService.RecordPersonnel record = progression.records().get(0);
        assertEquals(0, new BigDecimal("70").compareTo(record.valeur()));
        assertTrue(progression.seriesPerformance().isEmpty(),
                "une seule mesure officielle ne fait pas une courbe");
    }

    @Test
    void lesCourbesSeparentLesMetriquesEtIgnorentLesPointsIsole() {
        ProgressionService.Progression progression = service.analyser(List.of(), List.of(
                performance("Tractions", "REPETITIONS", "6", "reps",
                        LocalDateTime.of(2026, 9, 1, 10, 0)),
                performance("Tractions", "REPETITIONS", "9", "reps",
                        LocalDateTime.of(2026, 9, 8, 10, 0)),
                performance("Tractions", "CHARGE", "10", "kg",
                        LocalDateTime.of(2026, 9, 2, 10, 0)),
                performance("Tractions", "CHARGE", "12.5", "kg",
                        LocalDateTime.of(2026, 9, 9, 10, 0)),
                performance("Squat barre", "CHARGE", "100", "kg",
                        LocalDateTime.of(2026, 9, 3, 10, 0)),
                performance("Squat barre", "CHARGE", null, "kg",
                        LocalDateTime.of(2026, 9, 10, 10, 0))
        ), AUJOURDHUI);

        assertEquals(2, progression.seriesPerformance().size(),
                "charge et répétitions ne partagent jamais un axe ; un point isolé "
                        + "ne fait pas une tendance");
        ProgressionService.SeriePerformance repetitions = progression.seriesPerformance().stream()
                .filter(serie -> serie.codeMetrique().equals("REPETITIONS"))
                .findFirst().orElseThrow();
        assertEquals("répétitions", repetitions.unite());
        assertEquals(2, repetitions.points().size());
        assertEquals(0, new BigDecimal("6")
                .compareTo(repetitions.points().get(0).valeur()), "ordre chronologique");
        assertEquals(0, new BigDecimal("9")
                .compareTo(repetitions.points().get(1).valeur()));
        assertEquals("CHARGE", progression.seriesPerformance().get(0).codeMetrique(),
                "la série dont la dernière mesure est la plus récente passe en premier");
    }

    @Test
    void uneCourbeLongueGardeLesDernieresMesuresEtLeDit() {
        List<ParcoursMembre.Performance> beaucoup = new java.util.ArrayList<>();
        for (int index = 0; index < ProgressionService.POINTS_COURBE + 5; index++) {
            beaucoup.add(performance("Développé couché", "CHARGE", String.valueOf(50 + index), "kg",
                    LocalDateTime.of(2026, 1, 1, 10, 0).plusWeeks(index)));
        }

        ProgressionService.Progression progression = service.analyser(List.of(), beaucoup, AUJOURDHUI);

        ProgressionService.SeriePerformance serie = progression.seriesPerformance().get(0);
        assertTrue(serie.tronquee(), "l'écran doit pouvoir dire que l'historique est partiel");
        assertEquals(ProgressionService.POINTS_COURBE, serie.points().size());
        assertEquals(0, new BigDecimal(String.valueOf(50 + ProgressionService.POINTS_COURBE + 4))
                .compareTo(serie.points().get(serie.points().size() - 1).valeur()),
                "la courbe garde les mesures les plus récentes");
    }

    @Test
    void uneListeVideNeFabriqueAucunChiffre() {
        ProgressionService.Progression progression = service.analyser(List.of(), List.of(), AUJOURDHUI);

        assertEquals(0, progression.seancesTerminees30Jours());
        assertEquals(0, progression.semainesActives8());
        assertEquals(0, BigDecimal.ZERO.compareTo(progression.volumeSemaineCourante()));
        assertEquals(0, progression.nombreRecords());
        assertTrue(progression.seriesPerformance().isEmpty());
        assertFalse(progression.aUneTendanceDeSeances());
    }

    @Test
    void leDictionnaireDesMetriquesParleFrancais() {
        assertEquals("Charge", Metrique.libelleDe("CHARGE"));
        assertEquals("Répétitions", Metrique.libelleDe("repetitions"));
        assertEquals("Vitesse moyenne", Metrique.libelleDe("VITESSE_MOYENNE"));
        assertEquals("Mesure", Metrique.libelleDe(" "));
        assertEquals("répétitions", Metrique.uniteLisible("REPETITIONS", "reps"));
        assertEquals("kg", Metrique.uniteLisible("CHARGE", null));
        assertEquals("km", Metrique.uniteLisible("DISTANCE", "km"));
    }

    private static ParcoursMembre.Entrainement seance(LocalDate jour, StatutEntrainement statut,
                                                      ParcoursMembre.ExerciceEffectue... exercices) {
        LocalDateTime quand = jour.atTime(18, 0);
        return new ParcoursMembre.Entrainement(1, "Programme", 1, 1, "Séance", statut,
                quand, statut == StatutEntrainement.COMPLETED ? quand.plusHours(1) : null,
                null, List.of(exercices));
    }

    private static ParcoursMembre.ExerciceEffectue exercice(Integer repetitions, String charge,
                                                            String codeMetrique) {
        return new ParcoursMembre.ExerciceEffectue(1, "Exercice", "{}", repetitions,
                charge == null ? null : new BigDecimal(charge), null, codeMetrique, "kg");
    }

    private static ParcoursMembre.Performance performance(String exercice, String code,
                                                          String valeur, String unite,
                                                          LocalDateTime quand) {
        return new ParcoursMembre.Performance(1, exercice, code,
                valeur == null ? null : new BigDecimal(valeur), null, unite, quand, "Coach");
    }

    private static ParcoursMembre.Performance performance(String exercice, String code,
                                                          String valeur, String unite,
                                                          LocalDateTime quand,
                                                          StatutValidationPerformance statut,
                                                          SourcePerformance source) {
        return new ParcoursMembre.Performance(2, exercice, code,
                valeur == null ? null : new BigDecimal(valeur), null, unite, quand, null,
                source, statut, null, null);
    }
}
