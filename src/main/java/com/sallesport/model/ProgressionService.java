package com.sallesport.model;

import com.sallesport.shared.enums.StatutEntrainement;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class ProgressionService {

    public static final int SEMAINES_VOLUME = 8;
    public static final int SEMAINES_REGULARITE = 8;
    public static final int SEMAINES_SPARKLINE = 12;
    public static final int RECORDS_AFFICHES = 8;
    public static final int POINTS_COURBE = 24;
    public static final int JOURS_SEANCES = 30;

    public Progression analyser(List<ParcoursMembre.Entrainement> entrainements,
                                List<ParcoursMembre.Performance> performances,
                                LocalDate aujourdHui) {
        LocalDate reference = aujourdHui == null ? LocalDate.now() : aujourdHui;
        List<ParcoursMembre.Entrainement> terminees = terminees(entrainements, reference);
        List<ParcoursMembre.Performance> officielles = officielles(performances);

        int seances30Jours = 0;
        LocalDate debut30 = reference.minusDays(JOURS_SEANCES - 1L);
        for (ParcoursMembre.Entrainement entrainement : terminees) {
            LocalDate jour = jour(entrainement);
            if (!jour.isBefore(debut30) && !jour.isAfter(reference)) {
                seances30Jours++;
            }
        }

        LocalDate lundiCourant = reference.with(DayOfWeek.MONDAY);
        int[] seancesParSemaine = new int[SEMAINES_SPARKLINE];
        for (ParcoursMembre.Entrainement entrainement : terminees) {
            int index = indexSemaine(jour(entrainement), lundiCourant, SEMAINES_SPARKLINE);
            if (index >= 0) {
                seancesParSemaine[index]++;
            }
        }
        List<Integer> sparkline = new ArrayList<>(SEMAINES_SPARKLINE);
        for (int nombre : seancesParSemaine) {
            sparkline.add(nombre);
        }

        int semainesActives = 0;
        for (int index = SEMAINES_SPARKLINE - SEMAINES_REGULARITE;
             index < SEMAINES_SPARKLINE; index++) {
            if (seancesParSemaine[index] > 0) {
                semainesActives++;
            }
        }

        BigDecimal[] volumes = new BigDecimal[SEMAINES_VOLUME];
        for (int index = 0; index < volumes.length; index++) {
            volumes[index] = BigDecimal.ZERO;
        }
        for (ParcoursMembre.Entrainement entrainement : terminees) {
            int index = indexSemaine(jour(entrainement), lundiCourant, SEMAINES_VOLUME);
            if (index >= 0) {
                volumes[index] = volumes[index].add(volumeDeclare(entrainement));
            }
        }
        List<VolumeHebdomadaire> volumes8 = new ArrayList<>(SEMAINES_VOLUME);
        for (int index = 0; index < volumes.length; index++) {
            LocalDate lundi = lundiCourant.minusWeeks(SEMAINES_VOLUME - 1L - index);
            volumes8.add(new VolumeHebdomadaire(lundi, volumes[index]));
        }
        BigDecimal volumeCourant = volumes[volumes.length - 1];
        BigDecimal volumePrecedent = volumes[volumes.length - 2];

        List<RecordPersonnel> records = records(officielles);
        int nombreRecords = records.size();
        List<RecordPersonnel> recordsAffiches = records.size() <= RECORDS_AFFICHES
                ? records : records.subList(0, RECORDS_AFFICHES);
        List<SeriePerformance> series = seriesPerformance(officielles);

        return new Progression(seances30Jours, List.copyOf(sparkline), semainesActives,
                volumeCourant, volumePrecedent, List.copyOf(volumes8),
                List.copyOf(recordsAffiches), nombreRecords, series);
    }

    private static List<ParcoursMembre.Performance> officielles(
            List<ParcoursMembre.Performance> performances) {
        if (performances == null || performances.isEmpty()) {
            return List.of();
        }
        return performances.stream()
                .filter(performance -> performance != null && performance.estOfficielle())
                .toList();
    }

    public static BigDecimal variationVolume(Progression progression) {
        if (progression == null || progression.volumeSemainePrecedente() == null
                || progression.volumeSemainePrecedente().signum() <= 0) {
            return null;
        }
        return progression.volumeSemaineCourante()
                .subtract(progression.volumeSemainePrecedente())
                .multiply(BigDecimal.valueOf(100))
                .divide(progression.volumeSemainePrecedente(), 0, RoundingMode.HALF_UP);
    }

    private static List<ParcoursMembre.Entrainement> terminees(
            List<ParcoursMembre.Entrainement> entrainements, LocalDate reference) {
        if (entrainements == null || entrainements.isEmpty()) {
            return List.of();
        }
        return entrainements.stream()
                .filter(entrainement -> entrainement != null
                        && entrainement.statut() == StatutEntrainement.COMPLETED
                        && jour(entrainement) != null
                        && !jour(entrainement).isAfter(reference))
                .toList();
    }

    private static LocalDate jour(ParcoursMembre.Entrainement entrainement) {
        LocalDateTime quand = entrainement.termineLe() != null
                ? entrainement.termineLe() : entrainement.commenceLe();
        return quand == null ? null : quand.toLocalDate();
    }

    private static int indexSemaine(LocalDate jour, LocalDate lundiCourant, int nombreSemaines) {
        if (jour == null) {
            return -1;
        }
        long semaines = java.time.temporal.ChronoUnit.WEEKS.between(
                jour.with(DayOfWeek.MONDAY), lundiCourant);
        if (semaines < 0 || semaines >= nombreSemaines) {
            return -1;
        }
        return nombreSemaines - 1 - (int) semaines;
    }

    private static BigDecimal volumeDeclare(ParcoursMembre.Entrainement entrainement) {
        BigDecimal total = BigDecimal.ZERO;
        for (ParcoursMembre.ExerciceEffectue exercice : entrainement.exercices()) {
            if (exercice.repetitionsEffectuees() == null
                    || exercice.chargeEffectuee() == null
                    || exercice.chargeEffectuee().signum() <= 0
                    || exercice.repetitionsEffectuees() <= 0) {
                continue;
            }
            total = total.add(BigDecimal.valueOf(exercice.repetitionsEffectuees())
                    .multiply(exercice.chargeEffectuee()));
        }
        return total;
    }

    private static List<RecordPersonnel> records(List<ParcoursMembre.Performance> performances) {
        if (performances == null || performances.isEmpty()) {
            return List.of();
        }
        Map<String, RecordPersonnel> meilleurs = new HashMap<>();
        for (ParcoursMembre.Performance performance : performances) {
            if (performance == null || performance.valeur() == null
                    || performance.exercice() == null || performance.exercice().isBlank()
                    || performance.codeMetrique() == null || performance.codeMetrique().isBlank()) {
                continue;
            }
            String cle = performance.exercice().trim() + '\u0000'
                    + performance.codeMetrique().trim().toUpperCase(java.util.Locale.ROOT);
            RecordPersonnel candidat = new RecordPersonnel(performance.exercice().trim(),
                    performance.codeMetrique().trim(), performance.valeur(),
                    Metrique.uniteLisible(performance.codeMetrique(), performance.unite()),
                    performance.enregistreLe());
            RecordPersonnel actuel = meilleurs.get(cle);
            if (actuel == null || candidat.valeur().compareTo(actuel.valeur()) > 0
                    || (candidat.valeur().compareTo(actuel.valeur()) == 0
                    && plusRecent(candidat.quand(), actuel.quand()))) {
                meilleurs.put(cle, candidat);
            }
        }
        return meilleurs.values().stream()
                .sorted(Comparator.comparing(RecordPersonnel::quand,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();
    }

    private static boolean plusRecent(LocalDateTime candidat, LocalDateTime actuel) {
        if (candidat == null) {
            return false;
        }
        return actuel == null || candidat.isAfter(actuel);
    }

    private static List<SeriePerformance> seriesPerformance(
            List<ParcoursMembre.Performance> performances) {
        if (performances == null || performances.isEmpty()) {
            return List.of();
        }
        Map<String, List<ParcoursMembre.Performance>> groupes = new HashMap<>();
        for (ParcoursMembre.Performance performance : performances) {
            if (performance == null || performance.valeur() == null
                    || performance.enregistreLe() == null
                    || performance.exercice() == null || performance.exercice().isBlank()
                    || performance.codeMetrique() == null || performance.codeMetrique().isBlank()) {
                continue;
            }
            String cle = performance.exercice().trim() + '\u0000'
                    + performance.codeMetrique().trim().toUpperCase(java.util.Locale.ROOT);
            groupes.computeIfAbsent(cle, ignore -> new ArrayList<>()).add(performance);
        }

        List<SeriePerformance> series = new ArrayList<>();
        for (List<ParcoursMembre.Performance> groupe : groupes.values()) {
            if (groupe.size() < 2) {
                continue;
            }
            groupe.sort(Comparator.comparing(ParcoursMembre.Performance::enregistreLe));
            ParcoursMembre.Performance derniere = groupe.get(groupe.size() - 1);
            String code = derniere.codeMetrique().trim();
            boolean tronquee = groupe.size() > POINTS_COURBE;
            List<ParcoursMembre.Performance> retenues = tronquee
                    ? groupe.subList(groupe.size() - POINTS_COURBE, groupe.size())
                    : groupe;
            List<PointPerformance> points = retenues.stream()
                    .map(performance -> new PointPerformance(
                            performance.valeur(), performance.enregistreLe()))
                    .toList();
            series.add(new SeriePerformance(derniere.exercice().trim(), code,
                    Metrique.uniteLisible(code, derniere.unite()),
                    points, tronquee));
        }
        series.sort(Comparator.comparing(SeriePerformance::derniereMesure,
                Comparator.nullsLast(Comparator.reverseOrder())));
        return List.copyOf(series);
    }

    public record Progression(
            int seancesTerminees30Jours,
            List<Integer> seancesParSemaine12,
            int semainesActives8,
            BigDecimal volumeSemaineCourante,
            BigDecimal volumeSemainePrecedente,
            List<VolumeHebdomadaire> volumes8,
            List<RecordPersonnel> records,
            int nombreRecords,
            List<SeriePerformance> seriesPerformance
    ) {
        public Progression {
            seancesParSemaine12 = List.copyOf(seancesParSemaine12);
            volumes8 = List.copyOf(volumes8);
            records = List.copyOf(records);
            seriesPerformance = List.copyOf(seriesPerformance);
        }

        public boolean aUneTendanceDeSeances() {
            return seancesParSemaine12.stream().anyMatch(nombre -> nombre > 0);
        }
    }

    public record VolumeHebdomadaire(LocalDate lundi, BigDecimal volume) {
    }

    public record RecordPersonnel(
            String exercice,
            String codeMetrique,
            BigDecimal valeur,
            String unite,
            LocalDateTime quand
    ) {
    }

    public record PointPerformance(BigDecimal valeur, LocalDateTime quand) {
    }

    public record SeriePerformance(
            String exercice,
            String codeMetrique,
            String unite,
            List<PointPerformance> points,
            boolean tronquee
    ) {
        public SeriePerformance {
            points = List.copyOf(points);
        }

        public LocalDateTime derniereMesure() {
            return points.isEmpty() ? null : points.get(points.size() - 1).quand();
        }
    }
}
