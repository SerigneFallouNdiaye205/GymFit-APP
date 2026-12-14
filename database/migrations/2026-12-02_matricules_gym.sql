-- =====================================================
-- Matricules : migration MB0001 -> GYM-000001
-- =====================================================
-- Les deux écritures restent acceptées par le code (MatriculeUtil),
-- mais la référence officielle affichée et stockée devient GYM-000001.
--
-- Idempotent : une ligne déjà au format GYM n'est pas retouchée.
-- À exécuter après sauvegarde de la base.
-- =====================================================

USE gestion_salle_sport;

DROP PROCEDURE IF EXISTS gss_migrer_matricules;

DELIMITER //
CREATE PROCEDURE gss_migrer_matricules()
BEGIN
    -- Membres : MB1, MB0001 -> GYM-000001
    UPDATE membres
       SET numero_membre = CONCAT('GYM-', LPAD(CAST(SUBSTRING(numero_membre, 3) AS UNSIGNED), 6, '0'))
     WHERE numero_membre REGEXP '^MB[0-9]+$'
       AND NOT EXISTS (
           SELECT 1 FROM (SELECT id, numero_membre FROM membres) AS doublon
           WHERE doublon.id <> membres.id
             AND doublon.numero_membre = CONCAT('GYM-', LPAD(CAST(SUBSTRING(membres.numero_membre, 3) AS UNSIGNED), 6, '0'))
       );

    -- Comptes : la connexion reste possible avec l'ancien identifiant,
    -- le matricule affiché suit la même référence que le membre.
    UPDATE utilisateurs
       SET numero_membre = CONCAT('GYM-', LPAD(CAST(SUBSTRING(numero_membre, 3) AS UNSIGNED), 6, '0'))
     WHERE numero_membre REGEXP '^MB[0-9]+$';
END//
DELIMITER ;

CALL gss_migrer_matricules();
DROP PROCEDURE gss_migrer_matricules;

-- Contrôles après exécution :
-- SELECT id, numero_membre, nom, prenom FROM membres ORDER BY id;
-- SELECT id, username, numero_membre FROM utilisateurs ORDER BY id;
