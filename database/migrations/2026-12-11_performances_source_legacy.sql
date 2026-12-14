-- Complete le schema de performances deja utilise par l'application.
-- Cible explicite : gestion_salle_sport.
-- Les anciennes mesures sont conservees comme mesures de coach validees
-- lorsque ces deux champs doivent etre ajoutes.
USE `gestion_salle_sport`;

DROP PROCEDURE IF EXISTS gss_completer_performances_legacy;

DELIMITER //
CREATE PROCEDURE gss_completer_performances_legacy()
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.TABLES
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'performances'
    ) THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'La table performances est absente; executer d abord la migration parcours membre.';
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'performances'
          AND COLUMN_NAME = 'source'
    ) THEN
        ALTER TABLE performances
            ADD COLUMN source VARCHAR(20) NOT NULL DEFAULT 'COACH';
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'performances'
          AND COLUMN_NAME = 'statut_validation'
    ) THEN
        ALTER TABLE performances
            ADD COLUMN statut_validation VARCHAR(20) NOT NULL DEFAULT 'VALIDE';
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'performances'
          AND COLUMN_NAME = 'coach_id'
    ) THEN
        ALTER TABLE performances ADD COLUMN coach_id INT NULL;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'performances'
          AND COLUMN_NAME = 'valide_le'
    ) THEN
        ALTER TABLE performances ADD COLUMN valide_le DATETIME NULL;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'performances'
          AND COLUMN_NAME = 'commentaire_validation'
    ) THEN
        ALTER TABLE performances
            ADD COLUMN commentaire_validation VARCHAR(500) NULL;
    END IF;
END//
DELIMITER ;

CALL gss_completer_performances_legacy();
DROP PROCEDURE gss_completer_performances_legacy;
