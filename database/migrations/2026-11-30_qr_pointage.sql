-- =====================================================
-- Pointage par QR code : jeton, journal des scans, vue adhérents
-- =====================================================
-- Projet réel : table "membres" (et non "adherents") et table
-- "presences_physiques" (et non "presences"). Le code Java garde ces noms.
--
-- À exécuter sur une base existante, APRÈS sauvegarde. Idempotent : peut être
-- relancé sans erreur. MySQL 8.4 ne supporte pas ADD COLUMN IF NOT EXISTS,
-- d'où la procédure de préparation.
-- =====================================================

USE gestion_salle_sport;

-- -----------------------------------------------------
-- 1. Colonnes manquantes (profil + jeton QR)
-- -----------------------------------------------------
DROP PROCEDURE IF EXISTS gss_preparer_qr;

DELIMITER //
CREATE PROCEDURE gss_preparer_qr()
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

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'membres'
          AND COLUMN_NAME = 'qr_token') THEN
        ALTER TABLE membres ADD COLUMN qr_token VARCHAR(36) NULL AFTER statut;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'membres'
          AND INDEX_NAME = 'uq_membres_qr_token') THEN
        ALTER TABLE membres ADD UNIQUE KEY uq_membres_qr_token (qr_token);
    END IF;
END//
DELIMITER ;

CALL gss_preparer_qr();
DROP PROCEDURE gss_preparer_qr;

-- -----------------------------------------------------
-- 2. Jetons des adhérents existants
--    UUID() sans tirets = 32 caractères hexadécimaux.
-- -----------------------------------------------------
UPDATE membres
SET qr_token = LOWER(REPLACE(UUID(), '-', ''))
WHERE qr_token IS NULL OR qr_token = '';

-- Un nouvel adhérent reçoit toujours un jeton, même si l'application oublie
-- de le fournir. Instruction unique : pas de DELIMITER nécessaire.
DROP TRIGGER IF EXISTS gss_membres_qr_avant_insert;
CREATE TRIGGER gss_membres_qr_avant_insert
BEFORE INSERT ON membres
FOR EACH ROW
SET NEW.qr_token = COALESCE(NULLIF(NEW.qr_token, ''),
                            LOWER(REPLACE(UUID(), '-', '')));

-- -----------------------------------------------------
-- 3. Journal des scans (acceptés et refusés)
-- -----------------------------------------------------
CREATE TABLE IF NOT EXISTS scans_presence (
    id INT AUTO_INCREMENT PRIMARY KEY,
    contenu VARCHAR(255) NOT NULL,
    statut VARCHAR(20) NOT NULL,          -- ACCEPTE, DEJA_POINTE, REFUSE...
    motif VARCHAR(255) NULL,
    membre_id INT NULL,
    utilisateur_id INT NULL,
    scan_le DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_scans_presence_date (scan_le),
    INDEX idx_scans_presence_membre (membre_id),
    CONSTRAINT fk_scans_presence_membre
        FOREIGN KEY (membre_id) REFERENCES membres(id) ON DELETE SET NULL,
    CONSTRAINT fk_scans_presence_utilisateur
        FOREIGN KEY (utilisateur_id) REFERENCES utilisateurs(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- -----------------------------------------------------
-- 4. Vue adhérents attendue par l'interface
--    statut_affiche : ACTIF / EXPIRE / INACTIF
--    jours_restants : jours restants du meilleur abonnement valide
-- -----------------------------------------------------
CREATE OR REPLACE VIEW v_adherents AS
SELECT
    m.id,
    m.numero_membre,
    m.nom,
    m.prenom,
    m.telephone,
    m.email,
    m.photo,
    m.objectif,
    m.date_inscription,
    m.statut AS statut_compte,
    CASE
        WHEN UPPER(COALESCE(m.statut, '')) <> 'ACTIF' THEN 'INACTIF'
        WHEN EXISTS (
            SELECT 1 FROM abonnements a
            WHERE a.membre_id = m.id
              AND UPPER(a.statut) = 'ACTIF'
              AND (a.date_debut IS NULL OR a.date_debut <= CURDATE())
              AND a.date_fin >= CURDATE()
        ) THEN 'ACTIF'
        ELSE 'EXPIRE'
    END AS statut_affiche,
    m.qr_token,
    GREATEST(COALESCE((
        SELECT MAX(DATEDIFF(a2.date_fin, CURDATE()))
        FROM abonnements a2
        WHERE a2.membre_id = m.id
          AND UPPER(a2.statut) = 'ACTIF'
          AND (a2.date_debut IS NULL OR a2.date_debut <= CURDATE())
          AND a2.date_fin >= CURDATE()
    ), 0), 0) AS jours_restants
FROM membres m;

-- -----------------------------------------------------
-- 5. Contrôles après exécution
-- -----------------------------------------------------
-- SELECT numero_membre, nom, prenom, qr_token FROM membres ORDER BY id;
-- SELECT * FROM v_adherents ORDER BY numero_membre;
-- SHOW TRIGGERS LIKE 'membres';
-- =====================================================
