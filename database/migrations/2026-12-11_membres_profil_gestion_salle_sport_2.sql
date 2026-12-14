-- Aligne la table membres de la base utilisee par l'application.
-- Les colonnes restent NULLABLE pour preserver les fiches existantes.
USE `gestion_salle_sport`;

DROP PROCEDURE IF EXISTS gss_preparer_profil_membre_gss2;

DELIMITER //
CREATE PROCEDURE gss_preparer_profil_membre_gss2()
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'membres'
          AND COLUMN_NAME = 'objectif'
    ) THEN
        ALTER TABLE membres
            ADD COLUMN objectif ENUM(
                'PRISE_DE_MASSE',
                'PERTE_DE_POIDS',
                'REMISE_EN_FORME',
                'ENDURANCE',
                'TONIFICATION'
            ) NULL AFTER adresse;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'membres'
          AND COLUMN_NAME = 'poids'
    ) THEN
        ALTER TABLE membres
            ADD COLUMN poids DECIMAL(5,2) NULL AFTER objectif;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'membres'
          AND COLUMN_NAME = 'taille'
    ) THEN
        ALTER TABLE membres
            ADD COLUMN taille DECIMAL(5,2) NULL AFTER poids;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'membres'
          AND COLUMN_NAME = 'qr_token'
    ) THEN
        ALTER TABLE membres
            ADD COLUMN qr_token VARCHAR(36) NULL AFTER statut;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'membres'
          AND INDEX_NAME = 'uq_membres_qr_token'
    ) THEN
        ALTER TABLE membres
            ADD UNIQUE KEY uq_membres_qr_token (qr_token);
    END IF;
END//
DELIMITER ;

CALL gss_preparer_profil_membre_gss2();
DROP PROCEDURE gss_preparer_profil_membre_gss2;
