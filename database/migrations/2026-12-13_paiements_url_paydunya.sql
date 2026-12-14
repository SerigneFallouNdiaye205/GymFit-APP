-- Conserve le lien de paiement PayDunya pour permettre de le rouvrir
-- apres fermeture de l'ecran ou redemarrage de l'application.
USE gestion_salle_sport;

DROP PROCEDURE IF EXISTS gss_ajouter_url_paydunya;

DELIMITER //
CREATE PROCEDURE gss_ajouter_url_paydunya()
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'paiements'
          AND COLUMN_NAME = 'url_paydunya') THEN
        ALTER TABLE paiements
            ADD COLUMN url_paydunya VARCHAR(512) NULL AFTER token_paydunya;
    END IF;
END//
DELIMITER ;

CALL gss_ajouter_url_paydunya();
DROP PROCEDURE gss_ajouter_url_paydunya;

ALTER TABLE abonnements
    MODIFY COLUMN statut VARCHAR(30) NOT NULL DEFAULT 'ACTIF';
