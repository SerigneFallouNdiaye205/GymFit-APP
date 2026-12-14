-- Relie les propositions au choix de profil et les objectifs formalises
-- au programme publie qui fournit leurs mesures.
USE `gestion_salle_sport_2`;

DROP PROCEDURE IF EXISTS gss_lier_objectifs_programmes;

DELIMITER //
CREATE PROCEDURE gss_lier_objectifs_programmes()
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'propositions_objectifs'
          AND COLUMN_NAME = 'objectif_profil'
    ) THEN
        ALTER TABLE propositions_objectifs
            ADD COLUMN objectif_profil VARCHAR(40) NULL AFTER description;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'objectifs'
          AND COLUMN_NAME = 'programme_id'
    ) THEN
        ALTER TABLE objectifs
            ADD COLUMN programme_id INT NULL AFTER exercice_id;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'objectifs'
          AND INDEX_NAME = 'idx_objectifs_programme'
    ) THEN
        ALTER TABLE objectifs
            ADD INDEX idx_objectifs_programme (programme_id);
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.REFERENTIAL_CONSTRAINTS
        WHERE CONSTRAINT_SCHEMA = DATABASE()
          AND TABLE_NAME = 'objectifs'
          AND CONSTRAINT_NAME = 'fk_objectifs_programme'
    ) THEN
        ALTER TABLE objectifs
            ADD CONSTRAINT fk_objectifs_programme
            FOREIGN KEY (programme_id) REFERENCES programmes(id) ON DELETE SET NULL;
    END IF;
END//
DELIMITER ;

CALL gss_lier_objectifs_programmes();
DROP PROCEDURE gss_lier_objectifs_programmes;
