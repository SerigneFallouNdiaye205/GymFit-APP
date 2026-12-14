-- Ajoute les colonnes de profil sportif manquantes sur une base existante.
-- Idempotent : n'ajoute que les colonnes absentes.
-- Sauvegardez la base avant toute migration.

USE gestion_salle_sport;

DROP PROCEDURE IF EXISTS gss_preparer_profil_membre;

DELIMITER //
CREATE PROCEDURE gss_preparer_profil_membre()
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'membres'
          AND COLUMN_NAME = 'objectif') THEN
        ALTER TABLE membres
            ADD COLUMN objectif ENUM(
                'PRISE_DE_MASSE', 'PERTE_DE_POIDS', 'REMISE_EN_FORME',
                'ENDURANCE', 'TONIFICATION'
            ) NULL AFTER adresse;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'membres'
          AND COLUMN_NAME = 'poids') THEN
        ALTER TABLE membres ADD COLUMN poids DECIMAL(5,2) NULL AFTER objectif;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'membres'
          AND COLUMN_NAME = 'taille') THEN
        ALTER TABLE membres ADD COLUMN taille DECIMAL(5,2) NULL AFTER poids;
    END IF;
END//
DELIMITER ;

CALL gss_preparer_profil_membre();
DROP PROCEDURE gss_preparer_profil_membre;
