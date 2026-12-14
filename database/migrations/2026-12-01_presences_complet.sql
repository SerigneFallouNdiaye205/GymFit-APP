-- =====================================================
-- Présences : résultat/motif, journal d'actions, configuration
-- =====================================================
-- Complète le pointage QR livré le 2026-11-30. À exécuter après sauvegarde.
-- Idempotent : peut être relancé sans erreur.
-- =====================================================

USE gestion_salle_sport;

-- -----------------------------------------------------
-- 1. Résultat et motif sur le pointage lui-même
--    Un pointage annulé n'est jamais supprimé : il reste lisible dans
--    l'historique avec resultat = 'ANNULE' et son motif.
-- -----------------------------------------------------
DROP PROCEDURE IF EXISTS gss_preparer_presences;

DELIMITER //
CREATE PROCEDURE gss_preparer_presences()
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'presences_physiques'
          AND COLUMN_NAME = 'resultat') THEN
        ALTER TABLE presences_physiques
            ADD COLUMN resultat VARCHAR(20) NOT NULL DEFAULT 'ACCEPTE' AFTER source;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'presences_physiques'
          AND COLUMN_NAME = 'motif') THEN
        ALTER TABLE presences_physiques
            ADD COLUMN motif VARCHAR(255) NULL AFTER resultat;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'presences_physiques'
          AND INDEX_NAME = 'idx_presence_resultat') THEN
        ALTER TABLE presences_physiques
            ADD INDEX idx_presence_resultat (resultat, present_le);
    END IF;
END//
DELIMITER ;

CALL gss_preparer_presences();
DROP PROCEDURE gss_preparer_presences;

-- -----------------------------------------------------
-- 2. Journal des actions sensibles (annulation de pointage…)
-- -----------------------------------------------------
CREATE TABLE IF NOT EXISTS logs_actions (
    id INT AUTO_INCREMENT PRIMARY KEY,
    utilisateur_id INT NULL,
    action VARCHAR(80) NOT NULL,
    entite VARCHAR(60) NOT NULL,
    entite_id INT NULL,
    detail VARCHAR(500) NULL,
    cree_le DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_logs_actions_date (cree_le),
    INDEX idx_logs_actions_entite (entite, entite_id),
    CONSTRAINT fk_logs_actions_utilisateur
        FOREIGN KEY (utilisateur_id) REFERENCES utilisateurs(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- -----------------------------------------------------
-- 3. Paramètres du pointage
--    La fenêtre anti-doublon est lue à chaque scan. La modifier ne demande
--    donc pas de redémarrer l'application.
-- -----------------------------------------------------
INSERT IGNORE INTO parametres (cle, valeur)
VALUES ('presences.fenetre_doublon_minutes', '5');

-- -----------------------------------------------------
-- 4. Contrôles après exécution
-- -----------------------------------------------------
-- SELECT cle, valeur FROM parametres WHERE cle LIKE 'presences.%';
-- DESCRIBE presences_physiques;
-- SELECT * FROM logs_actions ORDER BY id DESC LIMIT 10;
-- =====================================================
