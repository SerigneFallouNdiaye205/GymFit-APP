-- =========================================================================
--  Démonstration « progression » — membre MB0001 (Awa Ndiaye)
--
--  Pourquoi ce seed existe
--  -----------------------
--  Sans données, l'écran de progression ne peut pas être évalué : il ne
--  montre que des états vides. Ce seed produit un jeu COHÉRENT de 8 semaines
--  (séances, exécutions, performances officielles, objectifs) relié aux
--  vraies tables du parcours, sans inventer de colonne ni de statut.
--
--  Ce qu'il respecte
--  -----------------
--  * performances = mesures officielles du coach, plus deux auto-saisies du
--    membre en attente de validation (file coach) ;
--  * objectifs.debut précède la première mesure (baseline calculable) ;
--  * un objectif est « cible atteinte, à valider » (statut reste ACTIVE) ;
--  * les volumes ne comptent que les exercices à charge externe.
--
--  Idempotent : relancer le script supprime puis recrée uniquement les
--  données marquées « Démo — » / « Programme démo progression ».
-- =========================================================================

USE gestion_salle_sport;

DROP PROCEDURE IF EXISTS seed_progression_demo;

DELIMITER $$

CREATE PROCEDURE seed_progression_demo()
BEGIN
    DECLARE vMembre INT DEFAULT 1;
    DECLARE vCoach INT DEFAULT 2;
    DECLARE vProgramme INT;
    DECLARE vVersion INT;
    DECLARE vPlanA INT;
    DECLARE vPlanB INT;
    DECLARE vPlanC INT;
    DECLARE vExBench INT;
    DECLARE vExSquat INT;
    DECLARE vExTractions INT;
    DECLARE vExGainage INT;
    DECLARE vExCourse INT;
    DECLARE vExFentes INT;
    DECLARE vEnt INT;
    DECLARE vEE INT;
    DECLARE vSemaine INT;
    DECLARE vK INT;
    DECLARE vDate DATETIME;
    DECLARE vBench DECIMAL(12,3);
    DECLARE vSquat DECIMAL(12,3);
    DECLARE vCourse DECIMAL(12,3);
    DECLARE vTractions DECIMAL(12,3);
    DECLARE vGainage DECIMAL(12,3);
    DECLARE vObjectif INT;

    -- Toute erreur annule le seed au lieu de laisser un demi-jeu de données.
    DECLARE EXIT HANDLER FOR SQLEXCEPTION
    BEGIN
        ROLLBACK;
        RESIGNAL;
    END;

    START TRANSACTION;

    -- ---------------------------------------------------------------------
    -- 0. Nettoyage ciblé de l'ancienne démo.
    --    Les motifs évitent les accents : le client MySQL Windows ne
    --    garantit pas l'encodage des littéraux passés en ligne de commande.
    -- ---------------------------------------------------------------------
    SELECT id INTO vProgramme FROM programmes
    WHERE membre_id = vMembre AND titre LIKE 'Programme d%mo progression'
    LIMIT 1;

    IF vProgramme IS NOT NULL THEN
        DELETE p FROM performances p
            JOIN entrainement_exercices ee ON ee.id = p.entrainement_exercice_id
            JOIN entrainements e ON e.id = ee.entrainement_id
        WHERE e.membre_id = vMembre AND e.titre_snapshot LIKE 'Programme d%mo progression';

        DELETE ee FROM entrainement_exercices ee
            JOIN entrainements e ON e.id = ee.entrainement_id
        WHERE e.membre_id = vMembre AND e.titre_snapshot LIKE 'Programme d%mo progression';

        DELETE FROM entrainements
        WHERE membre_id = vMembre AND titre_snapshot LIKE 'Programme d%mo progression';

        DELETE h FROM historique_objectifs h
            JOIN objectifs o ON o.id = h.objectif_id
        WHERE o.membre_id = vMembre AND o.titre LIKE 'D%mo %';

        DELETE FROM objectifs
        WHERE membre_id = vMembre AND titre LIKE 'D%mo %';

        DELETE pe FROM prescriptions_exercices pe
            JOIN programme_versions pv ON pv.id = pe.programme_version_id
        WHERE pv.programme_id = vProgramme;

        DELETE pent FROM programme_entrainements pent
            JOIN programme_versions pv ON pv.id = pent.programme_version_id
        WHERE pv.programme_id = vProgramme;

        DELETE FROM programme_versions WHERE programme_id = vProgramme;
        DELETE FROM programmes WHERE id = vProgramme;
    END IF;

    -- Objectifs orphelins d'un run précédent (programme déjà supprimé).
    DELETE h FROM historique_objectifs h
        JOIN objectifs o ON o.id = h.objectif_id
    WHERE o.membre_id = vMembre AND o.titre LIKE 'D%mo %';
    DELETE FROM objectifs WHERE membre_id = vMembre AND titre LIKE 'D%mo %';

    DELETE FROM notifications
    WHERE membre_id = vMembre AND titre LIKE 'Objectif atteint%';

    -- ---------------------------------------------------------------------
    -- 1. Dictionnaire d'exercices (réutilise l'existant par son nom unique)
    -- ---------------------------------------------------------------------
    INSERT INTO exercices(nom, unite_metrique) VALUES ('Développé couché', 'kg')
        ON DUPLICATE KEY UPDATE unite_metrique = VALUES(unite_metrique), actif = 1;
    INSERT INTO exercices(nom, unite_metrique) VALUES ('Squat barre', 'kg')
        ON DUPLICATE KEY UPDATE unite_metrique = VALUES(unite_metrique), actif = 1;
    INSERT INTO exercices(nom, unite_metrique) VALUES ('Tractions', 'reps')
        ON DUPLICATE KEY UPDATE unite_metrique = VALUES(unite_metrique), actif = 1;
    INSERT INTO exercices(nom, unite_metrique) VALUES ('Gainage', 's')
        ON DUPLICATE KEY UPDATE unite_metrique = VALUES(unite_metrique), actif = 1;
    INSERT INTO exercices(nom, unite_metrique) VALUES ('Course sur tapis', 'km')
        ON DUPLICATE KEY UPDATE unite_metrique = VALUES(unite_metrique), actif = 1;
    INSERT INTO exercices(nom, unite_metrique) VALUES ('Fentes marchées', 'reps')
        ON DUPLICATE KEY UPDATE unite_metrique = VALUES(unite_metrique), actif = 1;

    SELECT id INTO vExBench     FROM exercices WHERE nom = 'Développé couché';
    SELECT id INTO vExSquat     FROM exercices WHERE nom = 'Squat barre';
    SELECT id INTO vExTractions FROM exercices WHERE nom = 'Tractions';
    SELECT id INTO vExGainage   FROM exercices WHERE nom = 'Gainage';
    SELECT id INTO vExCourse    FROM exercices WHERE nom = 'Course sur tapis';
    SELECT id INTO vExFentes    FROM exercices WHERE nom = 'Fentes marchées';

    -- ---------------------------------------------------------------------
    -- 2. Programme publié + version active
    -- ---------------------------------------------------------------------
    INSERT INTO programmes(membre_id, coach_id, titre, description, statut)
    VALUES (vMembre, vCoach, 'Programme démo progression',
            '8 semaines de force et d''endurance pour illustrer la progression.',
            'PUBLISHED');
    SET vProgramme = LAST_INSERT_ID();

    INSERT INTO programme_versions(programme_id, numero_version, note_coach, auteur_coach_id)
    VALUES (vProgramme, 1, 'Version de démonstration', vCoach);
    SET vVersion = LAST_INSERT_ID();

    UPDATE programmes SET version_active_id = vVersion WHERE id = vProgramme;

    -- ---------------------------------------------------------------------
    -- 3. Trois séances types par semaine
    -- ---------------------------------------------------------------------
    INSERT INTO programme_entrainements(programme_version_id, titre, ordre)
    VALUES (vVersion, 'Séance A — Force haut du corps', 1);
    SET vPlanA = LAST_INSERT_ID();

    INSERT INTO programme_entrainements(programme_version_id, titre, ordre)
    VALUES (vVersion, 'Séance B — Force bas du corps', 2);
    SET vPlanB = LAST_INSERT_ID();

    INSERT INTO programme_entrainements(programme_version_id, titre, ordre)
    VALUES (vVersion, 'Séance C — Endurance', 3);
    SET vPlanC = LAST_INSERT_ID();

    -- ordre 1 : Développé couché (charge, kg)
    INSERT INTO prescriptions_exercices(programme_version_id, programme_entrainement_id,
        exercice_id, ordre, consigne, series, repetitions, charge, unite_charge,
        repos_secondes, code_metrique, unite_metrique)
    VALUES (vVersion, vPlanA, vExBench, 1,
        'Descendre la barre au contact de la poitrine, sans rebond.', 4, 8, 60.000, 'kg',
        120, 'CHARGE', 'kg');

    -- ordre 2 : Tractions (répétitions)
    INSERT INTO prescriptions_exercices(programme_version_id, programme_entrainement_id,
        exercice_id, ordre, consigne, series, repetitions, charge, unite_charge,
        repos_secondes, code_metrique, unite_metrique)
    VALUES (vVersion, vPlanA, vExTractions, 2,
        'Prise large, épaules basses, montée contrôlée.', 4, 6, NULL, NULL,
        90, 'REPETITIONS', 'reps');

    -- ordre 3 : Gainage (durée, s)
    INSERT INTO prescriptions_exercices(programme_version_id, programme_entrainement_id,
        exercice_id, ordre, consigne, series, repetitions, charge, unite_charge,
        repos_secondes, code_metrique, unite_metrique)
    VALUES (vVersion, vPlanA, vExGainage, 3,
        'Bassin rétroversé, ligne épaules-hanches-chevilles.', 3, NULL, NULL, NULL,
        45, 'DUREE', 's');

    -- ordre 4 : Squat (charge, kg)
    INSERT INTO prescriptions_exercices(programme_version_id, programme_entrainement_id,
        exercice_id, ordre, consigne, series, repetitions, charge, unite_charge,
        repos_secondes, code_metrique, unite_metrique)
    VALUES (vVersion, vPlanB, vExSquat, 4,
        'Cuisses parallèles au sol, dos neutre.', 4, 8, 70.000, 'kg',
        150, 'CHARGE', 'kg');

    -- ordre 5 : Fentes marchées (répétitions)
    INSERT INTO prescriptions_exercices(programme_version_id, programme_entrainement_id,
        exercice_id, ordre, consigne, series, repetitions, charge, unite_charge,
        repos_secondes, code_metrique, unite_metrique)
    VALUES (vVersion, vPlanB, vExFentes, 5,
        'Pas long, genou arrière au sol sans choc.', 3, 12, 20.000, 'kg',
        75, 'REPETITIONS', 'reps');

    -- ordre 6 : Course sur tapis (distance, km)
    INSERT INTO prescriptions_exercices(programme_version_id, programme_entrainement_id,
        exercice_id, ordre, consigne, series, repetitions, charge, unite_charge,
        repos_secondes, code_metrique, unite_metrique)
    VALUES (vVersion, vPlanC, vExCourse, 6,
        'Allure régulière, respiration nasale si possible.', 1, 1, NULL, NULL,
        NULL, 'DISTANCE', 'km');

    -- ---------------------------------------------------------------------
    -- 4. Huit semaines de séances terminées + une séance en cours
    --    Semaine 1 = la plus ancienne (il y a 8 semaines).
    -- ---------------------------------------------------------------------
    SET vSemaine = 1;
    WHILE vSemaine <= 8 DO
        SET vK = vSemaine - 1;
        SET vBench     = 60.000 + (vK * 2.500);   -- 60 → 77,5 kg
        SET vSquat     = 70.000 + (vK * 3.000);   -- 70 → 91 kg
        SET vCourse    = 4.000  + (vK * 0.500);   -- 4 → 7,5 km
        SET vTractions = 6       + vK;            -- 6 → 13 reps
        SET vGainage   = 45      + (vK * 5);      -- 45 → 80 s

        -- Séance A : J-54, J-47, ...
        SET vDate = DATE_SUB(NOW(), INTERVAL (63 - vK * 7) DAY);
        INSERT INTO entrainements(membre_id, programme_version_id, titre_snapshot,
            numero_version_snapshot, programme_entrainement_id, statut, commence_le, termine_le)
        VALUES (vMembre, vVersion, 'Programme démo progression', 1, vPlanA,
            'COMPLETED', vDate, DATE_ADD(vDate, INTERVAL 65 MINUTE));
        SET vEnt = LAST_INSERT_ID();

        INSERT INTO entrainement_exercices(entrainement_id, exercice_id, exercice_nom_snapshot,
            prescription_snapshot, repetitions_effectuees, charge_effectuee)
        VALUES (vEnt, vExBench, 'Développé couché',
            JSON_OBJECT('consigne', 'Descendre la barre au contact de la poitrine, sans rebond.',
                'series', 4, 'repetitions', 8, 'charge', vBench, 'uniteCharge', 'kg',
                'reposSecondes', 120, 'codeMetrique', 'CHARGE', 'uniteMetrique', 'kg'),
            32, vBench);
        SET vEE = LAST_INSERT_ID();
        INSERT INTO performances(entrainement_exercice_id, coach_id, code_metrique,
            valeur, valeur_binaire, unite, enregistre_le)
        VALUES (vEE, vCoach, 'CHARGE', vBench, NULL, 'kg', DATE_ADD(vDate, INTERVAL 2 HOUR));

        INSERT INTO entrainement_exercices(entrainement_id, exercice_id, exercice_nom_snapshot,
            prescription_snapshot, repetitions_effectuees, charge_effectuee)
        VALUES (vEnt, vExTractions, 'Tractions',
            JSON_OBJECT('consigne', 'Prise large, épaules basses, montée contrôlée.',
                'series', 4, 'repetitions', 6, 'charge', NULL, 'uniteCharge', NULL,
                'reposSecondes', 90, 'codeMetrique', 'REPETITIONS', 'uniteMetrique', 'reps'),
            vTractions, NULL);
        SET vEE = LAST_INSERT_ID();
        INSERT INTO performances(entrainement_exercice_id, coach_id, code_metrique,
            valeur, valeur_binaire, unite, enregistre_le)
        VALUES (vEE, vCoach, 'REPETITIONS', vTractions, NULL, 'reps', DATE_ADD(vDate, INTERVAL 2 HOUR));

        INSERT INTO entrainement_exercices(entrainement_id, exercice_id, exercice_nom_snapshot,
            prescription_snapshot, repetitions_effectuees, charge_effectuee)
        VALUES (vEnt, vExGainage, 'Gainage',
            JSON_OBJECT('consigne', 'Bassin rétroversé, ligne épaules-hanches-chevilles.',
                'series', 3, 'repetitions', NULL, 'charge', NULL, 'uniteCharge', NULL,
                'reposSecondes', 45, 'codeMetrique', 'DUREE', 'uniteMetrique', 's'),
            vGainage, NULL);
        SET vEE = LAST_INSERT_ID();
        INSERT INTO performances(entrainement_exercice_id, coach_id, code_metrique,
            valeur, valeur_binaire, unite, enregistre_le)
        VALUES (vEE, vCoach, 'DUREE', vGainage, NULL, 's', DATE_ADD(vDate, INTERVAL 2 HOUR));

        -- Séance B : J-52, J-45, ...
        SET vDate = DATE_SUB(NOW(), INTERVAL (61 - vK * 7) DAY);
        INSERT INTO entrainements(membre_id, programme_version_id, titre_snapshot,
            numero_version_snapshot, programme_entrainement_id, statut, commence_le, termine_le)
        VALUES (vMembre, vVersion, 'Programme démo progression', 1, vPlanB,
            'COMPLETED', vDate, DATE_ADD(vDate, INTERVAL 70 MINUTE));
        SET vEnt = LAST_INSERT_ID();

        INSERT INTO entrainement_exercices(entrainement_id, exercice_id, exercice_nom_snapshot,
            prescription_snapshot, repetitions_effectuees, charge_effectuee)
        VALUES (vEnt, vExSquat, 'Squat barre',
            JSON_OBJECT('consigne', 'Cuisses parallèles au sol, dos neutre.',
                'series', 4, 'repetitions', 8, 'charge', vSquat, 'uniteCharge', 'kg',
                'reposSecondes', 150, 'codeMetrique', 'CHARGE', 'uniteMetrique', 'kg'),
            32, vSquat);
        SET vEE = LAST_INSERT_ID();
        INSERT INTO performances(entrainement_exercice_id, coach_id, code_metrique,
            valeur, valeur_binaire, unite, enregistre_le)
        VALUES (vEE, vCoach, 'CHARGE', vSquat, NULL, 'kg', DATE_ADD(vDate, INTERVAL 2 HOUR));

        INSERT INTO entrainement_exercices(entrainement_id, exercice_id, exercice_nom_snapshot,
            prescription_snapshot, repetitions_effectuees, charge_effectuee)
        VALUES (vEnt, vExFentes, 'Fentes marchées',
            JSON_OBJECT('consigne', 'Pas long, genou arrière au sol sans choc.',
                'series', 3, 'repetitions', 12, 'charge', 20.000, 'uniteCharge', 'kg',
                'reposSecondes', 75, 'codeMetrique', 'REPETITIONS', 'uniteMetrique', 'reps'),
            36, 20.000);

        -- Séance C : J-50, J-43, ...
        SET vDate = DATE_SUB(NOW(), INTERVAL (59 - vK * 7) DAY);
        INSERT INTO entrainements(membre_id, programme_version_id, titre_snapshot,
            numero_version_snapshot, programme_entrainement_id, statut, commence_le, termine_le)
        VALUES (vMembre, vVersion, 'Programme démo progression', 1, vPlanC,
            'COMPLETED', vDate, DATE_ADD(vDate, INTERVAL 40 MINUTE));
        SET vEnt = LAST_INSERT_ID();

        INSERT INTO entrainement_exercices(entrainement_id, exercice_id, exercice_nom_snapshot,
            prescription_snapshot, repetitions_effectuees, charge_effectuee)
        VALUES (vEnt, vExCourse, 'Course sur tapis',
            JSON_OBJECT('consigne', 'Allure régulière, respiration nasale si possible.',
                'series', 1, 'repetitions', 1, 'charge', NULL, 'uniteCharge', NULL,
                'reposSecondes', NULL, 'codeMetrique', 'DISTANCE', 'uniteMetrique', 'km'),
            1, NULL);
        SET vEE = LAST_INSERT_ID();
        INSERT INTO performances(entrainement_exercice_id, coach_id, code_metrique,
            valeur, valeur_binaire, unite, enregistre_le)
        VALUES (vEE, vCoach, 'DISTANCE', vCourse, NULL, 'km', DATE_ADD(vDate, INTERVAL 5 MINUTE));

        SET vSemaine = vSemaine + 1;
    END WHILE;

    -- Une séance A ouverte : l'écran membre doit pouvoir montrer un état
    -- « en cours » sans le confondre avec une séance terminée.
    SET vDate = DATE_SUB(NOW(), INTERVAL 2 HOUR);
    INSERT INTO entrainements(membre_id, programme_version_id, titre_snapshot,
        numero_version_snapshot, programme_entrainement_id, statut, commence_le)
    VALUES (vMembre, vVersion, 'Programme démo progression', 1, vPlanA,
        'IN_PROGRESS', vDate);
    SET vEnt = LAST_INSERT_ID();

    INSERT INTO entrainement_exercices(entrainement_id, exercice_id, exercice_nom_snapshot,
        prescription_snapshot, repetitions_effectuees, charge_effectuee)
    VALUES (vEnt, vExBench, 'Développé couché',
        JSON_OBJECT('consigne', 'Descendre la barre au contact de la poitrine, sans rebond.',
            'series', 4, 'repetitions', 8, 'charge', 77.500, 'uniteCharge', 'kg',
            'reposSecondes', 120, 'codeMetrique', 'CHARGE', 'uniteMetrique', 'kg'),
        24, 77.500);

    -- ---------------------------------------------------------------------
    -- 4b. Auto-saisies de démonstration : deux mesures déclarées par le
    --     membre, encore en attente. Elles ne comptent dans aucun KPI,
    --     courbe, record ou objectif tant que le coach ne les a pas validées.
    -- ---------------------------------------------------------------------
    INSERT INTO performances(entrainement_exercice_id, source, statut_validation,
        code_metrique, valeur, unite, enregistre_le)
    SELECT ee.id, 'MEMBRE', 'EN_ATTENTE', 'CHARGE', vBench + 2.500, 'kg',
        DATE_ADD(t.termine_le, INTERVAL 3 HOUR)
    FROM entrainement_exercices ee
    JOIN entrainements t ON t.id = ee.entrainement_id
    WHERE t.membre_id = vMembre AND t.statut = 'COMPLETED'
      AND ee.exercice_id = vExBench
    ORDER BY t.termine_le DESC
    LIMIT 1;

    INSERT INTO performances(entrainement_exercice_id, source, statut_validation,
        code_metrique, valeur, unite, enregistre_le)
    SELECT ee.id, 'MEMBRE', 'EN_ATTENTE', 'REPETITIONS', vTractions + 2, 'reps',
        DATE_ADD(t.termine_le, INTERVAL 3 HOUR)
    FROM entrainement_exercices ee
    JOIN entrainements t ON t.id = ee.entrainement_id
    WHERE t.membre_id = vMembre AND t.statut = 'COMPLETED'
      AND ee.exercice_id = vExTractions
    ORDER BY t.termine_le DESC
    LIMIT 1;

    -- ---------------------------------------------------------------------
    -- 5. Objectifs — baseline = première performance après « debut »
    -- ---------------------------------------------------------------------
    -- Objectif 1 : force, en cours (77,5 / 80 → 87,5 %)
    INSERT INTO objectifs(membre_id, coach_id, titre, description, mesurable, direction,
        code_metrique, unite, cible, cible_binaire, exercice_id, statut, debut, echeance)
    VALUES (vMembre, vCoach, 'Démo — Développé couché 80 kg',
        'Atteindre 80 kg sur une série de 8 répétitions, sans aide.',
        1, 'INCREASE', 'CHARGE', 'kg', 80.000, NULL, vExBench, 'ACTIVE',
        DATE_SUB(CURDATE(), INTERVAL 63 DAY), DATE_ADD(CURDATE(), INTERVAL 14 DAY));
    SET vObjectif = LAST_INSERT_ID();
    INSERT INTO historique_objectifs(objectif_id, ancien_statut, nouveau_statut,
        modifie_par_utilisateur_id, commentaire)
    SELECT vObjectif, NULL, 'ACTIVE', cu.utilisateur_id, 'Objectif défini avec le coach.'
    FROM coach_utilisateurs cu WHERE cu.coach_id = vCoach LIMIT 1;

    -- Objectif 2 : endurance, en cours (7,5 / 10 → 58,3 %)
    INSERT INTO objectifs(membre_id, coach_id, titre, description, mesurable, direction,
        code_metrique, unite, cible, cible_binaire, exercice_id, statut, debut, echeance)
    VALUES (vMembre, vCoach, 'Démo — Course 10 km',
        'Courir 10 km en continu à allure régulière.',
        1, 'INCREASE', 'DISTANCE', 'km', 10.000, NULL, vExCourse, 'ACTIVE',
        DATE_SUB(CURDATE(), INTERVAL 63 DAY), DATE_ADD(CURDATE(), INTERVAL 28 DAY));
    SET vObjectif = LAST_INSERT_ID();
    INSERT INTO historique_objectifs(objectif_id, ancien_statut, nouveau_statut,
        modifie_par_utilisateur_id, commentaire)
    SELECT vObjectif, NULL, 'ACTIVE', cu.utilisateur_id, 'Objectif défini avec le coach.'
    FROM coach_utilisateurs cu WHERE cu.coach_id = vCoach LIMIT 1;

    -- Objectif 3 : tractions, proche de la cible (13 / 12 → au-delà)
    INSERT INTO objectifs(membre_id, coach_id, titre, description, mesurable, direction,
        code_metrique, unite, cible, cible_binaire, exercice_id, statut, debut, echeance)
    VALUES (vMembre, vCoach, 'Démo — Tractions 12 répétitions',
        'Enchaîner 12 tractions propres en prise large.',
        1, 'INCREASE', 'REPETITIONS', 'reps', 12.000, NULL, vExTractions, 'ACTIVE',
        DATE_SUB(CURDATE(), INTERVAL 63 DAY), DATE_ADD(CURDATE(), INTERVAL 21 DAY));
    SET vObjectif = LAST_INSERT_ID();
    INSERT INTO historique_objectifs(objectif_id, ancien_statut, nouveau_statut,
        modifie_par_utilisateur_id, commentaire)
    SELECT vObjectif, NULL, 'ACTIVE', cu.utilisateur_id, 'Objectif défini avec le coach.'
    FROM coach_utilisateurs cu WHERE cu.coach_id = vCoach LIMIT 1;

    -- Objectif 4 : cible atteinte (91 / 90) mais statut volontairement ACTIVE :
    -- l'écran doit afficher « Cible atteinte — à valider », jamais « Atteint ».
    INSERT INTO objectifs(membre_id, coach_id, titre, description, mesurable, direction,
        code_metrique, unite, cible, cible_binaire, exercice_id, statut, debut, echeance)
    VALUES (vMembre, vCoach, 'Démo — Squat 90 kg',
        'Atteindre 90 kg au squat sur 8 répétitions.',
        1, 'INCREASE', 'CHARGE', 'kg', 90.000, NULL, vExSquat, 'ACTIVE',
        DATE_SUB(CURDATE(), INTERVAL 63 DAY), DATE_ADD(CURDATE(), INTERVAL 7 DAY));
    SET vObjectif = LAST_INSERT_ID();
    INSERT INTO historique_objectifs(objectif_id, ancien_statut, nouveau_statut,
        modifie_par_utilisateur_id, commentaire)
    SELECT vObjectif, NULL, 'ACTIVE', cu.utilisateur_id, 'Objectif défini avec le coach.'
    FROM coach_utilisateurs cu WHERE cu.coach_id = vCoach LIMIT 1;

    -- La notification est adressée au compte du coach : c'est lui qui valide.
    INSERT INTO notifications(utilisateur_id, membre_id, titre, message)
    SELECT cu.utilisateur_id, vMembre, 'Objectif atteint — à valider',
           CONCAT('Awa Ndiaye a atteint la cible « Démo — Squat 90 kg ». '
                  'Validez l''objectif ou ajustez la cible.')
    FROM coach_utilisateurs cu WHERE cu.coach_id = vCoach LIMIT 1;

    COMMIT;

END$$

DELIMITER ;

CALL seed_progression_demo();
DROP PROCEDURE seed_progression_demo;
