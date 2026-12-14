package com.sallesport.model;

import com.sallesport.shared.enums.DirectionObjectif;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

public final class ProgressionCalculateur {

    public static final int PRESENCES_CIBLE_PAR_SEMAINE = 4;

    private static final BigDecimal POIDS_MESURE = new BigDecimal("0.70");
    private static final BigDecimal POIDS_PRESENCE = new BigDecimal("0.30");
    private static final BigDecimal CENT = BigDecimal.valueOf(100);

    private ProgressionCalculateur() {
    }

    public static Resultat evaluer(
            boolean mesurable,
            DirectionObjectif direction,
            BigDecimal cible,
            Boolean cibleBinaire,
            List<BigDecimal> valeurs,
            List<Boolean> valeursBinaires
    ) {
        if (!mesurable) {
            return new Resultat(null, null, false);
        }
        if (direction == null) {
            throw new IllegalArgumentException("La direction de l'objectif est obligatoire.");
        }
        BigDecimal valeur = valeurs == null || valeurs.isEmpty()
                ? null : valeurs.get(valeurs.size() - 1);
        Boolean binaire = valeursBinaires == null || valeursBinaires.isEmpty()
                ? null : valeursBinaires.get(valeursBinaires.size() - 1);
        boolean atteint = switch (direction) {
            case INCREASE -> cible != null && valeur != null && valeur.compareTo(cible) >= 0;
            case DECREASE -> cible != null && valeur != null && valeur.compareTo(cible) <= 0;
            case MAINTAIN -> cible != null && valeur != null && valeur.compareTo(cible) == 0;
            case BINARY -> cibleBinaire != null && cibleBinaire.equals(binaire);
        };
        return new Resultat(valeur, binaire, atteint);
    }

    public static BigDecimal pourcentage(
            DirectionObjectif direction,
            BigDecimal depart,
            BigDecimal actuel,
            BigDecimal cible
    ) {
        if (direction == null || direction == DirectionObjectif.BINARY
                || depart == null || actuel == null || cible == null) {
            return null;
        }
        BigDecimal cent = BigDecimal.valueOf(100);
        return switch (direction) {
            case INCREASE -> {
                BigDecimal denominateur = cible.subtract(depart);
                if (denominateur.signum() == 0) {
                    yield null;
                }
                yield actuel.subtract(depart).multiply(cent)
                        .divide(denominateur, 1, RoundingMode.HALF_UP);
            }
            case DECREASE -> {
                BigDecimal denominateur = depart.subtract(cible);
                if (denominateur.signum() == 0) {
                    yield null;
                }
                yield depart.subtract(actuel).multiply(cent)
                        .divide(denominateur, 1, RoundingMode.HALF_UP);
            }
            case MAINTAIN -> {
                BigDecimal ecartDepart = depart.subtract(cible).abs();
                if (ecartDepart.signum() == 0) {
                    yield actuel.compareTo(cible) == 0
                            ? cent.setScale(1) : BigDecimal.ZERO.setScale(1);
                }
                BigDecimal ecartActuel = actuel.subtract(cible).abs();
                yield cent.subtract(ecartActuel.multiply(cent)
                        .divide(ecartDepart, 1, RoundingMode.HALF_UP));
            }
            case BINARY -> null;
        };
    }

    public static int ciblePresences(LocalDate debut, LocalDate fin) {
        if (debut == null || fin == null || fin.isBefore(debut)) {
            return 0;
        }
        long jours = ChronoUnit.DAYS.between(debut, fin) + 1;
        long semainesCommencees = (jours + 6) / 7;
        return Math.toIntExact(semainesCommencees * PRESENCES_CIBLE_PAR_SEMAINE);
    }

    public static BigDecimal pourcentagePresences(int presences, int cible) {
        if (presences < 0 || cible < 0) {
            throw new IllegalArgumentException("Le nombre de présences ne peut pas être négatif.");
        }
        if (cible == 0) {
            return BigDecimal.ZERO.setScale(1);
        }
        return BigDecimal.valueOf(Math.min(presences, cible)).multiply(CENT)
                .divide(BigDecimal.valueOf(cible), 1, RoundingMode.HALF_UP);
    }

    public static BigDecimal scoreCombine(BigDecimal progressionMesure,
                                          BigDecimal progressionPresence) {
        return borner(progressionMesure).multiply(POIDS_MESURE)
                .add(borner(progressionPresence).multiply(POIDS_PRESENCE))
                .setScale(1, RoundingMode.HALF_UP);
    }

    private static BigDecimal borner(BigDecimal pourcentage) {
        if (pourcentage == null || pourcentage.signum() < 0) {
            return BigDecimal.ZERO;
        }
        return pourcentage.min(CENT);
    }

    public record Resultat(BigDecimal valeurActuelle, Boolean valeurBinaireActuelle, boolean atteint) {
    }
}
