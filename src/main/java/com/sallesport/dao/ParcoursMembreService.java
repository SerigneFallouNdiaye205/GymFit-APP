package com.sallesport.dao;

import com.sallesport.database.ConnectionManager;
import com.sallesport.database.TransactionManager;
import com.sallesport.exception.AuthorizationException;
import com.sallesport.exception.ConflictException;
import com.sallesport.exception.DatabaseException;
import com.sallesport.exception.NotFoundException;
import com.sallesport.exception.ValidationException;
import com.sallesport.model.ObjectifAdherent;
import com.sallesport.model.ParcoursMembre;
import com.sallesport.model.ProgressionCalculateur;
import com.sallesport.model.TransitionsParcours;
import com.sallesport.security.AuthorizationService;
import com.sallesport.security.CurrentUser;
import com.sallesport.security.MemberIdentity;
import com.sallesport.security.SessionManager;
import com.sallesport.shared.enums.DirectionObjectif;
import com.sallesport.shared.enums.Permission;
import com.sallesport.shared.enums.Role;
import com.sallesport.shared.enums.StatutEntrainement;
import com.sallesport.shared.enums.SourcePerformance;
import com.sallesport.shared.enums.StatutObjectif;
import com.sallesport.shared.enums.StatutProgramme;
import com.sallesport.shared.enums.StatutValidationPerformance;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Services sécurisés du programme, des entraînements, des objectifs, des
 * performances et des présences physiques du parcours membre.
 *
 * <p>Les identifiants fournis par l'écran ne constituent jamais une preuve
 * d'identité. Un membre est résolu depuis son username de session; un coach
 * doit avoir un lien de compte explicite puis une affectation active.</p>
 */
public class ParcoursMembreService {

    /** Dossier du membre connecté; aucun identifiant membre n'est accepté. */
    public ParcoursMembre.Dossier lireMonDossier() {
        AuthorizationService.exiger(Permission.PROGRAM_READ);
        AuthorizationService.exiger(Permission.WORKOUT_READ);
        AuthorizationService.exiger(Permission.PROGRESS_READ);
        return lireDossierMembre(resolveMembreCourant());
    }

    private boolean objectifMesurable(Connection cnx, int objectifId) throws SQLException {
        try (PreparedStatement ps = cnx.prepareStatement("SELECT mesurable FROM objectifs WHERE id=?")) {
            ps.setInt(1, objectifId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getBoolean(1);
            }
        }
    }
    private boolean objectifAtteint(Connection cnx, int objectifId, int membreId) throws SQLException {
        String sql = "SELECT mesurable,direction,code_metrique,cible,cible_binaire,exercice_id,"
                + "programme_id,"
                + "debut,echeance FROM objectifs WHERE id=?";
        try (PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setInt(1, objectifId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new NotFoundException("Objectif introuvable.");
                }
                int exerciceId = nullableInt(rs, "exercice_id") == null ? -1 : rs.getInt("exercice_id");
                LocalDate debut = rs.getDate("debut").toLocalDate();
                LocalDate echeance = rs.getDate("echeance") == null
                        ? null : rs.getDate("echeance").toLocalDate();
                ValeurProgression actuelle = valeurActuelle(cnx, membreId,
                        rs.getString("code_metrique"), exerciceId, nullableInt(rs, "programme_id"),
                        debut, echeance);
                return ProgressionCalculateur.evaluer(rs.getBoolean("mesurable"),
                        enumValue(DirectionObjectif.class, rs.getString("direction")),
                        rs.getBigDecimal("cible"), nullableBoolean(rs, "cible_binaire"),
                        actuelle.valeur() == null ? List.of() : List.of(actuelle.valeur()),
                        actuelle.binaire() == null ? List.of() : List.of(actuelle.binaire())).atteint();
            }
        }
    }

    /** Dossier d'un membre affecté, réservé au coach explicitement identifié. */
    public ParcoursMembre.Dossier lireDossierCoach(int membreId) {
        AuthorizationService.exiger(Permission.MEMBER_READ);
        return TransactionManager.executer(cnx -> {
            exigerCoachAffecte(cnx, membreId);
            return lireDossierMembre(cnx, membreId);
        });
    }

    /** Programmes publies et disponibles pour le rattachement d'un objectif du membre. */
    public List<ParcoursMembre.ProgrammeOption> listerProgrammesCoach(int membreId) {
        AuthorizationService.exiger(Permission.MEMBER_READ);
        return TransactionManager.executer(cnx -> {
            exigerCoachAffecte(cnx, membreId);
            List<ParcoursMembre.ProgrammeOption> programmes = new ArrayList<>();
            String sql = "SELECT p.id,p.titre,pv.numero_version,"
                    + "(SELECT GROUP_CONCAT(DISTINCT pe.code_metrique ORDER BY pe.code_metrique SEPARATOR ', ') "
                    + "FROM prescriptions_exercices pe WHERE pe.programme_version_id=pv.id "
                    + "AND pe.code_metrique IS NOT NULL AND pe.code_metrique<>'') AS codes_metriques "
                    + "FROM programmes p "
                    + "JOIN programme_versions pv ON pv.id=p.version_active_id "
                    + "WHERE p.membre_id=? AND p.statut='PUBLISHED' "
                    + "AND EXISTS (SELECT 1 FROM prescriptions_exercices pe "
                    + "WHERE pe.programme_version_id=pv.id AND pe.code_metrique IS NOT NULL "
                    + "AND pe.code_metrique<>'') ORDER BY pv.cree_le DESC,p.id DESC";
            try (PreparedStatement ps = cnx.prepareStatement(sql)) {
                ps.setInt(1, membreId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        programmes.add(new ParcoursMembre.ProgrammeOption(
                                rs.getInt("id"), rs.getString("titre"), rs.getInt("numero_version"),
                                rs.getString("codes_metriques")));
                    }
                }
            }
            return List.copyOf(programmes);
        });
    }

    /** Membres actifs affectés au coach courant, jamais une liste globale. */
    public List<ParcoursMembre.MembreSuivi> listerMembresAffectes() {
        AuthorizationService.exiger(Permission.MEMBER_READ);
        return avecConnexion(cnx -> {
            int coachId = coachCourant(cnx);
            List<ParcoursMembre.MembreSuivi> membres = new ArrayList<>();
            try (PreparedStatement ps = cnx.prepareStatement(
                    "SELECT m.id,m.numero_membre,m.nom,m.prenom,m.statut FROM coach_membres cm "
                            + "JOIN membres m ON m.id=cm.membre_id "
                            + "WHERE cm.coach_id=? AND cm.actif=1 ORDER BY m.nom,m.prenom")) {
                ps.setInt(1, coachId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        membres.add(new ParcoursMembre.MembreSuivi(rs.getInt("id"),
                                rs.getString("numero_membre"), rs.getString("nom"),
                                rs.getString("prenom"), rs.getString("statut")));
                    }
                }
            }
            return List.copyOf(membres);
        });
    }

    /** Crée un programme brouillon pour un membre suivi par le coach connecté. */
    public int creerProgramme(int membreId, String titre, String description) {
        AuthorizationService.exiger(Permission.PROGRAM_CREATE);
        exigerTexte(titre, "Le titre du programme est obligatoire.");
        return TransactionManager.executer(cnx -> {
            int coachId = exigerCoachAffecte(cnx, membreId);
            try (PreparedStatement ps = cnx.prepareStatement(
                    "INSERT INTO programmes(membre_id,coach_id,titre,description,statut) "
                            + "VALUES(?,?,?,?,'DRAFT')", Statement.RETURN_GENERATED_KEYS)) {
                ps.setInt(1, membreId);
                ps.setInt(2, coachId);
                ps.setString(3, titre.trim());
                ps.setString(4, description);
                ps.executeUpdate();
                return cleGeneree(ps);
            }
        });
    }

    /**
     * Publie une nouvelle prescription versionnée. Les versions précédentes
     * sont conservées et toutes les prescriptions doivent référencer un
     * exercice valide.
     */
    public int publierVersion(int programmeId, String noteCoach,
                              List<ParcoursMembre.PrescriptionDraft> prescriptions) {
        if (prescriptions == null || prescriptions.isEmpty()) {
            throw new ValidationException("Un programme doit contenir au moins un exercice.");
        }
        return publierProgrammeStructure(programmeId, noteCoach,
                List.of(new ParcoursMembre.EntrainementDraft("Entraînement 1", prescriptions)));
    }

    public int publierProgrammeStructure(int programmeId, String noteCoach,
                                         List<ParcoursMembre.EntrainementDraft> entrainements) {
        AuthorizationService.exiger(Permission.PROGRAM_PUBLISH);
        if (entrainements == null || entrainements.isEmpty()
                || entrainements.stream().anyMatch(entrainement -> entrainement == null)) {
            throw new ValidationException("Un programme doit contenir au moins un entraînement.");
        }
        return TransactionManager.executer(cnx -> {
            int coachId = coachProgrammeAffecte(cnx, programmeId);
            int membreId;
            StatutProgramme statut;
            try (PreparedStatement ps = cnx.prepareStatement(
                    "SELECT membre_id,statut FROM programmes WHERE id=? FOR UPDATE")) {
                ps.setInt(1, programmeId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        throw new NotFoundException("Programme introuvable.");
                    }
                    membreId = rs.getInt("membre_id");
                    statut = enumValue(StatutProgramme.class, rs.getString("statut"));
                }
            }
            exigerCoachAffecte(cnx, membreId);
            if (statut == StatutProgramme.ARCHIVED) {
                throw new ConflictException("Un programme archive ne peut pas recevoir de version.");
            }
            int numero;
            try (PreparedStatement ps = cnx.prepareStatement(
                    "SELECT COALESCE(MAX(numero_version),0)+1 FROM programme_versions WHERE programme_id=?")) {
                ps.setInt(1, programmeId);
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    numero = rs.getInt(1);
                }
            }
            int versionId;
            try (PreparedStatement ps = cnx.prepareStatement(
                    "INSERT INTO programme_versions(programme_id,numero_version,note_coach,auteur_coach_id) "
                            + "VALUES(?,?,?,?)", Statement.RETURN_GENERATED_KEYS)) {
                ps.setInt(1, programmeId);
                ps.setInt(2, numero);
                ps.setString(3, noteCoach);
                ps.setInt(4, coachId);
                ps.executeUpdate();
                versionId = cleGeneree(ps);
            }
            int ordreExercice = 0;
            for (int ordre = 0; ordre < entrainements.size(); ordre++) {
                ParcoursMembre.EntrainementDraft entrainement = entrainements.get(ordre);
                int entrainementId;
                try (PreparedStatement ps = cnx.prepareStatement(
                        "INSERT INTO programme_entrainements(programme_version_id,titre,ordre) "
                                + "VALUES(?,?,?)", Statement.RETURN_GENERATED_KEYS)) {
                    ps.setInt(1, versionId);
                    ps.setString(2, entrainement.titre().trim());
                    ps.setInt(3, ordre + 1);
                    ps.executeUpdate();
                    entrainementId = cleGeneree(ps);
                }
                for (int index = 0; index < entrainement.prescriptions().size(); index++) {
                    insererPrescription(cnx, versionId, entrainementId, ++ordreExercice,
                            entrainement.prescriptions().get(index));
                }
            }
            try (PreparedStatement ps = cnx.prepareStatement(
                    "UPDATE programmes SET version_active_id=?,statut='PUBLISHED' WHERE id=?")) {
                ps.setInt(1, versionId);
                ps.setInt(2, programmeId);
                ps.executeUpdate();
            }
            notifierMembre(cnx, membreId, "Nouveau programme",
                    "Une nouvelle version de votre programme est disponible.");
            return versionId;
        });
    }

    /** Démarre son propre entraînement depuis une version publiée. */
    public int demarrerEntrainement(int programmeVersionId) {
        return demarrerEntrainement(programmeVersionId, 0);
    }

    /** Démarre un entraînement précis de la version publiée du membre connecté. */
    public int demarrerEntrainement(int programmeVersionId, int programmeEntrainementId) {
        AuthorizationService.exiger(Permission.WORKOUT_START);
        int membreId = resolveMembreCourant();
        return TransactionManager.executer(cnx -> {
            int numeroVersion;
            String titre;
            try (PreparedStatement ps = cnx.prepareStatement(
                    "SELECT p.id,p.titre,p.membre_id,p.statut,pv.numero_version "
                            + "FROM programme_versions pv JOIN programmes p ON p.id=pv.programme_id "
                            + "WHERE pv.id=? AND p.version_active_id=pv.id FOR UPDATE")) {
                ps.setInt(1, programmeVersionId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        throw new NotFoundException("Version du programme introuvable.");
                    }
                    titre = rs.getString("titre");
                    numeroVersion = rs.getInt("numero_version");
                    if (rs.getInt("membre_id") != membreId) {
                        throw new AuthorizationException("Cette prescription ne vous appartient pas.");
                    }
                    if (!StatutProgramme.PUBLISHED.name().equals(rs.getString("statut"))) {
                        throw new ConflictException("Seul un programme publié peut être exécuté.");
                    }
                }
            }
            if (programmeEntrainementId > 0) {
                try (PreparedStatement ps = cnx.prepareStatement(
                        "SELECT id FROM programme_entrainements "
                                + "WHERE id=? AND programme_version_id=? FOR UPDATE")) {
                    ps.setInt(1, programmeEntrainementId);
                    ps.setInt(2, programmeVersionId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            throw new AuthorizationException(
                                    "Cet entraînement ne fait pas partie de votre programme.");
                        }
                    }
                }
                try (PreparedStatement ps = cnx.prepareStatement(
                        "SELECT 1 FROM entrainements WHERE membre_id=? AND programme_entrainement_id=? "
                                    + "AND statut='IN_PROGRESS' LIMIT 1 FOR UPDATE")) {
                    ps.setInt(1, membreId);
                    ps.setInt(2, programmeEntrainementId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            throw new ConflictException("Cet entraînement est déjà en cours.");
                        }
                    }
                }
            }
            int entrainementId;
            try (PreparedStatement ps = cnx.prepareStatement(
                    "INSERT INTO entrainements(membre_id,programme_version_id,titre_snapshot,"
                            + "numero_version_snapshot,programme_entrainement_id) VALUES(?,?,?,?,?)",
                    Statement.RETURN_GENERATED_KEYS)) {
                ps.setInt(1, membreId);
                ps.setInt(2, programmeVersionId);
                ps.setString(3, titre);
                ps.setInt(4, numeroVersion);
                if (programmeEntrainementId == 0) {
                    ps.setNull(5, Types.INTEGER);
                } else {
                    ps.setInt(5, programmeEntrainementId);
                }
                ps.executeUpdate();
                entrainementId = cleGeneree(ps);
            }
            String snapshotSql = "INSERT INTO entrainement_exercices(entrainement_id,exercice_id,"
                    + "exercice_nom_snapshot,prescription_snapshot) "
                    + "SELECT ?,pe.exercice_id,e.nom,JSON_OBJECT('consigne',pe.consigne,'series',pe.series,"
                    + "'repetitions',pe.repetitions,'charge',pe.charge,'uniteCharge',pe.unite_charge,"
                    + "'reposSecondes',pe.repos_secondes,'codeMetrique',pe.code_metrique,"
                    + "'uniteMetrique',pe.unite_metrique) FROM prescriptions_exercices pe "
                    + "JOIN exercices e ON e.id=pe.exercice_id WHERE pe.programme_version_id=? "
                    + (programmeEntrainementId == 0 ? "" : "AND pe.programme_entrainement_id=? ")
                    + "ORDER BY pe.ordre";
            try (PreparedStatement ps = cnx.prepareStatement(snapshotSql)) {
                ps.setInt(1, entrainementId);
                ps.setInt(2, programmeVersionId);
                if (programmeEntrainementId > 0) {
                    ps.setInt(3, programmeEntrainementId);
                }
                if (ps.executeUpdate() == 0) {
                    throw new ConflictException("La version publiée ne contient aucun exercice.");
                }
            }
            return entrainementId;
        });
    }

    /** Déclare l'exécution d'un exercice sans enregistrer de performance coach. */
    public void declarerExerciceEffectue(int entrainementExerciceId, Integer repetitions,
                                         BigDecimal charge, String note) {
        AuthorizationService.exiger(Permission.WORKOUT_UPDATE);
        if (repetitions != null && repetitions < 0 || charge != null && charge.signum() < 0) {
            throw new ValidationException("Les valeurs d'exécution ne peuvent pas être négatives.");
        }
        TransactionManager.executer(cnx -> {
            int membreId = membreExercice(cnx, entrainementExerciceId);
            exigerProprietaireOuCoachAffecte(cnx, membreId);
            try (PreparedStatement ps = cnx.prepareStatement(
                    "UPDATE entrainement_exercices ee JOIN entrainements e ON e.id=ee.entrainement_id "
                            + "SET ee.repetitions_effectuees=?,ee.charge_effectuee=?,ee.note=? "
                            + "WHERE ee.id=? AND e.statut='IN_PROGRESS'")) {
                setNullableInt(ps, 1, repetitions);
                ps.setBigDecimal(2, charge);
                ps.setString(3, note);
                ps.setInt(4, entrainementExerciceId);
                if (ps.executeUpdate() != 1) {
                    throw new ConflictException("Cet exercice n'est pas modifiable.");
                }
            }
            return null;
        });
    }

    /** Termine ou annule un entraînement après contrôle de périmètre et transition. */
    public void terminerEntrainement(int entrainementId, StatutEntrainement suivant, String note) {
        AuthorizationService.exiger(Permission.WORKOUT_COMPLETE);
        if (suivant != StatutEntrainement.COMPLETED && suivant != StatutEntrainement.CANCELLED) {
            throw new ValidationException("Le statut demandé n'est pas une fin d'entraînement.");
        }
        TransactionManager.executer(cnx -> {
            int membreId;
            StatutEntrainement actuel;
            try (PreparedStatement ps = cnx.prepareStatement(
                    "SELECT membre_id,statut FROM entrainements WHERE id=? FOR UPDATE")) {
                ps.setInt(1, entrainementId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        throw new NotFoundException("Entraînement introuvable.");
                    }
                    membreId = rs.getInt("membre_id");
                    actuel = enumValue(StatutEntrainement.class, rs.getString("statut"));
                }
            }
            exigerProprietaireOuCoachAffecte(cnx, membreId);
            TransitionsParcours.exiger(actuel, suivant);
            try (PreparedStatement ps = cnx.prepareStatement(
                    "UPDATE entrainements SET statut=?,termine_le=CURRENT_TIMESTAMP,note_membre=? WHERE id=?")) {
                ps.setString(1, suivant.name());
                ps.setString(2, note);
                ps.setInt(3, entrainementId);
                ps.executeUpdate();
            }
            return null;
        });
    }

    /** Performance officiellement enregistrée par un coach affecté uniquement. */
    public int enregistrerPerformance(int entrainementExerciceId, String codeMetrique,
                                     BigDecimal valeur, Boolean valeurBinaire, String unite) {
        AuthorizationService.exiger(Permission.PERFORMANCE_CREATE);
        exigerTexte(codeMetrique, "Le code de métrique est obligatoire.");
        if ((valeur == null) == (valeurBinaire == null)
                || valeur != null && valeur.signum() < 0) {
            throw new ValidationException("Une seule valeur numérique ou binaire doit être fournie.");
        }
        return TransactionManager.executer(cnx -> {
            int membreId = membreExercice(cnx, entrainementExerciceId);
            int exerciceId = exerciceIdDeEntrainementExercice(cnx, entrainementExerciceId);
            int coachId = exigerCoachAffecte(cnx, membreId);
            if (!metriquePrescrite(cnx, entrainementExerciceId, codeMetrique.trim())) {
                throw new ValidationException("Cette métrique n'est pas associée à l'exercice prescrit.");
            }
            // Les objectifs déjà atteints AVANT cette mesure : seuls ceux qui
            // basculent maintenant déclenchent une notification au coach.
            List<Integer> objectifsSuivis = objectifsActifsConcernes(cnx, membreId,
                    codeMetrique.trim(), exerciceId);
            List<Integer> dejaAtteints = new ArrayList<>();
            for (int objectifId : objectifsSuivis) {
                if (objectifAtteint(cnx, objectifId, membreId)) {
                    dejaAtteints.add(objectifId);
                }
            }
            try (PreparedStatement ps = cnx.prepareStatement(
                    "INSERT INTO performances(entrainement_exercice_id,coach_id,source,"
                            + "statut_validation,code_metrique,valeur,valeur_binaire,unite,"
                            + "valide_le,valide_par_utilisateur_id) VALUES(?,?,?,?,?,?,?,?,?,?)",
                    Statement.RETURN_GENERATED_KEYS)) {
                ps.setInt(1, entrainementExerciceId);
                ps.setInt(2, coachId);
                ps.setString(3, SourcePerformance.COACH.name());
                ps.setString(4, StatutValidationPerformance.VALIDE.name());
                ps.setString(5, codeMetrique.trim());
                ps.setBigDecimal(6, valeur);
                if (valeurBinaire == null) {
                    ps.setNull(7, Types.TINYINT);
                } else {
                    ps.setBoolean(7, valeurBinaire);
                }
                ps.setString(8, unite);
                ps.setTimestamp(9, Timestamp.valueOf(LocalDateTime.now()));
                ps.setInt(10, SessionManager.getUtilisateur().id());
                ps.executeUpdate();
                notifierMembre(cnx, membreId, "Nouvelle performance",
                        "Votre coach a enregistré une nouvelle mesure de progression.");
                for (int objectifId : objectifsSuivis) {
                    if (!dejaAtteints.contains(objectifId)
                            && objectifAtteint(cnx, objectifId, membreId)) {
                        notifierCoachObjectifAtteint(cnx, membreId, coachId, objectifId);
                    }
                }
                return cleGeneree(ps);
            }
        });
    }

    /**
     * Auto-saisie d'un membre : la mesure est enregistrée mais ne compte pas
     * avant validation du coach. Aucun statut d'objectif n'est modifié ici.
     */
    public int soumettrePerformance(ParcoursMembre.AutoSaisiePerformance mesure) {
        AuthorizationService.exiger(Permission.PERFORMANCE_SUBMIT);
        if (mesure == null) {
            throw new ValidationException("Aucune mesure à soumettre.");
        }
        return TransactionManager.executer(cnx -> {
            int membreId = resolveMembreDepuisConnexion(cnx);
            if (membreExercice(cnx, mesure.entrainementExerciceId()) != membreId) {
                throw new AuthorizationException("Cet exercice ne vous appartient pas.");
            }
            if (!metriquePrescrite(cnx, mesure.entrainementExerciceId(), mesure.codeMetrique())) {
                throw new ValidationException(
                        "Cette métrique n'est pas associée à un exercice terminé prescrit.");
            }
            if (attenteDejaSoumise(cnx, mesure.entrainementExerciceId(), mesure.codeMetrique())) {
                throw new ConflictException(
                        "Une mesure identique est déjà en attente de validation par votre coach.");
            }
            int cle;
            try (PreparedStatement ps = cnx.prepareStatement(
                    "INSERT INTO performances(entrainement_exercice_id,source,statut_validation,"
                            + "code_metrique,valeur,valeur_binaire,unite,enregistre_le) "
                            + "VALUES(?,?,?,?,?,?,?,?)", Statement.RETURN_GENERATED_KEYS)) {
                ps.setInt(1, mesure.entrainementExerciceId());
                ps.setString(2, SourcePerformance.MEMBRE.name());
                ps.setString(3, StatutValidationPerformance.EN_ATTENTE.name());
                ps.setString(4, mesure.codeMetrique());
                ps.setBigDecimal(5, mesure.valeur());
                if (mesure.valeurBinaire() == null) {
                    ps.setNull(6, Types.TINYINT);
                } else {
                    ps.setBoolean(6, mesure.valeurBinaire());
                }
                ps.setString(7, mesure.unite());
                ps.setTimestamp(8, Timestamp.valueOf(mesure.mesureLe()));
                ps.executeUpdate();
                cle = cleGeneree(ps);
            }
            notifierCoachMesure(cnx, membreId);
            return cle;
        });
    }

    /** Mesures soumises par le membre et encore en attente du coach affecté. */
    public List<ParcoursMembre.Performance> listerPerformancesAValider(int membreId) {
        AuthorizationService.exiger(Permission.PERFORMANCE_VALIDATE);
        return TransactionManager.executer(cnx -> {
            exigerCoachAffecte(cnx, membreId);
            return lirePerformancesAValider(cnx, membreId);
        });
    }

    /**
     * Décision du coach sur une auto-saisie. Un refus demande un motif : le
     * membre doit comprendre pourquoi sa mesure n'a pas été retenue.
     */
    public void validerPerformance(int performanceId, boolean accepter, String commentaire) {
        AuthorizationService.exiger(Permission.PERFORMANCE_VALIDATE);
        String motif = commentaire == null || commentaire.isBlank()
                ? null : commentaire.trim();
        if (!accepter && motif == null) {
            throw new ValidationException("Indiquez le motif du refus.");
        }
        TransactionManager.executer(cnx -> {
            int coachId = coachCourant(cnx);
            int membreId = membrePerformance(cnx, performanceId);
            exigerCoachAffecte(cnx, membreId);
            if (statutPerformance(cnx, performanceId)
                    != StatutValidationPerformance.EN_ATTENTE) {
                throw new ConflictException("Cette mesure a déjà été examinée.");
            }
            List<Integer> objectifsSuivis = new ArrayList<>();
            List<Integer> dejaAtteints = new ArrayList<>();
            if (accepter) {
                objectifsSuivis.addAll(objectifsConcernesParMesure(cnx, performanceId, membreId));
                for (int objectifId : objectifsSuivis) {
                    if (objectifAtteint(cnx, objectifId, membreId)) {
                        dejaAtteints.add(objectifId);
                    }
                }
            }
            StatutValidationPerformance statut = accepter
                    ? StatutValidationPerformance.VALIDE : StatutValidationPerformance.REFUSEE;
            try (PreparedStatement ps = cnx.prepareStatement(
                    "UPDATE performances SET statut_validation=?,coach_id=?,valide_le=?,"
                            + "valide_par_utilisateur_id=?,commentaire_validation=? "
                            + "WHERE id=? AND statut_validation='EN_ATTENTE'")) {
                ps.setString(1, statut.name());
                if (accepter) {
                    ps.setInt(2, coachId);
                    ps.setTimestamp(3, Timestamp.valueOf(LocalDateTime.now()));
                } else {
                    ps.setNull(2, Types.INTEGER);
                    ps.setNull(3, Types.TIMESTAMP);
                }
                ps.setInt(4, SessionManager.getUtilisateur().id());
                ps.setString(5, motif);
                ps.setInt(6, performanceId);
                if (ps.executeUpdate() != 1) {
                    throw new ConflictException("Cette mesure a déjà été examinée.");
                }
            }
            if (accepter) {
                notifierMembre(cnx, membreId, "Mesure validée",
                        "Votre coach a validé une mesure que vous avez déclarée.");
                for (int objectifId : objectifsSuivis) {
                    if (!dejaAtteints.contains(objectifId)
                            && objectifAtteint(cnx, objectifId, membreId)) {
                        notifierCoachObjectifAtteint(cnx, membreId, coachId, objectifId);
                    }
                }
            } else {
                notifierMembre(cnx, membreId, "Mesure non retenue",
                        "Votre coach n'a pas validé une mesure. Motif : " + motif);
            }
            return null;
        });
    }

    /** Crée un objectif coach et son premier événement d'historique. */
    public int creerObjectif(int membreId, ParcoursMembre.ObjectifDraft draft, int programmeId) {
        AuthorizationService.exiger(Permission.PROGRESS_CREATE);
        if (draft == null) {
            throw new ValidationException("L'objectif est obligatoire.");
        }
        validerObjectif(draft);
        return TransactionManager.executer(cnx -> creerObjectif(cnx, membreId, draft, programmeId));
    }

    private int creerObjectif(Connection cnx, int membreId, ParcoursMembre.ObjectifDraft draft,
                              int programmeId)
            throws SQLException {
        int coachId = exigerCoachAffecte(cnx, membreId);
        exigerProgrammePourObjectif(cnx, membreId, programmeId, draft.codeMetrique());
        Integer exerciceId = draft.exercice() == null || draft.exercice().isBlank()
                ? null : trouverOuCreerExercice(cnx, draft.exercice(), draft.unite());
        int id;
        try (PreparedStatement ps = cnx.prepareStatement(
                "INSERT INTO objectifs(membre_id,coach_id,titre,description,mesurable,direction,"
                        + "code_metrique,unite,cible,cible_binaire,exercice_id,programme_id,debut,echeance) "
                        + "VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?)", Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, membreId);
            ps.setInt(2, coachId);
            ps.setString(3, draft.titre().trim());
            ps.setString(4, draft.description());
            ps.setBoolean(5, draft.mesurable());
            ps.setString(6, draft.direction().name());
            ps.setString(7, draft.mesurable() ? draft.codeMetrique().trim() : null);
            ps.setString(8, draft.mesurable() ? draft.unite() : null);
            ps.setBigDecimal(9, draft.mesurable() ? draft.cible() : null);
            if (!draft.mesurable() || draft.cibleBinaire() == null) {
                ps.setNull(10, Types.TINYINT);
            } else {
                ps.setBoolean(10, draft.cibleBinaire());
            }
            if (exerciceId == null) {
                ps.setNull(11, Types.INTEGER);
            } else {
                ps.setInt(11, exerciceId);
            }
            ps.setInt(12, programmeId);
            ps.setObject(13, draft.debut());
            ps.setObject(14, draft.echeance());
            ps.executeUpdate();
            id = cleGeneree(ps);
        }
        insererHistoriqueObjectif(cnx, id, null, StatutObjectif.ACTIVE,
                SessionManager.getUtilisateur().id(), "Objectif créé");
        notifierMembre(cnx, membreId, "Nouvel objectif",
                "Votre coach a formalisé un nouvel objectif.");
        return id;
    }

    public int proposerObjectif(String titre, String description, LocalDate echeance) {
        AuthorizationService.exiger(Permission.OBJECTIVE_PROPOSE);
        exigerTexte(titre, "Le titre de l'objectif est obligatoire.");
        if (titre.trim().length() > 120 || description != null && description.length() > 2000
                || echeance != null && echeance.isBefore(LocalDate.now())) {
            throw new ValidationException("Vérifiez le titre, la description et l'échéance proposée.");
        }
        int membreId = resolveMembreCourant();
        return TransactionManager.executer(cnx -> {
            String objectifProfil;
            try (PreparedStatement ps = cnx.prepareStatement(
                    "SELECT objectif FROM membres WHERE id=? FOR UPDATE")) {
                ps.setInt(1, membreId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        throw new NotFoundException("Fiche adhérent introuvable.");
                    }
                    ObjectifAdherent choix = ObjectifAdherent.depuis(rs.getString("objectif"));
                    objectifProfil = choix == null ? null : choix.name();
                }
            }
            try (PreparedStatement ps = cnx.prepareStatement(
                    "INSERT INTO propositions_objectifs(membre_id,titre,description,echeance,objectif_profil) "
                            + "VALUES(?,?,?,?,?)", Statement.RETURN_GENERATED_KEYS)) {
                ps.setInt(1, membreId);
                ps.setString(2, titre.trim());
                ps.setString(3, description);
                ps.setObject(4, echeance);
                ps.setString(5, objectifProfil);
                ps.executeUpdate();
                return cleGeneree(ps);
            }
        });
    }

    public List<ParcoursMembre.PropositionObjectif> lireMesPropositionsObjectifs() {
        AuthorizationService.exiger(Permission.PROGRESS_READ);
        int membreId = resolveMembreCourant();
        return lirePropositionsObjectifs(membreId);
    }

    public List<ParcoursMembre.PropositionObjectif> listerPropositionsObjectifsCoach(int membreId) {
        AuthorizationService.exiger(Permission.MEMBER_READ);
        return TransactionManager.executer(cnx -> {
            exigerCoachAffecte(cnx, membreId);
            return lirePropositionsObjectifs(cnx, membreId);
        });
    }

    public int accepterPropositionObjectif(int propositionId, ParcoursMembre.ObjectifDraft objectif,
                                          int programmeId) {
        AuthorizationService.exiger(Permission.PROGRESS_CREATE);
        if (objectif == null) {
            throw new ValidationException("L'objectif formalisé est obligatoire.");
        }
        validerObjectif(objectif);
        return TransactionManager.executer(cnx -> {
            int membreId = membrePropositionEnAttente(cnx, propositionId);
            exigerCoachAffecte(cnx, membreId);
            int objectifId = creerObjectif(cnx, membreId, objectif, programmeId);
            try (PreparedStatement ps = cnx.prepareStatement(
                    "UPDATE propositions_objectifs SET statut='ACCEPTED',objectif_id=?,traite_le=CURRENT_TIMESTAMP "
                            + "WHERE id=? AND statut='PENDING'")) {
                ps.setInt(1, objectifId);
                ps.setInt(2, propositionId);
                if (ps.executeUpdate() != 1) {
                    throw new ConflictException("Cette proposition a déjà été traitée.");
                }
            }
            return objectifId;
        });
    }

    public void refuserPropositionObjectif(int propositionId, String commentaire) {
        AuthorizationService.exiger(Permission.PROGRESS_CREATE);
        if (commentaire != null && commentaire.length() > 500) {
            throw new ValidationException("Le commentaire ne peut pas dépasser 500 caractères.");
        }
        TransactionManager.executer(cnx -> {
            int membreId = membrePropositionEnAttente(cnx, propositionId);
            exigerCoachAffecte(cnx, membreId);
            try (PreparedStatement ps = cnx.prepareStatement(
                    "UPDATE propositions_objectifs SET statut='DECLINED',commentaire_coach=?,"
                            + "traite_le=CURRENT_TIMESTAMP WHERE id=? AND statut='PENDING'")) {
                ps.setString(1, commentaire);
                ps.setInt(2, propositionId);
                if (ps.executeUpdate() != 1) {
                    throw new ConflictException("Cette proposition a déjà été traitée.");
                }
            }
            notifierMembre(cnx, membreId, "Proposition d'objectif examinée",
                    commentaire == null || commentaire.isBlank()
                            ? "Votre coach a examiné votre proposition d'objectif."
                            : commentaire);
            return null;
        });
    }

    private int membrePropositionEnAttente(Connection cnx, int propositionId) throws SQLException {
        try (PreparedStatement ps = cnx.prepareStatement(
                "SELECT membre_id,statut FROM propositions_objectifs WHERE id=? FOR UPDATE")) {
            ps.setInt(1, propositionId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new NotFoundException("Proposition d'objectif introuvable.");
                }
                if (!"PENDING".equals(rs.getString("statut"))) {
                    throw new ConflictException("Cette proposition a déjà été traitée.");
                }
                return rs.getInt("membre_id");
            }
        }
    }

    private List<ParcoursMembre.PropositionObjectif> lirePropositionsObjectifs(int membreId) {
        return avecConnexion(cnx -> lirePropositionsObjectifs(cnx, membreId));
    }

    private List<ParcoursMembre.PropositionObjectif> lirePropositionsObjectifs(
            Connection cnx, int membreId) throws SQLException {
        List<ParcoursMembre.PropositionObjectif> propositions = new ArrayList<>();
        try (PreparedStatement ps = cnx.prepareStatement(
                "SELECT id,titre,description,objectif_profil,echeance,statut,objectif_id,"
                        + "commentaire_coach,cree_le "
                        + "FROM propositions_objectifs WHERE membre_id=? ORDER BY cree_le DESC")) {
            ps.setInt(1, membreId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    propositions.add(new ParcoursMembre.PropositionObjectif(rs.getInt("id"),
                            rs.getString("titre"), rs.getString("description"), rs.getString("objectif_profil"),
                            rs.getDate("echeance") == null ? null : rs.getDate("echeance").toLocalDate(),
                            rs.getString("statut"), nullableInt(rs, "objectif_id"),
                            rs.getString("commentaire_coach"),
                            localDateTime(rs.getTimestamp("cree_le"))));
                }
            }
        }
        return List.copyOf(propositions);
    }

    /** Transition d'objectif coach validée et historisée atomiquement. */
    public void changerStatutObjectif(int objectifId, StatutObjectif suivant, String commentaire) {
        AuthorizationService.exiger(Permission.PROGRESS_CREATE);
        if (suivant == null) {
            throw new ValidationException("Le statut cible est obligatoire.");
        }
        TransactionManager.executer(cnx -> {
            int membreId;
            StatutObjectif actuel;
            int coachProprietaireId;
            try (PreparedStatement ps = cnx.prepareStatement(
                    "SELECT membre_id,statut,coach_id FROM objectifs WHERE id=? FOR UPDATE")) {
                ps.setInt(1, objectifId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        throw new NotFoundException("Objectif introuvable.");
                    }
                    membreId = rs.getInt("membre_id");
                    actuel = enumValue(StatutObjectif.class, rs.getString("statut"));
                    coachProprietaireId = rs.getInt("coach_id");
                }
            }
            int coachCourant = exigerCoachAffecte(cnx, membreId);
            if (coachCourant != coachProprietaireId) {
                throw new AuthorizationException("Seul le coach propriétaire peut modifier cet objectif.");
            }
            TransitionsParcours.exiger(actuel, suivant);
            if (suivant == StatutObjectif.ACHIEVED && objectifMesurable(cnx, objectifId)
                    && !objectifAtteint(cnx, objectifId, membreId)) {
                throw new ConflictException(
                        "La cible mesurable n'a pas encore été atteinte par une performance enregistrée.");
            }
            try (PreparedStatement ps = cnx.prepareStatement(
                    "UPDATE objectifs SET statut=? WHERE id=?")) {
                ps.setString(1, suivant.name());
                ps.setInt(2, objectifId);
                ps.executeUpdate();
            }
            insererHistoriqueObjectif(cnx, objectifId, actuel, suivant,
                    SessionManager.getUtilisateur().id(), commentaire);
            notifierMembre(cnx, membreId, "Objectif mis à jour",
                    "Le statut d'un de vos objectifs a été modifié.");
            return null;
        });
    }

    /** Etat de l'abonnement au moment du pointage. */
    public enum EtatAbonnement {
        /** Abonnement en cours de validite aujourd'hui. */
        ACTIF,
        /** Un abonnement existe, mais il est expire ou non actif. */
        EXPIRE,
        /** Aucun abonnement n'est rattache a l'adherent. */
        AUCUN
    }

    /**
     * Resultat d'un pointage : dit au comptoir ce qui vient de se passer
     * sans avoir a relire la base.
     *
     * @param presenceId      identifiant cree, ou celui de la presence
     *                        existante si {@code dejaPresent} vaut vrai
     * @param dejaPresent     une presence existait deja aujourd'hui
     * @param dejaLe          heure de cette presence existante, sinon null
     * @param abonnement      etat de l'abonnement au moment du scan
     * @param finAbonnement   date de fin du dernier abonnement, si connue
     */
    public record ResultatPresence(int presenceId, boolean dejaPresent,
                                   LocalDateTime dejaLe, EtatAbonnement abonnement,
                                   LocalDate finAbonnement) {
    }

    /**
     * Presence physique: réception autorisée; un coach doit être affecté.
     *
     * <p>Une presence n'est jamais enregistree deux fois le meme jour : le
     * second scan renvoie la presence existante ({@code dejaPresent}) au lieu
     * de creer un doublon. L'abonnement est lu dans la meme transaction pour
     * que le comptoir affiche un etat fiable, sans requete supplementaire.</p>
     */
    public ResultatPresence enregistrerPresence(int membreId, String source, String note) {
        AuthorizationService.exiger(Permission.ATTENDANCE_CREATE);
        if (source != null && source.length() > 20 || note != null && note.length() > 255) {
            throw new ValidationException("La source ou la note de présence dépasse la longueur autorisée.");
        }
        return TransactionManager.executer(cnx -> {
            if (SessionManager.getRole() == Role.COACH) {
                exigerCoachAffecte(cnx, membreId);
            }
            exigerMembreExiste(cnx, membreId);

            AbonnementActuel abonnement = lireAbonnement(cnx, membreId);

            Integer dejaId = null;
            LocalDateTime dejaLe = null;
            try (PreparedStatement ps = cnx.prepareStatement(
                    "SELECT id,present_le FROM presences_physiques "
                            + "WHERE membre_id=? AND DATE(present_le)=CURDATE() "
                            + "ORDER BY present_le DESC LIMIT 1")) {
                ps.setInt(1, membreId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        dejaId = rs.getInt("id");
                        Timestamp existant = rs.getTimestamp("present_le");
                        dejaLe = existant == null ? null : existant.toLocalDateTime();
                    }
                }
            }
            if (dejaId != null) {
                return new ResultatPresence(dejaId, true, dejaLe,
                        abonnement.etat(), abonnement.fin());
            }

            try (PreparedStatement ps = cnx.prepareStatement(
                    "INSERT INTO presences_physiques(membre_id,enregistre_par_utilisateur_id,source,note) "
                            + "VALUES(?,?,?,?)", Statement.RETURN_GENERATED_KEYS)) {
                ps.setInt(1, membreId);
                ps.setInt(2, SessionManager.getUtilisateur().id());
                ps.setString(3, source == null || source.isBlank() ? "ACCUEIL" : source.trim());
                ps.setString(4, note);
                ps.executeUpdate();
                return new ResultatPresence(cleGeneree(ps), false, null,
                        abonnement.etat(), abonnement.fin());
            }
        });
    }

    /** Etat de l'abonnement et date de fin utile au message du comptoir. */
    private record AbonnementActuel(EtatAbonnement etat, LocalDate fin) {
    }

    /**
     * Lit l'abonnement en une seule requete. Un adherent peut avoir plusieurs
     * lignes : on privilegie celle qui est reellement active aujourd'hui,
     * sinon on rend la date de fin la plus recente pour expliquer le refus.
     */
    private AbonnementActuel lireAbonnement(Connection cnx, int membreId) throws SQLException {
        String sql = "SELECT MAX(date_fin) AS derniere, "
                + "MAX(CASE WHEN UPPER(statut)='ACTIF' AND date_fin>=CURDATE() "
                + "THEN date_fin END) AS active "
                + "FROM abonnements WHERE membre_id=?";
        try (PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setInt(1, membreId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return new AbonnementActuel(EtatAbonnement.AUCUN, null);
                }
                java.sql.Date derniere = rs.getDate("derniere");
                java.sql.Date active = rs.getDate("active");
                if (active != null) {
                    return new AbonnementActuel(EtatAbonnement.ACTIF, active.toLocalDate());
                }
                if (derniere != null) {
                    return new AbonnementActuel(EtatAbonnement.EXPIRE, derniere.toLocalDate());
                }
                return new AbonnementActuel(EtatAbonnement.AUCUN, null);
            }
        }
    }

    /** Association explicite administrateur-compte coach; aucun lien implicite. */
    public void associerCompteCoach(int utilisateurId, int coachId) {
        AuthorizationService.exiger(Permission.COACH_ACCOUNT_LINK);
        TransactionManager.executer(cnx -> {
            try (PreparedStatement ps = cnx.prepareStatement(
                    "SELECT type FROM utilisateurs WHERE id=?")) {
                ps.setInt(1, utilisateurId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        throw new NotFoundException("Compte utilisateur introuvable.");
                    }
                    if (!Role.COACH.name().equals(rs.getString("type"))) {
                        throw new ValidationException("Seul un compte de rôle COACH peut être associé.");
                    }
                }
            }
            exigerCoachExiste(cnx, coachId);
            try (PreparedStatement ps = cnx.prepareStatement(
                    "INSERT INTO coach_utilisateurs(coach_id,utilisateur_id) VALUES(?,?)")) {
                ps.setInt(1, coachId);
                ps.setInt(2, utilisateurId);
                try {
                    ps.executeUpdate();
                } catch (SQLException e) {
                    throw new ConflictException("Ce compte ou ce coach est déjà associé.");
                }
            }
            return null;
        });
    }

    /** Affectation d'un coach à un membre, réservée à l'administrateur. */
    public void affecterCoach(int coachId, int membreId) {
        AuthorizationService.exiger(Permission.COACH_ASSIGN);
        TransactionManager.executer(cnx -> {
            exigerCoachExiste(cnx, coachId);
            exigerMembreExiste(cnx, membreId);
            try (PreparedStatement ps = cnx.prepareStatement(
                    "INSERT INTO coach_membres(coach_id,membre_id,actif) VALUES(?,?,1) "
                            + "ON DUPLICATE KEY UPDATE actif=1,affecte_le=CURRENT_TIMESTAMP")) {
                ps.setInt(1, coachId);
                ps.setInt(2, membreId);
                ps.executeUpdate();
            }
            return null;
        });
    }

    /** Retire l'accès sans supprimer l'historique d'affectation. */
    public void retirerAffectationCoach(int coachId, int membreId) {
        AuthorizationService.exiger(Permission.COACH_ASSIGN);
        executerTransaction(cnx -> {
            try (PreparedStatement ps = cnx.prepareStatement(
                    "UPDATE coach_membres SET actif=0 WHERE coach_id=? AND membre_id=?")) {
                ps.setInt(1, coachId);
                ps.setInt(2, membreId);
                if (ps.executeUpdate() != 1) {
                    throw new NotFoundException("Affectation introuvable.");
                }
            }
            return null;
        });
    }

    /** Archive un programme sans altérer les versions et exécutions passées. */
    public void archiverProgramme(int programmeId) {
        AuthorizationService.exiger(Permission.PROGRAM_UPDATE);
        TransactionManager.executer(cnx -> {
            int membreId;
            StatutProgramme actuel;
            try (PreparedStatement ps = cnx.prepareStatement(
                    "SELECT membre_id,statut FROM programmes WHERE id=? FOR UPDATE")) {
                ps.setInt(1, programmeId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        throw new NotFoundException("Programme introuvable.");
                    }
                    membreId = rs.getInt("membre_id");
                    actuel = enumValue(StatutProgramme.class, rs.getString("statut"));
                }
            }
            exigerCoachAffecte(cnx, membreId);
            TransitionsParcours.exiger(actuel, StatutProgramme.ARCHIVED);
            try (PreparedStatement ps = cnx.prepareStatement(
                    "UPDATE programmes SET statut='ARCHIVED' WHERE id=?")) {
                ps.setInt(1, programmeId);
                ps.executeUpdate();
            }
            return null;
        });
    }

    /** Marque comme lue une notification appartenant au membre connecté. */
    public void marquerNotificationLue(int notificationId) {
        AuthorizationService.exiger(Permission.PROGRAM_READ);
        int membreId = resolveMembreCourant();
        String numeroMembre = MemberIdentity.numeroMembreCourant();
        TransactionManager.executer(cnx -> {
            try (PreparedStatement ps = cnx.prepareStatement(
                    "UPDATE notifications n JOIN membres m ON m.id=n.membre_id "
                            + "JOIN utilisateurs u ON u.id=n.utilisateur_id "
                            + "AND BINARY u.numero_membre=BINARY m.numero_membre "
                            + "SET n.lue_le=CURRENT_TIMESTAMP "
                            + "WHERE n.id=? AND n.membre_id=? "
                            + "AND BINARY m.numero_membre=BINARY ? AND n.lue_le IS NULL")) {
                ps.setInt(1, notificationId);
                ps.setInt(2, membreId);
                ps.setString(3, numeroMembre);
                if (ps.executeUpdate() != 1) {
                    throw new NotFoundException("Notification non lue introuvable dans votre dossier.");
                }
            }
            return null;
        });
    }

    private ParcoursMembre.Dossier lireDossierMembre(int membreId) {
        return avecConnexion(cnx -> lireDossierMembre(cnx, membreId));
    }

    private ParcoursMembre.Dossier lireDossierMembre(Connection cnx, int membreId) throws SQLException {
        String numero;
        String objectifProfil;
        try (PreparedStatement ps = cnx.prepareStatement(
                "SELECT numero_membre,objectif FROM membres WHERE id=?")) {
            ps.setInt(1, membreId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new NotFoundException("Membre introuvable.");
                }
                numero = rs.getString(1);
                objectifProfil = rs.getString("objectif");
            }
        }
        return new ParcoursMembre.Dossier(numero, objectifProfil, lireProgrammeActuel(cnx, membreId),
                lireEntrainements(cnx, membreId), lireObjectifs(cnx, membreId),
                lirePerformances(cnx, membreId), lireNotifications(cnx, membreId),
                lirePresences(cnx, membreId), lireHistoriqueObjectifs(cnx, membreId));
    }

    private ParcoursMembre.Programme lireProgrammeActuel(Connection cnx, int membreId) throws SQLException {
        try (PreparedStatement ps = cnx.prepareStatement(
                "SELECT p.id,p.titre,p.description,p.statut,pv.numero_version,pv.cree_le,"
                        + "CONCAT(c.prenom,' ',c.nom) AS nom_coach,pv.id AS version_id "
                        + "FROM programmes p LEFT JOIN programme_versions pv ON pv.id=p.version_active_id "
                        + "LEFT JOIN coachs c ON c.id=p.coach_id "
                        + "WHERE p.membre_id=? AND p.statut='PUBLISHED' ORDER BY pv.cree_le DESC LIMIT 1")) {
            ps.setInt(1, membreId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                int versionId = rs.getInt("version_id");
                return new ParcoursMembre.Programme(rs.getInt("id"), rs.getString("titre"),
                        rs.getString("description"), enumValue(StatutProgramme.class, rs.getString("statut")),
                                rs.getInt("numero_version"), versionId,
                                localDateTime(rs.getTimestamp("cree_le")),
                                rs.getString("nom_coach"), lireEntrainementsProgramme(cnx, versionId));
            }
        }
    }

    private List<ParcoursMembre.EntrainementPlan> lireEntrainementsProgramme(
            Connection cnx, int versionId) throws SQLException {
        List<ParcoursMembre.EntrainementPlan> resultat = new ArrayList<>();
        try (PreparedStatement ps = cnx.prepareStatement(
                        "SELECT id,titre,ordre FROM programme_entrainements "
                                + "WHERE programme_version_id=? ORDER BY ordre")) {
            ps.setInt(1, versionId);
            try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            int id = rs.getInt("id");
                            resultat.add(new ParcoursMembre.EntrainementPlan(id, rs.getString("titre"),
                                    rs.getInt("ordre"), lirePrescriptions(cnx, id)));
                        }
            }
        }
        return List.copyOf(resultat);
    }

    private List<ParcoursMembre.Prescription> lirePrescriptions(Connection cnx, int entrainementId)
            throws SQLException {
        List<ParcoursMembre.Prescription> resultat = new ArrayList<>();
        try (PreparedStatement ps = cnx.prepareStatement(
                        "SELECT pe.id,e.nom,pe.consigne,pe.series,pe.repetitions,pe.charge,pe.unite_charge,"
                                + "pe.repos_secondes,pe.code_metrique,pe.unite_metrique,pe.ordre "
                        + "FROM prescriptions_exercices pe JOIN exercices e ON e.id=pe.exercice_id "
                                + "WHERE pe.programme_entrainement_id=? ORDER BY pe.ordre")) {
            ps.setInt(1, entrainementId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    resultat.add(new ParcoursMembre.Prescription(rs.getInt("id"), rs.getString("nom"),
                            rs.getString("consigne"), nullableInt(rs, "series"),
                            nullableInt(rs, "repetitions"), rs.getBigDecimal("charge"),
                            rs.getString("unite_charge"), nullableInt(rs, "repos_secondes"),
                            rs.getString("code_metrique"), rs.getString("unite_metrique"), rs.getInt("ordre")));
                }
            }
        }
        return resultat;
    }

    private List<ParcoursMembre.Entrainement> lireEntrainements(Connection cnx, int membreId)
            throws SQLException {
        // 1) Les séances, bornées : l'écran n'a pas besoin de tout l'historique.
        record Ligne(int id, String programme, int version, int planId, String titrePlan,
                     StatutEntrainement statut, LocalDateTime commence, LocalDateTime termine,
                     String note) {
        }
        List<Ligne> lignes = new ArrayList<>();
        try (PreparedStatement ps = cnx.prepareStatement(
                "SELECT e.id,e.titre_snapshot,e.numero_version_snapshot,e.programme_entrainement_id,"
                        + "pe.titre AS titre_entrainement,e.statut,e.commence_le,e.termine_le,e.note_membre "
                        + "FROM entrainements e LEFT JOIN programme_entrainements pe "
                        + "ON pe.id=e.programme_entrainement_id "
                        + "WHERE e.membre_id=? ORDER BY e.commence_le DESC,e.id DESC LIMIT 200")) {
            ps.setInt(1, membreId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    lignes.add(new Ligne(rs.getInt("id"), rs.getString("titre_snapshot"),
                            rs.getInt("numero_version_snapshot"), rs.getInt("programme_entrainement_id"),
                            rs.getString("titre_entrainement"),
                            enumValue(StatutEntrainement.class, rs.getString("statut")),
                            localDateTime(rs.getTimestamp("commence_le")),
                            localDateTime(rs.getTimestamp("termine_le")), rs.getString("note_membre")));
                }
            }
        }
        if (lignes.isEmpty()) {
            return List.of();
        }

        // 2) Tous les exercices en UNE requête (fin du N+1 : une requête par séance).
        Map<Integer, List<ParcoursMembre.ExerciceEffectue>> parEntrainement = new HashMap<>();
        String marques = String.join(",", Collections.nCopies(lignes.size(), "?"));
        try (PreparedStatement ps = cnx.prepareStatement(
                "SELECT id,entrainement_id,exercice_nom_snapshot,CAST(prescription_snapshot AS CHAR) AS snapshot,"
                        + "JSON_UNQUOTE(JSON_EXTRACT(prescription_snapshot,'$.codeMetrique')) AS code_metrique,"
                        + "JSON_UNQUOTE(JSON_EXTRACT(prescription_snapshot,'$.uniteMetrique')) AS unite_metrique,"
                        + "repetitions_effectuees,charge_effectuee,note FROM entrainement_exercices "
                        + "WHERE entrainement_id IN (" + marques + ") ORDER BY entrainement_id,id")) {
            int index = 1;
            for (Ligne ligne : lignes) {
                ps.setInt(index++, ligne.id());
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    parEntrainement.computeIfAbsent(rs.getInt("entrainement_id"), cle -> new ArrayList<>())
                            .add(new ParcoursMembre.ExerciceEffectue(rs.getInt("id"),
                                    rs.getString("exercice_nom_snapshot"), rs.getString("snapshot"),
                                    nullableInt(rs, "repetitions_effectuees"),
                                    rs.getBigDecimal("charge_effectuee"), rs.getString("note"),
                                    rs.getString("code_metrique"), rs.getString("unite_metrique")));
                }
            }
        }

        List<ParcoursMembre.Entrainement> resultat = new ArrayList<>(lignes.size());
        for (Ligne ligne : lignes) {
            resultat.add(new ParcoursMembre.Entrainement(ligne.id(), ligne.programme(),
                    ligne.version(), ligne.planId(), ligne.titrePlan(), ligne.statut(),
                    ligne.commence(), ligne.termine(), ligne.note(),
                    parEntrainement.getOrDefault(ligne.id(), List.of())));
        }
        return resultat;
    }

    private List<ParcoursMembre.Objectif> lireObjectifs(Connection cnx, int membreId) throws SQLException {
        List<ParcoursMembre.Objectif> resultat = new ArrayList<>();
        String sql = "SELECT o.*,e.nom AS nom_exercice,p.titre AS nom_programme,"
                + "(SELECT COUNT(*) FROM presences_physiques pp "
                + "WHERE pp.membre_id=o.membre_id AND pp.present_le>=o.debut "
                + "AND pp.present_le<DATE_ADD(CASE "
                + "WHEN o.echeance IS NULL OR o.echeance>CURDATE() THEN CURDATE() "
                + "ELSE o.echeance END, INTERVAL 1 DAY)) AS presences_objectif "
                + "FROM objectifs o "
                + "LEFT JOIN exercices e ON e.id=o.exercice_id "
                + "LEFT JOIN programmes p ON p.id=o.programme_id "
                + "WHERE o.membre_id=? "
                + "ORDER BY o.debut DESC,o.id DESC LIMIT 100";
        try (PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setInt(1, membreId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int exerciceId = nullableInt(rs, "exercice_id") == null
                            ? -1 : rs.getInt("exercice_id");
                    DirectionObjectif direction = enumValue(DirectionObjectif.class, rs.getString("direction"));
                    boolean mesurable = rs.getBoolean("mesurable");
                    BigDecimal cible = rs.getBigDecimal("cible");
                    Boolean cibleBinaire = nullableBoolean(rs, "cible_binaire");
                    LocalDate debut = rs.getDate("debut").toLocalDate();
                    LocalDate echeance = rs.getDate("echeance") == null
                            ? null : rs.getDate("echeance").toLocalDate();
                    ValeurProgression actuelle = valeurActuelle(cnx, membreId,
                            rs.getString("code_metrique"), exerciceId, nullableInt(rs, "programme_id"),
                            debut, echeance);
                    List<BigDecimal> valeurs = actuelle.valeur() == null ? List.of() : List.of(actuelle.valeur());
                    List<Boolean> binaires = actuelle.binaire() == null
                            ? List.of() : List.of(actuelle.binaire());
                    ProgressionCalculateur.Resultat progression = ProgressionCalculateur.evaluer(
                            mesurable, direction, cible, cibleBinaire, valeurs, binaires);
                    StatutObjectif statut = enumValue(StatutObjectif.class, rs.getString("statut"));
                    boolean atteint = mesurable ? progression.atteint() : statut == StatutObjectif.ACHIEVED;
                    BigDecimal pourcentage = null;
                    if (mesurable) {
                        if (direction == DirectionObjectif.BINARY) {
                            pourcentage = progression.valeurBinaireActuelle() == null
                                    ? null : (atteint
                                    ? BigDecimal.valueOf(100) : BigDecimal.ZERO);
                        } else {
                            pourcentage = ProgressionCalculateur.pourcentage(direction,
                                    actuelle.depart(), progression.valeurActuelle(), cible);
                        }
                    }
                    LocalDate finPresence = echeance == null || echeance.isAfter(LocalDate.now())
                            ? LocalDate.now() : echeance;
                    int nombrePresences = rs.getInt("presences_objectif");
                    int ciblePresences = ProgressionCalculateur.ciblePresences(debut, finPresence);
                    BigDecimal progressionPresence = ProgressionCalculateur.pourcentagePresences(
                            nombrePresences, ciblePresences);
                    BigDecimal progressionGlobale = mesurable
                            ? ProgressionCalculateur.scoreCombine(pourcentage, progressionPresence)
                            : null;
                    resultat.add(new ParcoursMembre.Objectif(rs.getInt("id"), rs.getString("titre"),
                            rs.getString("description"), mesurable, direction, rs.getString("code_metrique"),
                            rs.getString("unite"), cible, cibleBinaire, rs.getString("nom_exercice"),
                            rs.getString("nom_programme"),
                            statut, debut, echeance, actuelle.depart(),
                            progression.valeurActuelle(), progression.valeurBinaireActuelle(),
                            atteint, pourcentage, nombrePresences, ciblePresences,
                            progressionPresence, progressionGlobale));
                }
            }
        }
        return resultat;
    }

    /**
     * Lit la première et la dernière performance d'une métrique dans la
     * fenêtre de l'objectif. La borne de début est indispensable : sans elle,
     * un objectif neuf naîtrait « atteint » avec un historique antérieur.
     */
    private ValeurProgression valeurActuelle(Connection cnx, int membreId, String codeMetrique,
                                             int exerciceId, Integer programmeId,
                                             LocalDate debut, LocalDate echeance)
            throws SQLException {
        if (codeMetrique == null || debut == null) {
            return new ValeurProgression(null, null, null);
        }
        StringBuilder sql = new StringBuilder(
                "SELECT p.valeur,p.valeur_binaire FROM performances p "
                        + "JOIN entrainement_exercices ee ON ee.id=p.entrainement_exercice_id "
                        + "JOIN entrainements t ON t.id=ee.entrainement_id "
                        + "WHERE t.membre_id=? AND p.code_metrique=? AND p.enregistre_le>=? "
                        + "AND p.statut_validation='VALIDE' ");
        if (exerciceId >= 0) {
            sql.append("AND ee.exercice_id=? ");
        }
        if (programmeId != null) {
            sql.append("AND t.programme_version_id IN "
                    + "(SELECT id FROM programme_versions WHERE programme_id=?) ");
        }
        if (echeance != null) {
            sql.append("AND p.enregistre_le<DATE_ADD(?, INTERVAL 1 DAY) ");
        }
        sql.append("ORDER BY p.enregistre_le ASC,p.id ASC");
        try (PreparedStatement ps = cnx.prepareStatement(sql.toString())) {
            int index = 1;
            ps.setInt(index++, membreId);
            ps.setString(index++, codeMetrique);
            ps.setTimestamp(index++, Timestamp.valueOf(debut.atStartOfDay()));
            if (exerciceId >= 0) {
                ps.setInt(index++, exerciceId);
            }
            if (programmeId != null) {
                ps.setInt(index++, programmeId);
            }
            if (echeance != null) {
                ps.setTimestamp(index++, Timestamp.valueOf(echeance.atStartOfDay()));
            }
            BigDecimal depart = null;
            BigDecimal dernier = null;
            Boolean binaire = null;
            boolean premiere = true;
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    BigDecimal valeur = rs.getBigDecimal("valeur");
                    Boolean valeurBinaire = nullableBoolean(rs, "valeur_binaire");
                    if (premiere) {
                        depart = valeur;
                        premiere = false;
                    }
                    dernier = valeur;
                    binaire = valeurBinaire;
                }
            }
            return new ValeurProgression(depart, dernier, binaire);
        }
    }

    private List<ParcoursMembre.Performance> lirePerformances(Connection cnx, int membreId) throws SQLException {
        List<ParcoursMembre.Performance> resultat = new ArrayList<>();
        try (PreparedStatement ps = cnx.prepareStatement(
                "SELECT p.id,ee.exercice_nom_snapshot,p.code_metrique,p.valeur,p.valeur_binaire,p.unite,"
                        + "p.enregistre_le,p.source,p.statut_validation,p.valide_le,p.commentaire_validation,"
                        + "CONCAT(c.prenom,' ',c.nom) AS nom_coach "
                        + "FROM performances p JOIN entrainement_exercices ee "
                        + "ON ee.id=p.entrainement_exercice_id JOIN entrainements t ON t.id=ee.entrainement_id "
                        + "LEFT JOIN coachs c ON c.id=p.coach_id WHERE t.membre_id=? "
                        + "ORDER BY p.enregistre_le DESC,p.id DESC LIMIT 500")) {
            ps.setInt(1, membreId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    resultat.add(new ParcoursMembre.Performance(rs.getInt("id"),
                            rs.getString("exercice_nom_snapshot"), rs.getString("code_metrique"),
                            rs.getBigDecimal("valeur"), nullableBoolean(rs, "valeur_binaire"),
                            rs.getString("unite"), localDateTime(rs.getTimestamp("enregistre_le")),
                            rs.getString("nom_coach"),
                            SourcePerformance.valueOf(rs.getString("source")),
                            StatutValidationPerformance.valueOf(rs.getString("statut_validation")),
                            localDateTime(rs.getTimestamp("valide_le")),
                            rs.getString("commentaire_validation")));
                }
            }
        }
        return resultat;
    }

    /**
     * File de validation du coach : seules les auto-saisies en attente,
     * ordonnées de la plus ancienne à la plus récente pour éviter qu'une
     * mesure oubliée reste bloquée derrière les nouvelles.
     */
    private List<ParcoursMembre.Performance> lirePerformancesAValider(Connection cnx, int membreId)
            throws SQLException {
        List<ParcoursMembre.Performance> resultat = new ArrayList<>();
        String sql = "SELECT p.id,ee.exercice_nom_snapshot,p.code_metrique,p.valeur,p.valeur_binaire,"
                + "p.unite,p.enregistre_le,p.source,p.statut_validation,p.valide_le,"
                + "p.commentaire_validation FROM performances p "
                + "JOIN entrainement_exercices ee ON ee.id=p.entrainement_exercice_id "
                + "JOIN entrainements t ON t.id=ee.entrainement_id "
                + "WHERE t.membre_id=? AND p.statut_validation='EN_ATTENTE' "
                + "ORDER BY p.enregistre_le ASC,p.id ASC LIMIT 100";
        try (PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setInt(1, membreId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    resultat.add(new ParcoursMembre.Performance(rs.getInt("id"),
                            rs.getString("exercice_nom_snapshot"), rs.getString("code_metrique"),
                            rs.getBigDecimal("valeur"), nullableBoolean(rs, "valeur_binaire"),
                            rs.getString("unite"), localDateTime(rs.getTimestamp("enregistre_le")),
                            null, enumValue(SourcePerformance.class, rs.getString("source")),
                            enumValue(StatutValidationPerformance.class,
                                    rs.getString("statut_validation")),
                            localDateTime(rs.getTimestamp("valide_le")),
                            rs.getString("commentaire_validation")));
                }
            }
        }
        return resultat;
    }

    /** Vrai si la métrique a bien été prescrite sur un exercice terminé. */
    private boolean metriquePrescrite(Connection cnx, int entrainementExerciceId,
                                      String codeMetrique) throws SQLException {
        try (PreparedStatement ps = cnx.prepareStatement(
                "SELECT 1 FROM entrainement_exercices ee "
                        + "JOIN entrainements t ON t.id=ee.entrainement_id "
                        + "JOIN prescriptions_exercices pe ON pe.programme_version_id=t.programme_version_id "
                        + "AND pe.exercice_id=ee.exercice_id WHERE ee.id=? AND pe.code_metrique=? "
                        + "AND t.statut='COMPLETED' LIMIT 1")) {
            ps.setInt(1, entrainementExerciceId);
            ps.setString(2, codeMetrique);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    /** Une même mesure ne doit pas encombrer deux fois la file du coach. */
    private boolean attenteDejaSoumise(Connection cnx, int entrainementExerciceId,
                                       String codeMetrique) throws SQLException {
        try (PreparedStatement ps = cnx.prepareStatement(
                "SELECT 1 FROM performances WHERE entrainement_exercice_id=? "
                        + "AND code_metrique=? AND statut_validation='EN_ATTENTE' LIMIT 1")) {
            ps.setInt(1, entrainementExerciceId);
            ps.setString(2, codeMetrique);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    /** Alerte le coach affecté qu'une mesure attend sa décision. */
    private void notifierCoachMesure(Connection cnx, int membreId) throws SQLException {
        String nomMembre;
        try (PreparedStatement ps = cnx.prepareStatement(
                "SELECT CONCAT(prenom,' ',nom) FROM membres WHERE id=?")) {
            ps.setInt(1, membreId);
            try (ResultSet rs = ps.executeQuery()) {
                nomMembre = rs.next() ? rs.getString(1) : "Un membre";
            }
        }
        try (PreparedStatement ps = cnx.prepareStatement(
                "INSERT INTO notifications(utilisateur_id,membre_id,titre,message) "
                        + "SELECT cu.utilisateur_id,?,?,? FROM coach_utilisateurs cu "
                        + "JOIN coach_membres cm ON cm.coach_id=cu.coach_id "
                        + "WHERE cm.membre_id=? AND cm.actif=1 LIMIT 1")) {
            ps.setInt(1, membreId);
            ps.setString(2, "Mesure à valider");
            ps.setString(3, nomMembre + " a déclaré une nouvelle mesure. "
                    + "Elle ne comptera dans sa progression qu'après votre validation.");
            ps.setInt(4, membreId);
            ps.executeUpdate();
        }
    }

    private int membrePerformance(Connection cnx, int performanceId) throws SQLException {
        try (PreparedStatement ps = cnx.prepareStatement(
                "SELECT t.membre_id FROM performances p "
                        + "JOIN entrainement_exercices ee ON ee.id=p.entrainement_exercice_id "
                        + "JOIN entrainements t ON t.id=ee.entrainement_id WHERE p.id=?")) {
            ps.setInt(1, performanceId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new NotFoundException("Mesure introuvable.");
                }
                return rs.getInt(1);
            }
        }
    }

    private StatutValidationPerformance statutPerformance(Connection cnx, int performanceId)
            throws SQLException {
        try (PreparedStatement ps = cnx.prepareStatement(
                "SELECT statut_validation FROM performances WHERE id=?")) {
            ps.setInt(1, performanceId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new NotFoundException("Mesure introuvable.");
                }
                return enumValue(StatutValidationPerformance.class,
                        rs.getString("statut_validation"));
            }
        }
    }

    /**
     * Objectifs actifs qui seront impactés par l'acceptation de cette mesure.
     * Le contrôle d'appartenance est fait par l'appelant via
     * {@link #membrePerformance(Connection, int)}.
     */
    private List<Integer> objectifsConcernesParMesure(Connection cnx, int performanceId,
                                                      int membreId) throws SQLException {
        String codeMetrique;
        int exerciceId;
        try (PreparedStatement ps = cnx.prepareStatement(
                "SELECT p.code_metrique,ee.exercice_id FROM performances p "
                        + "JOIN entrainement_exercices ee ON ee.id=p.entrainement_exercice_id "
                        + "WHERE p.id=?")) {
            ps.setInt(1, performanceId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return List.of();
                }
                codeMetrique = rs.getString(1);
                exerciceId = rs.getInt(2);
            }
        }
        return objectifsActifsConcernes(cnx, membreId, codeMetrique, exerciceId);
    }

    private List<ParcoursMembre.Notification> lireNotifications(Connection cnx, int membreId)
            throws SQLException {
        List<ParcoursMembre.Notification> resultat = new ArrayList<>();
        try (PreparedStatement ps = cnx.prepareStatement(
                "SELECT n.id,n.titre,n.message,n.cree_le,n.lue_le FROM notifications n "
                        + "JOIN membres m ON m.id=n.membre_id "
                        + "JOIN utilisateurs u ON u.id=n.utilisateur_id "
                        + "AND BINARY u.numero_membre=BINARY m.numero_membre "
                        + "WHERE n.membre_id=? ORDER BY n.cree_le DESC LIMIT 100")) {
            ps.setInt(1, membreId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    resultat.add(new ParcoursMembre.Notification(rs.getInt("id"), rs.getString("titre"),
                            rs.getString("message"), localDateTime(rs.getTimestamp("cree_le")),
                            rs.getTimestamp("lue_le") != null));
                }
            }
        }
        return resultat;
    }

    /** Derniers passages enregistrés à l'accueil, du plus récent au plus ancien. */
    private List<ParcoursMembre.Presence> lirePresences(Connection cnx, int membreId) throws SQLException {
        List<ParcoursMembre.Presence> resultat = new ArrayList<>();
        try (PreparedStatement ps = cnx.prepareStatement(
                "SELECT id,present_le,source,note FROM presences_physiques "
                        + "WHERE membre_id=? ORDER BY present_le DESC LIMIT 100")) {
            ps.setInt(1, membreId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    resultat.add(new ParcoursMembre.Presence(rs.getInt("id"),
                            localDateTime(rs.getTimestamp("present_le")), rs.getString("source"),
                            rs.getString("note")));
                }
            }
        }
        return resultat;
    }

    private List<ParcoursMembre.HistoriqueObjectif> lireHistoriqueObjectifs(
            Connection cnx, int membreId) throws SQLException {
        List<ParcoursMembre.HistoriqueObjectif> resultat = new ArrayList<>();
        try (PreparedStatement ps = cnx.prepareStatement(
                "SELECT h.objectif_id,o.titre,h.ancien_statut,h.nouveau_statut,u.username,"
                        + "h.modifie_le,h.commentaire FROM historique_objectifs h "
                        + "JOIN objectifs o ON o.id=h.objectif_id "
                        + "JOIN utilisateurs u ON u.id=h.modifie_par_utilisateur_id "
                        + "WHERE o.membre_id=? ORDER BY h.modifie_le DESC LIMIT 200")) {
            ps.setInt(1, membreId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    resultat.add(new ParcoursMembre.HistoriqueObjectif(rs.getInt("objectif_id"),
                            rs.getString("titre"),
                            enumValue(StatutObjectif.class, rs.getString("ancien_statut")),
                            enumValue(StatutObjectif.class, rs.getString("nouveau_statut")),
                            rs.getString("username"), localDateTime(rs.getTimestamp("modifie_le")),
                            rs.getString("commentaire")));
                }
            }
        }
        return resultat;
    }

    private void insererPrescription(Connection cnx, int versionId, int entrainementId, int ordre,
                                     ParcoursMembre.PrescriptionDraft draft) throws SQLException {
        if (draft == null) {
            throw new ValidationException("Une prescription est manquante.");
        }
        int exerciceId = trouverOuCreerExercice(cnx, draft.exercice(), draft.uniteMetrique());
        try (PreparedStatement ps = cnx.prepareStatement(
                "INSERT INTO prescriptions_exercices(programme_version_id,programme_entrainement_id,"
                        + "exercice_id,ordre,consigne,series,repetitions,charge,unite_charge,repos_secondes,"
                        + "code_metrique,unite_metrique) VALUES(?,?,?,?,?,?,?,?,?,?,?,?)")) {
            ps.setInt(1, versionId);
            ps.setInt(2, entrainementId);
            ps.setInt(3, exerciceId);
            ps.setInt(4, ordre);
            ps.setString(5, draft.consigne());
            setNullableInt(ps, 6, draft.series());
            setNullableInt(ps, 7, draft.repetitions());
            ps.setBigDecimal(8, draft.charge());
            ps.setString(9, draft.uniteCharge());
            setNullableInt(ps, 10, draft.reposSecondes());
            ps.setString(11, draft.codeMetrique());
            ps.setString(12, draft.uniteMetrique());
            ps.executeUpdate();
        }
    }

    private int trouverOuCreerExercice(Connection cnx, String nom, String unite) throws SQLException {
        exigerTexte(nom, "Le nom de l'exercice est obligatoire.");
        try (PreparedStatement ps = cnx.prepareStatement(
                "INSERT INTO exercices(nom,unite_metrique) VALUES(?,?) "
                        + "ON DUPLICATE KEY UPDATE id=LAST_INSERT_ID(id),actif=1")) {
            ps.setString(1, nom.trim());
            ps.setString(2, unite);
            ps.executeUpdate();
            return cleGeneree(ps);
        }
    }

    private void validerObjectif(ParcoursMembre.ObjectifDraft draft) {
        exigerTexte(draft.titre(), "Le titre de l'objectif est obligatoire.");
        if (draft.direction() == null || draft.debut() == null
                || draft.echeance() != null && draft.echeance().isBefore(draft.debut())) {
            throw new ValidationException("Les dates ou la direction de l'objectif sont invalides.");
        }
        if (!draft.mesurable()) {
            if (nonVide(draft.codeMetrique()) || draft.cible() != null || draft.cibleBinaire() != null) {
                throw new ValidationException("Un objectif non mesurable ne peut pas avoir de cible de mesure.");
            }
        } else if (draft.direction() == DirectionObjectif.BINARY) {
            if (!nonVide(draft.codeMetrique()) || draft.cibleBinaire() == null || draft.cible() != null) {
                throw new ValidationException("Un objectif binaire exige une métrique et une cible vraie/fausse.");
            }
        } else if (!nonVide(draft.codeMetrique()) || draft.cible() == null || draft.cible().signum() < 0
                || draft.cibleBinaire() != null) {
            throw new ValidationException("Un objectif mesurable exige une métrique et une cible numérique.");
        }
    }

    private void exigerProgrammePourObjectif(Connection cnx, int membreId, int programmeId,
                                             String codeMetrique) throws SQLException {
        if (programmeId <= 0 || codeMetrique == null || codeMetrique.isBlank()) {
            throw new ValidationException("Associez l'objectif à un programme publié.");
        }
        String sql = "SELECT 1 FROM programmes p "
                + "JOIN programme_versions pv ON pv.id=p.version_active_id "
                + "JOIN prescriptions_exercices pe ON pe.programme_version_id=pv.id "
                + "WHERE p.id=? AND p.membre_id=? AND p.statut='PUBLISHED' "
                + "AND pe.code_metrique=? LIMIT 1";
        try (PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setInt(1, programmeId);
            ps.setInt(2, membreId);
            ps.setString(3, codeMetrique.trim());
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new ValidationException(
                            "Choisissez un programme publié du membre qui prescrit la même métrique que l'objectif.");
                }
            }
        }
    }

    private void insererHistoriqueObjectif(Connection cnx, int objectifId, StatutObjectif ancien,
                                           StatutObjectif nouveau, int utilisateurId, String commentaire)
            throws SQLException {
        try (PreparedStatement ps = cnx.prepareStatement(
                "INSERT INTO historique_objectifs(objectif_id,ancien_statut,nouveau_statut,"
                        + "modifie_par_utilisateur_id,commentaire) VALUES(?,?,?,?,?)")) {
            ps.setInt(1, objectifId);
            ps.setString(2, ancien == null ? null : ancien.name());
            ps.setString(3, nouveau.name());
            ps.setInt(4, utilisateurId);
            ps.setString(5, commentaire);
            ps.executeUpdate();
        }
    }

    private void notifierMembre(Connection cnx, int membreId, String titre, String message) throws SQLException {
        String sql = "INSERT INTO notifications(utilisateur_id,membre_id,titre,message) "
                + "SELECT u.id,m.id,?,? FROM membres m JOIN utilisateurs u "
                + "ON BINARY u.numero_membre=BINARY m.numero_membre WHERE m.id=?";
        try (PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setString(1, titre);
            ps.setString(2, message);
            ps.setInt(3, membreId);
            ps.executeUpdate();
        }
    }

    /**
     * Le coach est le seul à pouvoir valider un objectif : c'est donc lui qui
     * reçoit l'alerte quand une mesure franchit la cible. La notification
     * n'est créée qu'au premier franchissement (l'appelant compare l'état
     * avant/après la performance).
     */
    private void notifierCoachObjectifAtteint(Connection cnx, int membreId, int coachId,
                                              int objectifId) throws SQLException {
        String nomMembre;
        String titreObjectif;
        try (PreparedStatement ps = cnx.prepareStatement(
                "SELECT CONCAT(m.prenom,' ',m.nom) AS nom,o.titre FROM membres m "
                        + "JOIN objectifs o ON o.membre_id=m.id WHERE m.id=? AND o.id=?")) {
            ps.setInt(1, membreId);
            ps.setInt(2, objectifId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return;
                }
                nomMembre = rs.getString("nom");
                titreObjectif = rs.getString("titre");
            }
        }
        try (PreparedStatement ps = cnx.prepareStatement(
                "INSERT INTO notifications(utilisateur_id,membre_id,titre,message) "
                        + "SELECT cu.utilisateur_id,?,?,? FROM coach_utilisateurs cu "
                        + "WHERE cu.coach_id=? LIMIT 1")) {
            ps.setInt(1, membreId);
            ps.setString(2, "Objectif atteint — à valider");
            ps.setString(3, nomMembre + " a atteint la cible « " + titreObjectif
                    + " ». Validez l'objectif ou ajustez la cible.");
            ps.setInt(4, coachId);
            ps.executeUpdate();
        }
    }

    private int resolveMembreCourant() {
        String numeroMembre = MemberIdentity.numeroMembreCourant();
        return avecConnexion(cnx -> {
            try (PreparedStatement ps = cnx.prepareStatement(
                    "SELECT id FROM membres WHERE BINARY numero_membre=BINARY ?")) {
                ps.setString(1, numeroMembre);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        throw new NotFoundException("Aucun membre ne correspond au compte connecté.");
                    }
                    return rs.getInt(1);
                }
            }
        });
    }

    private int exigerCoachAffecte(Connection cnx, int membreId) throws SQLException {
        if (SessionManager.getRole() != Role.COACH) {
            throw new AuthorizationException("Cette opération est réservée au coach affecté.");
        }
        int coachId = coachCourant(cnx);
        try (PreparedStatement ps = cnx.prepareStatement(
                "SELECT 1 FROM coach_membres WHERE coach_id=? AND membre_id=? AND actif=1")) {
            ps.setInt(1, coachId);
            ps.setInt(2, membreId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new AuthorizationException("Aucune affectation active n'autorise l'accès à ce membre.");
                }
            }
        }
        return coachId;
    }

    private int coachCourant(Connection cnx) throws SQLException {
        CurrentUser utilisateur = SessionManager.getUtilisateur();
        if (utilisateur.role() != Role.COACH) {
            throw new AuthorizationException("Une session coach est nécessaire.");
        }
        try (PreparedStatement ps = cnx.prepareStatement(
                "SELECT coach_id FROM coach_utilisateurs WHERE utilisateur_id=?")) {
            ps.setInt(1, utilisateur.id());
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new AuthorizationException(
                            "Aucun coach n'est associé de façon sûre à ce compte. Contactez l'administrateur.");
                }
                return rs.getInt(1);
            }
        }
    }

    private int coachProgrammeAffecte(Connection cnx, int programmeId) throws SQLException {
        try (PreparedStatement ps = cnx.prepareStatement(
                "SELECT membre_id,coach_id FROM programmes WHERE id=?")) {
            ps.setInt(1, programmeId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new NotFoundException("Programme introuvable.");
                }
                int membreId = rs.getInt("membre_id");
                int coachProprietaire = rs.getInt("coach_id");
                int coachCourant = exigerCoachAffecte(cnx, membreId);
                if (coachCourant != coachProprietaire) {
                    throw new AuthorizationException("Seul le coach propriétaire peut modifier ce programme.");
                }
                return coachCourant;
            }
        }
    }

    private void exigerProprietaireOuCoachAffecte(Connection cnx, int membreId) throws SQLException {
        if (SessionManager.getRole() == Role.MEMBRE) {
            if (resolveMembreDepuisConnexion(cnx) != membreId) {
                throw new AuthorizationException("Cette donnée ne vous appartient pas.");
            }
        } else {
            exigerCoachAffecte(cnx, membreId);
        }
    }

    private int resolveMembreDepuisConnexion(Connection cnx) throws SQLException {
        String numeroMembre = MemberIdentity.numeroMembreCourant();
        try (PreparedStatement ps = cnx.prepareStatement(
                "SELECT id FROM membres WHERE BINARY numero_membre=BINARY ?")) {
            ps.setString(1, numeroMembre);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new NotFoundException("Aucun membre ne correspond au compte connecté.");
                }
                return rs.getInt(1);
            }
        }
    }

    private int membreExercice(Connection cnx, int exerciceId) throws SQLException {
        try (PreparedStatement ps = cnx.prepareStatement(
                "SELECT t.membre_id FROM entrainement_exercices ee "
                        + "JOIN entrainements t ON t.id=ee.entrainement_id WHERE ee.id=?")) {
            ps.setInt(1, exerciceId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new NotFoundException("Exercice d'entraînement introuvable.");
                }
                return rs.getInt(1);
            }
        }
    }

    private int exerciceIdDeEntrainementExercice(Connection cnx, int entrainementExerciceId)
            throws SQLException {
        try (PreparedStatement ps = cnx.prepareStatement(
                "SELECT exercice_id FROM entrainement_exercices WHERE id=?")) {
            ps.setInt(1, entrainementExerciceId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new NotFoundException("Exercice d'entraînement introuvable.");
                }
                return rs.getInt(1);
            }
        }
    }

    /** Objectifs actifs dont la métrique (et l'exercice) correspond à la mesure. */
    private List<Integer> objectifsActifsConcernes(Connection cnx, int membreId,
                                                   String codeMetrique, int exerciceId)
            throws SQLException {
        List<Integer> ids = new ArrayList<>();
        String sql = "SELECT id FROM objectifs WHERE membre_id=? AND statut='ACTIVE' "
                + "AND mesurable=1 AND code_metrique=? "
                + (exerciceId < 0 ? "AND exercice_id IS NULL"
                : "AND (exercice_id IS NULL OR exercice_id=?)");
        try (PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setInt(1, membreId);
            ps.setString(2, codeMetrique);
            if (exerciceId >= 0) {
                ps.setInt(3, exerciceId);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ids.add(rs.getInt(1));
                }
            }
        }
        return ids;
    }

    private void exigerMembreExiste(Connection cnx, int membreId) throws SQLException {
        try (PreparedStatement ps = cnx.prepareStatement("SELECT 1 FROM membres WHERE id=?")) {
            ps.setInt(1, membreId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new NotFoundException("Membre introuvable.");
                }
            }
        }
    }

    private void exigerCoachExiste(Connection cnx, int coachId) throws SQLException {
        try (PreparedStatement ps = cnx.prepareStatement("SELECT 1 FROM coachs WHERE id=?")) {
            ps.setInt(1, coachId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new NotFoundException("Coach introuvable.");
                }
            }
        }
    }

    private int cleGeneree(PreparedStatement ps) throws SQLException {
        try (ResultSet rs = ps.getGeneratedKeys()) {
            if (!rs.next()) {
                throw new SQLException("Aucun identifiant généré par la base.");
            }
            return rs.getInt(1);
        }
    }

    private static Integer nullableInt(ResultSet rs, String column) throws SQLException {
        int valeur = rs.getInt(column);
        return rs.wasNull() ? null : valeur;
    }

    private static Boolean nullableBoolean(ResultSet rs, String column) throws SQLException {
        boolean valeur = rs.getBoolean(column);
        return rs.wasNull() ? null : valeur;
    }

    private static void setNullableInt(PreparedStatement ps, int index, Integer value) throws SQLException {
        if (value == null) {
            ps.setNull(index, Types.INTEGER);
        } else {
            ps.setInt(index, value);
        }
    }

    private static LocalDateTime localDateTime(Timestamp value) {
        return value == null ? null : value.toLocalDateTime();
    }

    private static <T extends Enum<T>> T enumValue(Class<T> type, String value) {
        return value == null ? null : Enum.valueOf(type, value);
    }

    private static void exigerTexte(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new ValidationException(message);
        }
    }

    private static boolean nonVide(String value) {
        return value != null && !value.isBlank();
    }

    private <T> T avecConnexion(ActionLecture<T> action) {
        try (Connection cnx = ConnectionManager.obtenirConnexion()) {
            return action.executer(cnx);
        } catch (com.sallesport.exception.AppException e) {
            throw e;
        } catch (SQLException e) {
            throw new DatabaseException("La lecture du parcours membre a échoué.", e);
        }
    }

    private <T> T executerTransaction(TransactionManager.ActionTransaction<T> action) {
        return TransactionManager.executer(action);
    }

    @FunctionalInterface
    private interface ActionLecture<T> {
        T executer(Connection connexion) throws SQLException;
    }

    private record ValeurProgression(BigDecimal depart, BigDecimal valeur, Boolean binaire) {
    }
}
