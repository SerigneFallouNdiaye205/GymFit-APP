-- Migration PayDunya / statuts paiements
-- Cible: base locale gestion_salle_sport (schéma actuel membres/abonnements/paiements).
-- À exécuter APRÈS sauvegarde. Ne pas exécuter aveuglément sur une base contenant des données importantes.
--
-- Objectifs:
-- 1) Ajouter token_paydunya si absent (vérification PayDunya après fermeture/redémarrage).
-- 2) Étendre les statuts métier aux valeurs: EN_ATTENTE, PAYE, ANNULE, ECHEC, EXPIRE.
--    Compatibilité legacy: VALIDE reste accepté par l'application et est normalisé en PAYE côté UI.
-- 3) Adapter les contraintes/unicité de référence de façon prudente.
--
-- MySQL 8.4 ne supporte pas ADD COLUMN / ADD INDEX IF NOT EXISTS. La
-- procédure ci-dessous vérifie information_schema avant chaque évolution.

USE gestion_salle_sport;

DROP PROCEDURE IF EXISTS gss_preparer_paiements_paydunya;

DELIMITER //
CREATE PROCEDURE gss_preparer_paiements_paydunya()
BEGIN
    -- 1) Token PayDunya (idempotent).
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'paiements'
          AND COLUMN_NAME = 'token_paydunya') THEN
        ALTER TABLE paiements
            ADD COLUMN token_paydunya VARCHAR(120) NULL AFTER reference;
    END IF;

    -- 3a) Référence: unicité recommandée pour éviter les doublons
    -- PayDunya/réconciliation. Vérifiez l'absence de doublons avant.
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'paiements'
          AND INDEX_NAME = 'uq_paiements_reference') THEN
        ALTER TABLE paiements
            ADD UNIQUE KEY uq_paiements_reference (reference);
    END IF;

    -- 3b) Index utile pour la réconciliation au démarrage.
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'paiements'
          AND INDEX_NAME = 'idx_paiements_statut_token') THEN
        ALTER TABLE paiements
            ADD INDEX idx_paiements_statut_token (statut, token_paydunya);
    END IF;
END//
DELIMITER ;

CALL gss_preparer_paiements_paydunya();
DROP PROCEDURE gss_preparer_paiements_paydunya;

-- 2) Statut: élargir la taille, conserver compat VALIDE, défaut PAYE pour
-- nouveaux encaissements confirmés. MODIFY est idempotent.
ALTER TABLE paiements
    MODIFY COLUMN statut VARCHAR(20) NOT NULL DEFAULT 'PAYE';

-- Normalisation optionnelle des anciennes données validées.
-- Décommentez si vous souhaitez migrer les données legacy vers le statut canonique:
-- UPDATE paiements SET statut = 'PAYE' WHERE UPPER(statut) = 'VALIDE';

-- Vérification préalable des doublons (à lancer avant création d'index unique):
-- SELECT reference, COUNT(*) AS nb
-- FROM paiements
-- WHERE reference IS NOT NULL AND reference <> ''
-- GROUP BY reference
-- HAVING COUNT(*) > 1;

-- Notes:
-- - L'application accepte VALIDE et PAYE comme statuts payés.
-- - Le flux PayDunya crée/met à jour un paiement EN_ATTENTE avec token_paydunya puis passe à PAYE/ANNULE/ECHEC/EXPIRE.
-- - Si des doublons de reference existent, corrigez-les avant d'ajouter l'unicité.
