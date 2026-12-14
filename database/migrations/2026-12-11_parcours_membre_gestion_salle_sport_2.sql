-- Tables utilisees par ParcoursMembreService pour charger le dossier membre.
-- Cible explicite : base utilisee par l'application.
-- Les CREATE IF NOT EXISTS conservent les tables et donnees deja presentes.
USE `gestion_salle_sport`;

CREATE TABLE IF NOT EXISTS programmes (
    id INT AUTO_INCREMENT PRIMARY KEY,
    membre_id INT NOT NULL,
    coach_id INT NOT NULL,
    titre VARCHAR(120) NOT NULL,
    description TEXT NULL,
    statut VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    version_active_id INT NULL,
    cree_le DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_programmes_membre_statut (membre_id, statut),
    INDEX idx_programmes_coach (coach_id),
    CONSTRAINT fk_programmes_membre
        FOREIGN KEY (membre_id) REFERENCES membres(id) ON DELETE CASCADE,
    CONSTRAINT fk_programmes_coach
        FOREIGN KEY (coach_id) REFERENCES coachs(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS programme_versions (
    id INT AUTO_INCREMENT PRIMARY KEY,
    programme_id INT NOT NULL,
    numero_version INT NOT NULL,
    note_coach TEXT NULL,
    auteur_coach_id INT NULL,
    cree_le DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uq_programme_versions_numero (programme_id, numero_version),
    CONSTRAINT fk_programme_versions_programme
        FOREIGN KEY (programme_id) REFERENCES programmes(id) ON DELETE CASCADE,
    CONSTRAINT fk_programme_versions_coach
        FOREIGN KEY (auteur_coach_id) REFERENCES coachs(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS programme_entrainements (
    id INT AUTO_INCREMENT PRIMARY KEY,
    programme_version_id INT NOT NULL,
    titre VARCHAR(120) NOT NULL,
    ordre INT NOT NULL,
    UNIQUE KEY uq_programme_entrainements_ordre (programme_version_id, ordre),
    CONSTRAINT fk_programme_entrainements_version
        FOREIGN KEY (programme_version_id) REFERENCES programme_versions(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS exercices (
    id INT AUTO_INCREMENT PRIMARY KEY,
    nom VARCHAR(150) NOT NULL,
    unite_metrique VARCHAR(40) NULL,
    actif TINYINT(1) NOT NULL DEFAULT 1,
    UNIQUE KEY uq_exercices_nom (nom)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS prescriptions_exercices (
    id INT AUTO_INCREMENT PRIMARY KEY,
    programme_version_id INT NOT NULL,
    programme_entrainement_id INT NOT NULL,
    exercice_id INT NOT NULL,
    ordre INT NOT NULL,
    consigne TEXT NULL,
    series INT NULL,
    repetitions INT NULL,
    charge DECIMAL(12,3) NULL,
    unite_charge VARCHAR(30) NULL,
    repos_secondes INT NULL,
    code_metrique VARCHAR(50) NULL,
    unite_metrique VARCHAR(40) NULL,
    INDEX idx_prescriptions_version_ordre (programme_version_id, ordre),
    INDEX idx_prescriptions_entrainement (programme_entrainement_id, ordre),
    CONSTRAINT fk_prescriptions_version
        FOREIGN KEY (programme_version_id) REFERENCES programme_versions(id) ON DELETE CASCADE,
    CONSTRAINT fk_prescriptions_entrainement
        FOREIGN KEY (programme_entrainement_id) REFERENCES programme_entrainements(id) ON DELETE CASCADE,
    CONSTRAINT fk_prescriptions_exercice
        FOREIGN KEY (exercice_id) REFERENCES exercices(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS entrainements (
    id INT AUTO_INCREMENT PRIMARY KEY,
    membre_id INT NOT NULL,
    programme_version_id INT NOT NULL,
    programme_entrainement_id INT NULL,
    titre_snapshot VARCHAR(120) NOT NULL,
    numero_version_snapshot INT NOT NULL,
    statut VARCHAR(20) NOT NULL DEFAULT 'IN_PROGRESS',
    commence_le DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    termine_le DATETIME NULL,
    note_membre TEXT NULL,
    INDEX idx_entrainements_membre_date (membre_id, commence_le),
    INDEX idx_entrainements_membre_statut (membre_id, statut),
    INDEX idx_entrainements_plan_statut (membre_id, programme_entrainement_id, statut),
    CONSTRAINT fk_entrainements_membre
        FOREIGN KEY (membre_id) REFERENCES membres(id) ON DELETE CASCADE,
    CONSTRAINT fk_entrainements_version
        FOREIGN KEY (programme_version_id) REFERENCES programme_versions(id),
    CONSTRAINT fk_entrainements_plan
        FOREIGN KEY (programme_entrainement_id) REFERENCES programme_entrainements(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS entrainement_exercices (
    id INT AUTO_INCREMENT PRIMARY KEY,
    entrainement_id INT NOT NULL,
    exercice_id INT NULL,
    exercice_nom_snapshot VARCHAR(150) NOT NULL,
    prescription_snapshot LONGTEXT NULL,
    repetitions_effectuees INT NULL,
    charge_effectuee DECIMAL(12,3) NULL,
    note TEXT NULL,
    INDEX idx_entrainement_exercices_entrainement (entrainement_id, id),
    CONSTRAINT fk_entrainement_exercices_entrainement
        FOREIGN KEY (entrainement_id) REFERENCES entrainements(id) ON DELETE CASCADE,
    CONSTRAINT fk_entrainement_exercices_exercice
        FOREIGN KEY (exercice_id) REFERENCES exercices(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS objectifs (
    id INT AUTO_INCREMENT PRIMARY KEY,
    membre_id INT NOT NULL,
    coach_id INT NOT NULL,
    titre VARCHAR(120) NOT NULL,
    description TEXT NULL,
    mesurable TINYINT(1) NOT NULL DEFAULT 0,
    direction VARCHAR(20) NOT NULL,
    code_metrique VARCHAR(50) NULL,
    unite VARCHAR(40) NULL,
    cible DECIMAL(12,3) NULL,
    cible_binaire TINYINT(1) NULL,
    exercice_id INT NULL,
    statut VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    debut DATE NOT NULL,
    echeance DATE NULL,
    cree_le DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_objectifs_membre_debut (membre_id, debut, id),
    INDEX idx_objectifs_membre_statut (membre_id, statut),
    CONSTRAINT fk_objectifs_membre
        FOREIGN KEY (membre_id) REFERENCES membres(id) ON DELETE CASCADE,
    CONSTRAINT fk_objectifs_coach
        FOREIGN KEY (coach_id) REFERENCES coachs(id),
    CONSTRAINT fk_objectifs_exercice
        FOREIGN KEY (exercice_id) REFERENCES exercices(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Une table objectifs plus ancienne peut deja exister pour la liste simple
-- des objectifs. CREATE IF NOT EXISTS ne la mettrait pas a niveau.
DROP PROCEDURE IF EXISTS gss_completer_exercices_parcours;

DELIMITER //
CREATE PROCEDURE gss_completer_exercices_parcours()
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'exercices'
          AND COLUMN_NAME = 'nom'
    ) THEN
        ALTER TABLE exercices ADD COLUMN nom VARCHAR(150) NULL;
    END IF;
END//
DELIMITER ;

CALL gss_completer_exercices_parcours();
DROP PROCEDURE gss_completer_exercices_parcours;

DROP PROCEDURE IF EXISTS gss_completer_objectifs_parcours;

DELIMITER //
CREATE PROCEDURE gss_completer_objectifs_parcours()
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'objectifs'
          AND COLUMN_NAME = 'membre_id'
    ) THEN
        ALTER TABLE objectifs ADD COLUMN membre_id INT NULL;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'objectifs'
          AND COLUMN_NAME = 'coach_id'
    ) THEN
        ALTER TABLE objectifs ADD COLUMN coach_id INT NULL;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'objectifs'
          AND COLUMN_NAME = 'titre'
    ) THEN
        ALTER TABLE objectifs ADD COLUMN titre VARCHAR(120) NULL;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'objectifs'
          AND COLUMN_NAME = 'description'
    ) THEN
        ALTER TABLE objectifs ADD COLUMN description TEXT NULL;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'objectifs'
          AND COLUMN_NAME = 'mesurable'
    ) THEN
        ALTER TABLE objectifs
            ADD COLUMN mesurable TINYINT(1) NOT NULL DEFAULT 0;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'objectifs'
          AND COLUMN_NAME = 'direction'
    ) THEN
        ALTER TABLE objectifs
            ADD COLUMN direction VARCHAR(20) NOT NULL DEFAULT 'BINARY';
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'objectifs'
          AND COLUMN_NAME = 'code_metrique'
    ) THEN
        ALTER TABLE objectifs ADD COLUMN code_metrique VARCHAR(50) NULL;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'objectifs'
          AND COLUMN_NAME = 'unite'
    ) THEN
        ALTER TABLE objectifs ADD COLUMN unite VARCHAR(40) NULL;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'objectifs'
          AND COLUMN_NAME = 'cible'
    ) THEN
        ALTER TABLE objectifs ADD COLUMN cible DECIMAL(12,3) NULL;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'objectifs'
          AND COLUMN_NAME = 'cible_binaire'
    ) THEN
        ALTER TABLE objectifs ADD COLUMN cible_binaire TINYINT(1) NULL;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'objectifs'
          AND COLUMN_NAME = 'exercice_id'
    ) THEN
        ALTER TABLE objectifs ADD COLUMN exercice_id INT NULL;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'objectifs'
          AND COLUMN_NAME = 'statut'
    ) THEN
        ALTER TABLE objectifs
            ADD COLUMN statut VARCHAR(20) NOT NULL DEFAULT 'ACTIVE';
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'objectifs'
          AND COLUMN_NAME = 'debut'
    ) THEN
        ALTER TABLE objectifs ADD COLUMN debut DATE NULL;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'objectifs'
          AND COLUMN_NAME = 'echeance'
    ) THEN
        ALTER TABLE objectifs ADD COLUMN echeance DATE NULL;
    END IF;

    UPDATE objectifs SET debut = CURDATE() WHERE debut IS NULL;
END//
DELIMITER ;

CALL gss_completer_objectifs_parcours();
DROP PROCEDURE gss_completer_objectifs_parcours;

CREATE TABLE IF NOT EXISTS performances (
    id INT AUTO_INCREMENT PRIMARY KEY,
    entrainement_exercice_id INT NOT NULL,
    coach_id INT NULL,
    source VARCHAR(20) NOT NULL,
    statut_validation VARCHAR(20) NOT NULL DEFAULT 'EN_ATTENTE',
    code_metrique VARCHAR(50) NOT NULL,
    valeur DECIMAL(12,3) NULL,
    valeur_binaire TINYINT(1) NULL,
    unite VARCHAR(40) NULL,
    enregistre_le DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    valide_le DATETIME NULL,
    valide_par_utilisateur_id INT NULL,
    commentaire_validation VARCHAR(500) NULL,
    INDEX idx_performances_entrainement_metrique
        (entrainement_exercice_id, code_metrique, statut_validation),
    INDEX idx_performances_date (enregistre_le),
    CONSTRAINT fk_performances_entrainement_exercice
        FOREIGN KEY (entrainement_exercice_id) REFERENCES entrainement_exercices(id) ON DELETE CASCADE,
    CONSTRAINT fk_performances_coach
        FOREIGN KEY (coach_id) REFERENCES coachs(id) ON DELETE SET NULL,
    CONSTRAINT fk_performances_validateur
        FOREIGN KEY (valide_par_utilisateur_id) REFERENCES utilisateurs(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- La table performances peut exister dans un schema precedent sans les
-- colonnes du suivi valide par coach. Les anciennes mesures sont conservees
-- comme mesures historiques du coach lorsqu'il faut ajouter ces champs.
DROP PROCEDURE IF EXISTS gss_completer_performances_parcours;

DELIMITER //
CREATE PROCEDURE gss_completer_performances_parcours()
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'performances'
          AND COLUMN_NAME = 'entrainement_exercice_id'
    ) THEN
        ALTER TABLE performances ADD COLUMN entrainement_exercice_id INT NULL;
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
          AND COLUMN_NAME = 'code_metrique'
    ) THEN
        ALTER TABLE performances ADD COLUMN code_metrique VARCHAR(50) NULL;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'performances'
          AND COLUMN_NAME = 'valeur'
    ) THEN
        ALTER TABLE performances ADD COLUMN valeur DECIMAL(12,3) NULL;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'performances'
          AND COLUMN_NAME = 'valeur_binaire'
    ) THEN
        ALTER TABLE performances ADD COLUMN valeur_binaire TINYINT(1) NULL;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'performances'
          AND COLUMN_NAME = 'unite'
    ) THEN
        ALTER TABLE performances ADD COLUMN unite VARCHAR(40) NULL;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'performances'
          AND COLUMN_NAME = 'enregistre_le'
    ) THEN
        ALTER TABLE performances
            ADD COLUMN enregistre_le DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP;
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
          AND COLUMN_NAME = 'valide_par_utilisateur_id'
    ) THEN
        ALTER TABLE performances ADD COLUMN valide_par_utilisateur_id INT NULL;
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

CALL gss_completer_performances_parcours();
DROP PROCEDURE gss_completer_performances_parcours;

CREATE TABLE IF NOT EXISTS historique_objectifs (
    id INT AUTO_INCREMENT PRIMARY KEY,
    objectif_id INT NOT NULL,
    ancien_statut VARCHAR(20) NULL,
    nouveau_statut VARCHAR(20) NOT NULL,
    modifie_par_utilisateur_id INT NOT NULL,
    modifie_le DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    commentaire VARCHAR(500) NULL,
    INDEX idx_historique_objectifs_date (objectif_id, modifie_le),
    CONSTRAINT fk_historique_objectifs_objectif
        FOREIGN KEY (objectif_id) REFERENCES objectifs(id) ON DELETE CASCADE,
    CONSTRAINT fk_historique_objectifs_utilisateur
        FOREIGN KEY (modifie_par_utilisateur_id) REFERENCES utilisateurs(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS propositions_objectifs (
    id INT AUTO_INCREMENT PRIMARY KEY,
    membre_id INT NOT NULL,
    titre VARCHAR(120) NOT NULL,
    description TEXT NULL,
    echeance DATE NULL,
    statut VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    objectif_id INT NULL,
    commentaire_coach VARCHAR(500) NULL,
    cree_le DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    traite_le DATETIME NULL,
    INDEX idx_propositions_objectifs_membre_date (membre_id, cree_le),
    CONSTRAINT fk_propositions_objectifs_membre
        FOREIGN KEY (membre_id) REFERENCES membres(id) ON DELETE CASCADE,
    CONSTRAINT fk_propositions_objectifs_objectif
        FOREIGN KEY (objectif_id) REFERENCES objectifs(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS notifications (
    id INT AUTO_INCREMENT PRIMARY KEY,
    utilisateur_id INT NOT NULL,
    membre_id INT NOT NULL,
    titre VARCHAR(160) NOT NULL,
    message TEXT NOT NULL,
    cree_le DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    lue_le DATETIME NULL,
    INDEX idx_notifications_membre_date (membre_id, cree_le),
    INDEX idx_notifications_utilisateur_lue (utilisateur_id, lue_le),
    CONSTRAINT fk_notifications_parcours_utilisateur
        FOREIGN KEY (utilisateur_id) REFERENCES utilisateurs(id) ON DELETE CASCADE,
    CONSTRAINT fk_notifications_parcours_membre
        FOREIGN KEY (membre_id) REFERENCES membres(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Certaines bases historiques ont deja notifications, mais sans membre_id.
DROP PROCEDURE IF EXISTS gss_completer_notifications_parcours;

DELIMITER //
CREATE PROCEDURE gss_completer_notifications_parcours()
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'notifications'
          AND COLUMN_NAME = 'utilisateur_id'
    ) THEN
        ALTER TABLE notifications ADD COLUMN utilisateur_id INT NULL;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'notifications'
          AND COLUMN_NAME = 'membre_id'
    ) THEN
        ALTER TABLE notifications ADD COLUMN membre_id INT NULL;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'notifications'
          AND COLUMN_NAME = 'titre'
    ) THEN
        ALTER TABLE notifications ADD COLUMN titre VARCHAR(160) NULL;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'notifications'
          AND COLUMN_NAME = 'message'
    ) THEN
        ALTER TABLE notifications ADD COLUMN message TEXT NULL;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'notifications'
          AND COLUMN_NAME = 'cree_le'
    ) THEN
        ALTER TABLE notifications
            ADD COLUMN cree_le DATETIME NULL DEFAULT CURRENT_TIMESTAMP;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'notifications'
          AND COLUMN_NAME = 'lue_le'
    ) THEN
        ALTER TABLE notifications ADD COLUMN lue_le DATETIME NULL;
    END IF;
END//
DELIMITER ;

CALL gss_completer_notifications_parcours();
DROP PROCEDURE gss_completer_notifications_parcours;

-- Complete les colonnes lues par l'ecran membre sur une table de presence
-- deja existante, sans toucher aux enregistrements.
CREATE TABLE IF NOT EXISTS presences_physiques (
    id INT AUTO_INCREMENT PRIMARY KEY,
    membre_id INT NOT NULL,
    enregistre_par_utilisateur_id INT NULL,
    present_le DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    source VARCHAR(30) NULL,
    note VARCHAR(255) NULL,
    resultat VARCHAR(20) NOT NULL DEFAULT 'ACCEPTE',
    motif VARCHAR(255) NULL,
    INDEX idx_presences_physiques_membre_date (membre_id, present_le),
    INDEX idx_presences_physiques_resultat (resultat, present_le),
    CONSTRAINT fk_presences_physiques_membre
        FOREIGN KEY (membre_id) REFERENCES membres(id) ON DELETE CASCADE,
    CONSTRAINT fk_presences_physiques_utilisateur
        FOREIGN KEY (enregistre_par_utilisateur_id) REFERENCES utilisateurs(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

DROP PROCEDURE IF EXISTS gss_completer_presences_parcours;

DELIMITER //
CREATE PROCEDURE gss_completer_presences_parcours()
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'presences_physiques'
          AND COLUMN_NAME = 'membre_id'
    ) THEN
        ALTER TABLE presences_physiques ADD COLUMN membre_id INT NULL;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'presences_physiques'
          AND COLUMN_NAME = 'enregistre_par_utilisateur_id'
    ) THEN
        ALTER TABLE presences_physiques
            ADD COLUMN enregistre_par_utilisateur_id INT NULL;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'presences_physiques'
          AND COLUMN_NAME = 'present_le'
    ) THEN
        ALTER TABLE presences_physiques ADD COLUMN present_le DATETIME NULL;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'presences_physiques'
          AND COLUMN_NAME = 'source'
    ) THEN
        ALTER TABLE presences_physiques ADD COLUMN source VARCHAR(30) NULL;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'presences_physiques'
          AND COLUMN_NAME = 'note'
    ) THEN
        ALTER TABLE presences_physiques ADD COLUMN note VARCHAR(255) NULL;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'presences_physiques'
          AND COLUMN_NAME = 'resultat'
    ) THEN
        ALTER TABLE presences_physiques
            ADD COLUMN resultat VARCHAR(20) NOT NULL DEFAULT 'ACCEPTE';
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'presences_physiques'
          AND COLUMN_NAME = 'motif'
    ) THEN
        ALTER TABLE presences_physiques ADD COLUMN motif VARCHAR(255) NULL;
    END IF;
END//
DELIMITER ;

CALL gss_completer_presences_parcours();
DROP PROCEDURE gss_completer_presences_parcours;

CREATE TABLE IF NOT EXISTS coach_utilisateurs (
    coach_id INT NOT NULL,
    utilisateur_id INT NOT NULL,
    PRIMARY KEY (coach_id),
    UNIQUE KEY uq_coach_utilisateurs_utilisateur (utilisateur_id),
    CONSTRAINT fk_coach_utilisateurs_coach
        FOREIGN KEY (coach_id) REFERENCES coachs(id) ON DELETE CASCADE,
    CONSTRAINT fk_coach_utilisateurs_utilisateur
        FOREIGN KEY (utilisateur_id) REFERENCES utilisateurs(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS coach_membres (
    coach_id INT NOT NULL,
    membre_id INT NOT NULL,
    actif TINYINT(1) NOT NULL DEFAULT 1,
    affecte_le DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (coach_id, membre_id),
    INDEX idx_coach_membres_membre_actif (membre_id, actif),
    CONSTRAINT fk_coach_membres_coach
        FOREIGN KEY (coach_id) REFERENCES coachs(id) ON DELETE CASCADE,
    CONSTRAINT fk_coach_membres_membre
        FOREIGN KEY (membre_id) REFERENCES membres(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
