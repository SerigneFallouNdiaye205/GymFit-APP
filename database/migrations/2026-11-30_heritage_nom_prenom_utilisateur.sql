-- =====================================================
-- Héritage Utilisateur -> Administrateur / Réceptionniste / Coach / Adhérent
-- =====================================================
-- Objectif : rapprocher la base réelle du modèle cible
-- (database/migrations/2026-11-25_modele_cible_corrige.sql) SANS casser
-- l'API existante : le code Java continue d'utiliser membres / coachs.
--
-- Principe retenu :
--   * utilisateurs porte nom / prenom (source de vérité commune) ;
--   * chaque spécialisation est reliée à utilisateurs :
--       - administrateurs  -> utilisateurs(id)
--       - receptionnistes  -> utilisateurs(id)
--       - coachs.utilisateur_id  -> utilisateurs(id)  (via coach_utilisateurs)
--       - adherents        -> utilisateurs(id) + membres(id)
--   * les tables membres / coachs restent présentes et synchronisées.
--
-- Idempotent : exécutable plusieurs fois. Sauvegarde obligatoire avant.
-- =====================================================

USE gestion_salle_sport;

-- -----------------------------------------------------
-- 1. Colonnes et clés étrangères
--    ADD COLUMN IF NOT EXISTS n'existe pas dans MySQL 8.4.
-- -----------------------------------------------------
DROP PROCEDURE IF EXISTS gss_preparer_heritage;

DELIMITER //
CREATE PROCEDURE gss_preparer_heritage()
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'utilisateurs'
          AND COLUMN_NAME = 'nom') THEN
        ALTER TABLE utilisateurs
            ADD COLUMN nom VARCHAR(80) NOT NULL DEFAULT '' AFTER username;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'utilisateurs'
          AND COLUMN_NAME = 'prenom') THEN
        ALTER TABLE utilisateurs
            ADD COLUMN prenom VARCHAR(80) NOT NULL DEFAULT '' AFTER nom;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'coachs'
          AND COLUMN_NAME = 'utilisateur_id') THEN
        ALTER TABLE coachs
            ADD COLUMN utilisateur_id INT NULL AFTER id;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'membres'
          AND COLUMN_NAME = 'utilisateur_id') THEN
        ALTER TABLE membres
            ADD COLUMN utilisateur_id INT NULL AFTER id;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.TABLE_CONSTRAINTS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'coachs'
          AND CONSTRAINT_NAME = 'fk_coachs_utilisateur') THEN
        ALTER TABLE coachs
            ADD CONSTRAINT fk_coachs_utilisateur
            FOREIGN KEY (utilisateur_id) REFERENCES utilisateurs(id)
            ON DELETE SET NULL ON UPDATE CASCADE;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.TABLE_CONSTRAINTS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'membres'
          AND CONSTRAINT_NAME = 'fk_membres_utilisateur') THEN
        ALTER TABLE membres
            ADD CONSTRAINT fk_membres_utilisateur
            FOREIGN KEY (utilisateur_id) REFERENCES utilisateurs(id)
            ON DELETE SET NULL ON UPDATE CASCADE;
    END IF;
END//
DELIMITER ;

CALL gss_preparer_heritage();
DROP PROCEDURE gss_preparer_heritage;

-- -----------------------------------------------------
-- 2. Tables de spécialisation (modèle cible)
-- -----------------------------------------------------
CREATE TABLE IF NOT EXISTS administrateurs (
    id INT NOT NULL PRIMARY KEY,
    num_admin VARCHAR(30) NOT NULL UNIQUE,
    FOREIGN KEY (id) REFERENCES utilisateurs(id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS receptionnistes (
    id INT NOT NULL PRIMARY KEY,
    matricule_recep INT NOT NULL UNIQUE,
    horaire_travail VARCHAR(50) NULL,
    FOREIGN KEY (id) REFERENCES utilisateurs(id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS adherents (
    id INT NOT NULL PRIMARY KEY,
    numero_adherent VARCHAR(20) NOT NULL UNIQUE,
    membre_id INT NOT NULL UNIQUE,
    adresse VARCHAR(255) NULL,
    date_inscription DATE NOT NULL,
    statut VARCHAR(10) NOT NULL DEFAULT 'ACTIF',
    FOREIGN KEY (id) REFERENCES utilisateurs(id) ON DELETE CASCADE,
    FOREIGN KEY (membre_id) REFERENCES membres(id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- -----------------------------------------------------
-- 3. Rattrapage des données existantes
-- -----------------------------------------------------
-- a) noms manquants côté utilisateurs
UPDATE utilisateurs u
JOIN membres m ON m.numero_membre = u.numero_membre
SET u.nom    = CASE WHEN u.nom = '' THEN COALESCE(m.nom, '') ELSE u.nom END,
    u.prenom = CASE WHEN u.prenom = '' THEN COALESCE(m.prenom, '') ELSE u.prenom END
WHERE u.numero_membre IS NOT NULL;

UPDATE utilisateurs u
JOIN coach_utilisateurs cu ON cu.utilisateur_id = u.id
JOIN coachs c ON c.id = cu.coach_id
SET u.nom    = CASE WHEN u.nom = '' THEN c.nom ELSE u.nom END,
    u.prenom = CASE WHEN u.prenom = '' THEN c.prenom ELSE u.prenom END
WHERE u.nom = '' OR u.prenom = '';

-- b) utilisateurs reste la source de vérité
UPDATE membres m
JOIN utilisateurs u ON u.numero_membre = m.numero_membre
SET m.nom = u.nom, m.prenom = u.prenom
WHERE u.nom <> '' AND u.prenom <> ''
  AND (m.nom <> u.nom OR m.prenom <> u.prenom);

UPDATE coachs c
JOIN coach_utilisateurs cu ON cu.coach_id = c.id
JOIN utilisateurs u ON u.id = cu.utilisateur_id
SET c.nom = u.nom, c.prenom = u.prenom
WHERE u.nom <> '' AND u.prenom <> ''
  AND (c.nom <> u.nom OR c.prenom <> u.prenom);

-- c) liens d'héritage
UPDATE coachs c
JOIN coach_utilisateurs cu ON cu.coach_id = c.id
SET c.utilisateur_id = cu.utilisateur_id
WHERE c.utilisateur_id IS NULL;

UPDATE membres m
JOIN utilisateurs u ON u.numero_membre = m.numero_membre
SET m.utilisateur_id = u.id
WHERE m.utilisateur_id IS NULL;

-- d) spécialisations manquantes
INSERT INTO administrateurs (id, num_admin)
SELECT u.id, CONCAT('ADM-', LPAD(u.id, 6, '0'))
FROM utilisateurs u
WHERE u.type = 'ADMINISTRATEUR'
  AND NOT EXISTS (SELECT 1 FROM administrateurs a WHERE a.id = u.id);

INSERT INTO receptionnistes (id, matricule_recep, horaire_travail)
SELECT u.id, u.id, NULL
FROM utilisateurs u
WHERE u.type = 'RECEPTIONNISTE'
  AND NOT EXISTS (SELECT 1 FROM receptionnistes r WHERE r.id = u.id);

INSERT INTO adherents (id, numero_adherent, membre_id, adresse, date_inscription, statut)
SELECT u.id, m.numero_membre, m.id, m.adresse, m.date_inscription, m.statut
FROM membres m
JOIN utilisateurs u ON u.numero_membre = m.numero_membre
WHERE NOT EXISTS (SELECT 1 FROM adherents a WHERE a.membre_id = m.id);

-- -----------------------------------------------------
-- 4. Triggers : noms (source = utilisateurs)
--    Chaque trigger est une instruction unique, les conditions
--    « valeurs déjà identiques » évitent toute récursion.
-- -----------------------------------------------------
DROP TRIGGER IF EXISTS gss_utilisateurs_noms_avant_insert;
CREATE TRIGGER gss_utilisateurs_noms_avant_insert
BEFORE INSERT ON utilisateurs
FOR EACH ROW
SET NEW.nom = COALESCE(NULLIF(NEW.nom, ''),
                       (SELECT m.nom FROM membres m
                        WHERE m.numero_membre = NEW.numero_membre LIMIT 1), ''),
    NEW.prenom = COALESCE(NULLIF(NEW.prenom, ''),
                          (SELECT m.prenom FROM membres m
                           WHERE m.numero_membre = NEW.numero_membre LIMIT 1), '');

DROP TRIGGER IF EXISTS gss_utilisateurs_noms_apres_insert;
CREATE TRIGGER gss_utilisateurs_noms_apres_insert
AFTER INSERT ON utilisateurs
FOR EACH ROW
UPDATE membres m
SET m.nom = COALESCE(NULLIF(NEW.nom, ''), m.nom),
    m.prenom = COALESCE(NULLIF(NEW.prenom, ''), m.prenom)
WHERE NEW.numero_membre IS NOT NULL
  AND m.numero_membre = NEW.numero_membre
  AND (NULLIF(NEW.nom, '') IS NOT NULL OR NULLIF(NEW.prenom, '') IS NOT NULL)
  AND (NOT (m.nom <=> COALESCE(NULLIF(NEW.nom, ''), m.nom))
       OR NOT (m.prenom <=> COALESCE(NULLIF(NEW.prenom, ''), m.prenom)));

DROP TRIGGER IF EXISTS gss_utilisateurs_noms_apres_update;
CREATE TRIGGER gss_utilisateurs_noms_apres_update
AFTER UPDATE ON utilisateurs
FOR EACH ROW
UPDATE membres m
SET m.nom = COALESCE(NULLIF(NEW.nom, ''), m.nom),
    m.prenom = COALESCE(NULLIF(NEW.prenom, ''), m.prenom)
WHERE NEW.numero_membre IS NOT NULL
  AND m.numero_membre = NEW.numero_membre
  AND NOT (NEW.nom <=> OLD.nom AND NEW.prenom <=> OLD.prenom)
  AND (NOT (m.nom <=> COALESCE(NULLIF(NEW.nom, ''), m.nom))
       OR NOT (m.prenom <=> COALESCE(NULLIF(NEW.prenom, ''), m.prenom)));

DROP TRIGGER IF EXISTS gss_membres_noms_apres_insert;
CREATE TRIGGER gss_membres_noms_apres_insert
AFTER INSERT ON membres
FOR EACH ROW
UPDATE utilisateurs u
SET u.nom = COALESCE(NULLIF(NEW.nom, ''), u.nom),
    u.prenom = COALESCE(NULLIF(NEW.prenom, ''), u.prenom)
WHERE NEW.numero_membre IS NOT NULL
  AND u.numero_membre = NEW.numero_membre
  AND (NULLIF(NEW.nom, '') IS NOT NULL OR NULLIF(NEW.prenom, '') IS NOT NULL)
  AND (u.nom = '' OR u.prenom = '');

DROP TRIGGER IF EXISTS gss_membres_noms_apres_update;
CREATE TRIGGER gss_membres_noms_apres_update
AFTER UPDATE ON membres
FOR EACH ROW
UPDATE utilisateurs u
SET u.nom = NEW.nom,
    u.prenom = NEW.prenom
WHERE NEW.numero_membre IS NOT NULL
  AND u.numero_membre = NEW.numero_membre
  AND NOT (NEW.nom <=> OLD.nom AND NEW.prenom <=> OLD.prenom)
  AND NOT (u.nom <=> NEW.nom AND u.prenom <=> NEW.prenom);

-- -----------------------------------------------------
-- 5. Triggers : coach -> utilisateurs (via coach_utilisateurs)
-- -----------------------------------------------------
DROP TRIGGER IF EXISTS gss_coach_utilisateurs_apres_insert_lien;
CREATE TRIGGER gss_coach_utilisateurs_apres_insert_lien
AFTER INSERT ON coach_utilisateurs
FOR EACH ROW
UPDATE coachs c SET c.utilisateur_id = NEW.utilisateur_id WHERE c.id = NEW.coach_id;

DROP TRIGGER IF EXISTS gss_coach_utilisateurs_apres_insert_noms;
CREATE TRIGGER gss_coach_utilisateurs_apres_insert_noms
AFTER INSERT ON coach_utilisateurs
FOR EACH ROW
UPDATE utilisateurs u
SET u.nom = COALESCE(NULLIF(u.nom, ''),
                     (SELECT c.nom FROM coachs c WHERE c.id = NEW.coach_id), ''),
    u.prenom = COALESCE(NULLIF(u.prenom, ''),
                        (SELECT c.prenom FROM coachs c WHERE c.id = NEW.coach_id), '')
WHERE u.id = NEW.utilisateur_id;

DROP TRIGGER IF EXISTS gss_coachs_noms_apres_update;
CREATE TRIGGER gss_coachs_noms_apres_update
AFTER UPDATE ON coachs
FOR EACH ROW
UPDATE utilisateurs u
JOIN coach_utilisateurs cu ON cu.utilisateur_id = u.id
SET u.nom = NEW.nom, u.prenom = NEW.prenom
WHERE cu.coach_id = NEW.id
  AND NOT (NEW.nom <=> OLD.nom AND NEW.prenom <=> OLD.prenom)
  AND NOT (u.nom <=> NEW.nom AND u.prenom <=> NEW.prenom);

DROP TRIGGER IF EXISTS gss_utilisateurs_coachs_apres_update;
CREATE TRIGGER gss_utilisateurs_coachs_apres_update
AFTER UPDATE ON utilisateurs
FOR EACH ROW
UPDATE coachs c
JOIN coach_utilisateurs cu ON cu.coach_id = c.id
SET c.nom = NEW.nom, c.prenom = NEW.prenom
WHERE cu.utilisateur_id = NEW.id
  AND NEW.nom <> '' AND NEW.prenom <> ''
  AND NOT (NEW.nom <=> OLD.nom AND NEW.prenom <=> OLD.prenom)
  AND NOT (c.nom <=> NEW.nom AND c.prenom <=> NEW.prenom);

-- -----------------------------------------------------
-- 6. Triggers : administrateurs / receptionnistes
-- -----------------------------------------------------
DROP TRIGGER IF EXISTS gss_admin_apres_insert;
CREATE TRIGGER gss_admin_apres_insert
AFTER INSERT ON utilisateurs
FOR EACH ROW
INSERT INTO administrateurs (id, num_admin)
SELECT NEW.id, CONCAT('ADM-', LPAD(NEW.id, 6, '0')) FROM DUAL
WHERE NEW.type = 'ADMINISTRATEUR';

DROP TRIGGER IF EXISTS gss_reception_apres_insert;
CREATE TRIGGER gss_reception_apres_insert
AFTER INSERT ON utilisateurs
FOR EACH ROW
INSERT INTO receptionnistes (id, matricule_recep, horaire_travail)
SELECT NEW.id, NEW.id, NULL FROM DUAL
WHERE NEW.type = 'RECEPTIONNISTE';

DROP TRIGGER IF EXISTS gss_admin_apres_update_delete;
CREATE TRIGGER gss_admin_apres_update_delete
AFTER UPDATE ON utilisateurs
FOR EACH ROW
DELETE FROM administrateurs
WHERE id = OLD.id AND NEW.type <> 'ADMINISTRATEUR';

DROP TRIGGER IF EXISTS gss_reception_apres_update_delete;
CREATE TRIGGER gss_reception_apres_update_delete
AFTER UPDATE ON utilisateurs
FOR EACH ROW
DELETE FROM receptionnistes
WHERE id = OLD.id AND NEW.type <> 'RECEPTIONNISTE';

DROP TRIGGER IF EXISTS gss_admin_apres_update_insert;
CREATE TRIGGER gss_admin_apres_update_insert
AFTER UPDATE ON utilisateurs
FOR EACH ROW
INSERT INTO administrateurs (id, num_admin)
SELECT NEW.id, CONCAT('ADM-', LPAD(NEW.id, 6, '0')) FROM DUAL
WHERE NEW.type = 'ADMINISTRATEUR' AND OLD.type <> 'ADMINISTRATEUR';

DROP TRIGGER IF EXISTS gss_reception_apres_update_insert;
CREATE TRIGGER gss_reception_apres_update_insert
AFTER UPDATE ON utilisateurs
FOR EACH ROW
INSERT INTO receptionnistes (id, matricule_recep, horaire_travail)
SELECT NEW.id, NEW.id, NULL FROM DUAL
WHERE NEW.type = 'RECEPTIONNISTE' AND OLD.type <> 'RECEPTIONNISTE';

-- -----------------------------------------------------
-- 7. Triggers : adhérents (utilisateurs + membres)
-- -----------------------------------------------------
DROP TRIGGER IF EXISTS gss_utilisateurs_membre_lien_apres_insert;
CREATE TRIGGER gss_utilisateurs_membre_lien_apres_insert
AFTER INSERT ON utilisateurs
FOR EACH ROW
UPDATE membres m SET m.utilisateur_id = NEW.id
WHERE NEW.numero_membre IS NOT NULL AND m.numero_membre = NEW.numero_membre;

DROP TRIGGER IF EXISTS gss_utilisateurs_adherent_apres_insert;
CREATE TRIGGER gss_utilisateurs_adherent_apres_insert
AFTER INSERT ON utilisateurs
FOR EACH ROW
INSERT INTO adherents (id, numero_adherent, membre_id, adresse, date_inscription, statut)
SELECT NEW.id, m.numero_membre, m.id, m.adresse, m.date_inscription, m.statut
FROM membres m
WHERE m.numero_membre = NEW.numero_membre
  AND NOT EXISTS (SELECT 1 FROM adherents a WHERE a.membre_id = m.id);

DROP TRIGGER IF EXISTS gss_membres_lien_apres_insert;
CREATE TRIGGER gss_membres_lien_apres_insert
AFTER INSERT ON membres
FOR EACH ROW
UPDATE membres
SET utilisateur_id = (SELECT u.id FROM utilisateurs u
                      WHERE u.numero_membre = NEW.numero_membre LIMIT 1)
WHERE id = NEW.id;

DROP TRIGGER IF EXISTS gss_membres_adherent_apres_insert;
CREATE TRIGGER gss_membres_adherent_apres_insert
AFTER INSERT ON membres
FOR EACH ROW
INSERT INTO adherents (id, numero_adherent, membre_id, adresse, date_inscription, statut)
SELECT u.id, NEW.numero_membre, NEW.id, NEW.adresse, NEW.date_inscription, NEW.statut
FROM utilisateurs u
WHERE u.numero_membre = NEW.numero_membre
  AND NOT EXISTS (SELECT 1 FROM adherents a WHERE a.membre_id = NEW.id);

DROP TRIGGER IF EXISTS gss_membres_adherent_apres_update;
CREATE TRIGGER gss_membres_adherent_apres_update
AFTER UPDATE ON membres
FOR EACH ROW
UPDATE adherents a
SET a.numero_adherent = NEW.numero_membre,
    a.adresse = NEW.adresse,
    a.date_inscription = NEW.date_inscription,
    a.statut = NEW.statut
WHERE a.membre_id = NEW.id;

-- =====================================================
-- Contrôles après exécution :
-- SELECT u.id, u.type, u.nom, u.prenom FROM utilisateurs u;
-- SELECT * FROM administrateurs;  SELECT * FROM receptionnistes;
-- SELECT a.id, a.numero_adherent, m.nom, m.prenom
-- FROM adherents a JOIN membres m ON m.id = a.membre_id;
-- =====================================================
