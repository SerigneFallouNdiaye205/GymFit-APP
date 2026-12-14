package com.sallesport.model;

import com.sallesport.shared.enums.DirectionObjectif;
import com.sallesport.shared.enums.StatutEntrainement;
import com.sallesport.shared.enums.StatutObjectif;
import com.sallesport.shared.enums.StatutProgramme;
import com.sallesport.shared.enums.SourcePerformance;
import com.sallesport.shared.enums.StatutValidationPerformance;
import com.sallesport.exception.ValidationException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

public final class ParcoursMembre {

    private ParcoursMembre() {
    }

    public record Prescription(
            int id,
            String exercice,
            String consigne,
            Integer series,
            Integer repetitions,
            BigDecimal charge,
            String uniteCharge,
            Integer reposSecondes,
            String codeMetrique,
            String uniteMetrique,
            int ordre
    ) {
    }

    public record Programme(
            int id,
            String titre,
            String description,
            StatutProgramme statut,
            int version,
            int versionId,
            LocalDateTime publieLe,
            String nomCoach,
            List<EntrainementPlan> entrainements
    ) {
        public Programme {
            entrainements = List.copyOf(entrainements);
        }

        public List<Prescription> prescriptions() {
            return entrainements.stream()
                    .flatMap(entrainement -> entrainement.prescriptions().stream())
                    .toList();
        }
    }

    public record ProgrammeOption(int id, String titre, int version, String codesMetriques) {
        @Override
        public String toString() {
            return titre + " · version " + version;
        }
    }

    public record EntrainementPlan(int id, String titre, int ordre, List<Prescription> prescriptions) {
        public EntrainementPlan {
            prescriptions = List.copyOf(prescriptions);
        }
    }

    public record ExerciceEffectue(
            int id,
            String exercice,
            String prescriptionSnapshot,
            Integer repetitionsEffectuees,
            BigDecimal chargeEffectuee,
            String note,
            String codeMetrique,
            String uniteMetrique
    ) {
    }

    public record Entrainement(
            int id,
            String programme,
            int versionProgramme,
            int programmeEntrainementId,
            String titreEntrainement,
            StatutEntrainement statut,
            LocalDateTime commenceLe,
            LocalDateTime termineLe,
            String note,
            List<ExerciceEffectue> exercices
    ) {
        public Entrainement {
            exercices = List.copyOf(exercices);
        }
    }

    public record Objectif(
            int id,
            String titre,
            String description,
            boolean mesurable,
            DirectionObjectif direction,
            String codeMetrique,
            String unite,
            BigDecimal cible,
            Boolean cibleBinaire,
            String exercice,
            String programme,
            StatutObjectif statut,
            LocalDate debut,
            LocalDate echeance,
            BigDecimal valeurInitiale,
            BigDecimal valeurActuelle,
            Boolean valeurBinaireActuelle,
            boolean atteint,
            BigDecimal progressionPourcent,
            int presences,
            int ciblePresences,
            BigDecimal progressionPresencePourcent,
            BigDecimal progressionGlobalePourcent
    ) {
        /**
         * Cible atteinte par une mesure officielle, mais pas encore validée
         * par le coach : l'écran doit le dire, sans changer le statut.
         */
        public boolean aValider() {
            return atteint && statut != StatutObjectif.ACHIEVED;
        }
    }

    public record Performance(
            int id,
            String exercice,
            String codeMetrique,
            BigDecimal valeur,
            Boolean valeurBinaire,
            String unite,
            LocalDateTime enregistreLe,
            String nomCoach,
            SourcePerformance source,
            StatutValidationPerformance statutValidation,
            LocalDateTime valideLe,
            String commentaireValidation
    ) {
        public Performance(int id, String exercice, String codeMetrique, BigDecimal valeur,
                           Boolean valeurBinaire, String unite, LocalDateTime enregistreLe,
                           String nomCoach) {
            this(id, exercice, codeMetrique, valeur, valeurBinaire, unite, enregistreLe,
                    nomCoach, SourcePerformance.COACH, StatutValidationPerformance.VALIDE,
                    null, null);
        }

        public boolean estOfficielle() {
            return statutValidation != null && statutValidation.estOfficielle();
        }
    }

    public record Notification(
            int id,
            String titre,
            String message,
            LocalDateTime creeLe,
            boolean lue
    ) {
    }

    public record Presence(int id, LocalDateTime presentLe, String source, String note) { }

    public record HistoriqueObjectif(
            int objectifId,
            String titreObjectif,
            StatutObjectif ancienStatut,
            StatutObjectif nouveauStatut,
            String modifiePar,
            LocalDateTime modifieLe,
            String commentaire
    ) {
    }

    public record MembreSuivi(int id, String numeroMembre, String nom, String prenom, String statut) {
    }

    public record PropositionObjectif(
            int id,
            String titre,
            String description,
            String objectifProfil,
            LocalDate echeance,
            String statut,
            Integer objectifId,
            String commentaireCoach,
            LocalDateTime creeLe
    ) {
    }

    public record Dossier(
            String numeroMembre,
            String objectifProfil,
            Programme programmeActuel,
            List<Entrainement> entrainements,
            List<Objectif> objectifs,
            List<Performance> performances,
            List<Notification> notifications,
            List<Presence> presences,
            List<HistoriqueObjectif> historiqueObjectifs
    ) {
        public Dossier {
            entrainements = List.copyOf(entrainements);
            objectifs = List.copyOf(objectifs);
            performances = List.copyOf(performances);
            notifications = List.copyOf(notifications);
            presences = List.copyOf(presences);
            historiqueObjectifs = List.copyOf(historiqueObjectifs);
        }
    }

    public record PrescriptionDraft(
            String exercice,
            String consigne,
            Integer series,
            Integer repetitions,
            BigDecimal charge,
            String uniteCharge,
            Integer reposSecondes,
            String codeMetrique,
            String uniteMetrique
    ) {
        public PrescriptionDraft {
            if (exercice == null || exercice.isBlank()) {
                throw new ValidationException("Le nom de l'exercice est obligatoire.");
            }
            if (series != null && series < 1 || repetitions != null && repetitions < 1
                    || charge != null && charge.signum() < 0
                    || reposSecondes != null && reposSecondes < 0) {
                throw new ValidationException("La prescription contient une valeur invalide.");
            }
        }
    }

    public record EntrainementDraft(String titre, List<PrescriptionDraft> prescriptions) {
        public EntrainementDraft {
            if (titre == null || titre.isBlank()) {
                throw new ValidationException("Le nom de l'entraînement est obligatoire.");
            }
            if (prescriptions == null || prescriptions.isEmpty()
                    || prescriptions.stream().anyMatch(prescription -> prescription == null)) {
                throw new ValidationException("Chaque entraînement doit contenir au moins un exercice.");
            }
            prescriptions = List.copyOf(prescriptions);
        }
    }

    public record AutoSaisiePerformance(
            int entrainementExerciceId,
            String codeMetrique,
            BigDecimal valeur,
            Boolean valeurBinaire,
            String unite,
            LocalDateTime mesureLe
    ) {
        public AutoSaisiePerformance {
            verifier(entrainementExerciceId, codeMetrique, valeur, valeurBinaire, unite,
                    mesureLe, LocalDateTime.now());
            codeMetrique = codeMetrique.trim().toUpperCase(Locale.ROOT);
            unite = unite == null || unite.isBlank() ? null : unite.trim();
            mesureLe = mesureLe.withNano(0);
        }

        public static void verifier(int entrainementExerciceId, String codeMetrique,
                                    BigDecimal valeur, Boolean valeurBinaire, String unite,
                                    LocalDateTime mesureLe, LocalDateTime maintenant) {
            if (entrainementExerciceId <= 0) {
                throw new ValidationException("Sélectionnez un exercice terminé.");
            }
            if (codeMetrique == null || codeMetrique.isBlank()) {
                throw new ValidationException("La métrique de la mesure est obligatoire.");
            }
            if ((valeur == null) == (valeurBinaire == null)
                    || valeur != null && valeur.signum() < 0) {
                throw new ValidationException(
                        "Indiquez une seule valeur, numérique ou binaire, et positive.");
            }
            if (mesureLe == null) {
                throw new ValidationException("La date de la mesure est obligatoire.");
            }
            if (maintenant != null && mesureLe.isAfter(maintenant)) {
                throw new ValidationException("Une mesure ne peut pas être datée dans le futur.");
            }
        }
    }

    public record ObjectifDraft(
            String titre,
            String description,
            boolean mesurable,
            DirectionObjectif direction,
            String codeMetrique,
            String unite,
            BigDecimal cible,
            Boolean cibleBinaire,
            String exercice,
            LocalDate debut,
            LocalDate echeance
    ) {
    }
}
