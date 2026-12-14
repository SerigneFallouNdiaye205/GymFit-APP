-- Certaines bases ont deja recu ces champs via l'ancien script V4.
-- Les ajouts conditionnels permettent d'appliquer la migration sans dupliquer
-- les colonnes sur ces bases; les valeurs par defaut conservent les anciennes
-- seances.
SET @migration_schema = DATABASE();

SET @migration_sql = IF(
    (SELECT COUNT(*) FROM information_schema.columns
     WHERE table_schema = @migration_schema AND table_name = 'seances'
       AND column_name = 'type_seance') = 0,
    'ALTER TABLE seances ADD COLUMN type_seance VARCHAR(50) NOT NULL DEFAULT ''Fitness''',
    'SELECT 1'
);
PREPARE migration_statement FROM @migration_sql;
EXECUTE migration_statement;
DEALLOCATE PREPARE migration_statement;

SET @migration_sql = IF(
    (SELECT COUNT(*) FROM information_schema.columns
     WHERE table_schema = @migration_schema AND table_name = 'seances'
       AND column_name = 'niveau') = 0,
    'ALTER TABLE seances ADD COLUMN niveau VARCHAR(50) NOT NULL DEFAULT ''Tous niveaux''',
    'SELECT 1'
);
PREPARE migration_statement FROM @migration_sql;
EXECUTE migration_statement;
DEALLOCATE PREPARE migration_statement;

SET @migration_sql = IF(
    (SELECT COUNT(*) FROM information_schema.columns
     WHERE table_schema = @migration_schema AND table_name = 'seances'
       AND column_name = 'annulee') = 0,
    'ALTER TABLE seances ADD COLUMN annulee TINYINT(1) NOT NULL DEFAULT 0',
    'SELECT 1'
);
PREPARE migration_statement FROM @migration_sql;
EXECUTE migration_statement;
DEALLOCATE PREPARE migration_statement;
