-- V12 : Formules d'abonnement (référentiel tarifaire du modèle cible).
--
-- Migration NON destructive :
--   * crée la table formules_abonnement si elle n'existe pas ;
--   * ajoute une colonne nullable abonnements.formule_id (le type/prix
--     existants restent la source de vérité pour l'application actuelle) ;
--   * renseigne formule_id pour les abonnements dont le type correspond ;
--   * ne supprime ni ne rend obligatoire aucune colonne existante.
--
-- Compatible MySQL 8.4 et MariaDB : les ajouts conditionnels passent par
-- information_schema car MySQL n'accepte pas ADD COLUMN IF NOT EXISTS.

CREATE TABLE IF NOT EXISTS formules_abonnement (
  id INT AUTO_INCREMENT PRIMARY KEY,
  nom VARCHAR(80) NOT NULL,
  type_abonnement VARCHAR(30) NOT NULL,
  duree_jours INT NOT NULL,
  prix DOUBLE NOT NULL,
  actif TINYINT(1) NOT NULL DEFAULT 1,
  UNIQUE KEY uk_formules_abonnement_type (type_abonnement)
) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_unicode_ci;

INSERT IGNORE INTO formules_abonnement (nom, type_abonnement, duree_jours, prix, actif) VALUES
  ('Journalier',    'JOURNALIER',    1,   1000, 1),
  ('Hebdomadaire',  'HEBDOMADAIRE',  7,   5000, 1),
  ('Mensuel',       'MENSUEL',       30, 15000, 1),
  ('Trimestriel',   'TRIMESTRIEL',   90, 40000, 1),
  ('Semestriel',    'SEMESTRIEL',    180, 75000, 1),
  ('Annuel',        'ANNUEL',        365, 150000, 1);

SET @colonne_formule := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'abonnements'
    AND COLUMN_NAME = 'formule_id'
);
SET @sql := IF(@colonne_formule = 0,
  'ALTER TABLE abonnements ADD COLUMN formule_id INT NULL AFTER statut',
  'DO 0');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @fk_formule := (
  SELECT COUNT(*) FROM information_schema.TABLE_CONSTRAINTS
  WHERE CONSTRAINT_SCHEMA = DATABASE()
    AND TABLE_NAME = 'abonnements'
    AND CONSTRAINT_NAME = 'fk_abonnements_formule'
);
SET @sql := IF(@fk_formule = 0,
  'ALTER TABLE abonnements ADD CONSTRAINT fk_abonnements_formule FOREIGN KEY (formule_id) REFERENCES formules_abonnement(id)',
  'DO 0');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

UPDATE abonnements a
JOIN formules_abonnement f ON f.type_abonnement = a.type
SET a.formule_id = f.id
WHERE a.formule_id IS NULL;
