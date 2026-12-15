-- ============================================================
-- GYMFIT - SCRIPT SQL COMPLET
-- Base : gestion_salle_sport
-- Regroupe les migrations et le schema reel utilise par l'app.
-- Compatible MariaDB 10.11+ / MySQL 8.0+.
-- Script idempotent : CREATE IF NOT EXISTS et ajouts conditionnels.
-- ============================================================

CREATE DATABASE IF NOT EXISTS gestion_salle_sport
  CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE gestion_salle_sport;

-- ============================================================
-- 1. UTILISATEURS ET FICHES
-- ============================================================

CREATE TABLE IF NOT EXISTS utilisateurs (
    id INT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(50) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    type VARCHAR(30) NOT NULL,
    statut VARCHAR(20) NOT NULL DEFAULT 'ACTIF',
    numero_membre VARCHAR(20) NULL,
    changement_mot_de_passe_requis TINYINT(1) NOT NULL DEFAULT 0,
    nom VARCHAR(80) NULL,
    prenom VARCHAR(80) NULL,
    email VARCHAR(120) NULL,
    telephone VARCHAR(30) NULL,
    sexe VARCHAR(10) NULL,
    date_naissance DATE NULL,
    photo VARCHAR(255) NULL,
    date_derniere_connexion DATETIME NULL,
    UNIQUE KEY uq_utilisateurs_username (username),
    UNIQUE KEY uq_utilisateurs_numero_membre (numero_membre),
    INDEX idx_utilisateurs_type_statut (type, statut)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS membres (
    id INT AUTO_INCREMENT PRIMARY KEY,
    numero_membre VARCHAR(20) NOT NULL,
    nom VARCHAR(80) NOT NULL,
    prenom VARCHAR(80) NOT NULL,
    sexe CHAR(1) NULL,
    date_naissance DATE NULL,
    telephone VARCHAR(30) NOT NULL,
    email VARCHAR(120) NULL,
    adresse VARCHAR(255) NULL,
    photo VARCHAR(255) NULL,
    date_inscription DATE NOT NULL,
    statut VARCHAR(20) NOT NULL DEFAULT 'ACTIF',
    objectif VARCHAR(30) NULL,
    poids DECIMAL(5,2) NULL,
    taille DECIMAL(5,2) NULL,
    qr_token VARCHAR(36) NULL,
    UNIQUE KEY uq_membres_numero (numero_membre),
    UNIQUE KEY uq_membres_qr_token (qr_token),
    INDEX idx_membres_nom_prenom (nom, prenom),
    INDEX idx_membres_statut (statut)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS coachs (
    id INT AUTO_INCREMENT PRIMARY KEY,
    nom VARCHAR(80) NOT NULL,
    prenom VARCHAR(80) NOT NULL,
    telephone VARCHAR(30) NULL,
    email VARCHAR(120) NULL,
    specialite VARCHAR(80) NULL,
    salaire DOUBLE NULL,
    disponibilite VARCHAR(100) NULL,
    photo VARCHAR(255) NULL,
    INDEX idx_coachs_nom_prenom (nom, prenom)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS administrateurs (
    id INT PRIMARY KEY,
    num_admin VARCHAR(30) NOT NULL UNIQUE,
    CONSTRAINT fk_administrateurs_utilisateur
        FOREIGN KEY (id) REFERENCES utilisateurs(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS receptionnistes (
    id INT PRIMARY KEY,
    matricule_recep VARCHAR(30) NULL,
    horaire_travail VARCHAR(100) NULL,
    CONSTRAINT fk_receptionnistes_utilisateur
        FOREIGN KEY (id) REFERENCES utilisateurs(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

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

-- ============================================================
-- 2. ABONNEMENTS ET FORMULES
-- ============================================================

CREATE TABLE IF NOT EXISTS formules_abonnement (
    id INT AUTO_INCREMENT PRIMARY KEY,
    nom VARCHAR(80) NOT NULL,
    type_abonnement VARCHAR(30) NOT NULL,
    duree_jours INT NOT NULL,
    prix DOUBLE NOT NULL,
    actif TINYINT(1) NOT NULL DEFAULT 1,
    UNIQUE KEY uq_formules_type (type_abonnement)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS abonnements (
    id INT AUTO_INCREMENT PRIMARY KEY,
    membre_id INT NOT NULL,
    type VARCHAR(20) NOT NULL,
    prix DOUBLE NOT NULL,
    date_debut DATE NOT NULL,
    date_fin DATE NOT NULL,
    statut VARCHAR(30) NOT NULL DEFAULT 'ACTIF',
    formule_id INT NULL,
    INDEX idx_abonnements_membre_dates (membre_id, date_debut, date_fin),
    INDEX idx_abonnements_statut_fin (statut, date_fin),
    CONSTRAINT fk_abonnements_membre
        FOREIGN KEY (membre_id) REFERENCES membres(id) ON DELETE CASCADE,
    CONSTRAINT fk_abonnements_formule
        FOREIGN KEY (formule_id) REFERENCES formules_abonnement(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT IGNORE INTO formules_abonnement
    (nom, type_abonnement, duree_jours, prix, actif)
VALUES
    ('Journalier', 'JOURNALIER', 1, 1000, 1),
    ('Hebdomadaire', 'HEBDOMADAIRE', 7, 5000, 1),
    ('Mensuel', 'MENSUEL', 30, 15000, 1),
    ('Trimestriel', 'TRIMESTRIEL', 90, 40000, 1),
    ('Semestriel', 'SEMESTRIEL', 180, 75000, 1),
    ('Annuel', 'ANNUEL', 365, 150000, 1);

UPDATE abonnements a
JOIN formules_abonnement f ON f.type_abonnement = a.type
SET a.formule_id = f.id
WHERE a.formule_id IS NULL;

-- ============================================================
-- 3. SEANCES ET INSCRIPTIONS
-- ============================================================

CREATE TABLE IF NOT EXISTS seances (
    id INT AUTO_INCREMENT PRIMARY KEY,
    coach_id INT NOT NULL,
    nom VARCHAR(100) NOT NULL,
    type_seance VARCHAR(30) NOT NULL DEFAULT 'FITNESS',
    niveau VARCHAR(30) NULL,
    date_seance DATE NOT NULL,
    heure_debut TIME NOT NULL,
    heure_fin TIME NOT NULL,
    salle VARCHAR(50) NULL,
    capacite INT NOT NULL,
    annulee TINYINT(1) NOT NULL DEFAULT 0,
    INDEX idx_seances_date_coach (date_seance, coach_id),
    INDEX idx_seances_annulee (annulee),
    CONSTRAINT fk_seances_coach
        FOREIGN KEY (coach_id) REFERENCES coachs(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS inscriptions_seances (
    id INT AUTO_INCREMENT PRIMARY KEY,
    seance_id INT NOT NULL,
    membre_id INT NOT NULL,
    statut VARCHAR(20) NOT NULL DEFAULT 'CONFIRMEE',
    date_inscription DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uq_inscriptions_seance_membre (seance_id, membre_id),
    INDEX idx_inscriptions_membre_seance (membre_id, seance_id),
    INDEX idx_inscriptions_statut (statut),
    CONSTRAINT fk_inscriptions_seance
        FOREIGN KEY (seance_id) REFERENCES seances(id) ON DELETE CASCADE,
    CONSTRAINT fk_inscriptions_membre
        FOREIGN KEY (membre_id) REFERENCES membres(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================
-- 4. PAIEMENTS
-- ============================================================

CREATE TABLE IF NOT EXISTS paiements (
    id INT AUTO_INCREMENT PRIMARY KEY,
    membre_id INT NOT NULL,
    abonnement_id INT NULL,
    montant DOUBLE NOT NULL,
    date_paiement DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    mode_paiement VARCHAR(30) NOT NULL,
    statut VARCHAR(20) NOT NULL DEFAULT 'PAYE',
    reference VARCHAR(60) NULL,
    token_paydunya VARCHAR(120) NULL,
    url_paydunya VARCHAR(512) NULL,
    UNIQUE KEY uq_paiements_reference (reference),
    INDEX idx_paiements_membre_date (membre_id, date_paiement),
    INDEX idx_paiements_statut_token (statut, token_paydunya),
    CONSTRAINT fk_paiements_membre
        FOREIGN KEY (membre_id) REFERENCES membres(id) ON DELETE CASCADE,
    CONSTRAINT fk_paiements_abonnement
        FOREIGN KEY (abonnement_id) REFERENCES abonnements(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS factures_paiement (
    id INT AUTO_INCREMENT PRIMARY KEY,
    numero_facture VARCHAR(30) NOT NULL,
    date_emission DATE NOT NULL,
    montant_total DOUBLE NOT NULL,
    sous_total DOUBLE NOT NULL,
    remise DOUBLE NOT NULL DEFAULT 0,
    type_facture VARCHAR(30) NOT NULL,
    statut VARCHAR(30) NOT NULL DEFAULT 'EN_ATTENTE',
    paiement_id INT NOT NULL,
    facture_origine_id INT NULL,
    chemin_pdf VARCHAR(512) NULL,
    UNIQUE KEY uq_factures_numero (numero_facture),
    UNIQUE KEY uq_factures_paiement_id (paiement_id),
    CONSTRAINT fk_factures_paiement
        FOREIGN KEY (paiement_id) REFERENCES paiements(id) ON DELETE CASCADE,
    CONSTRAINT fk_factures_origine
        FOREIGN KEY (facture_origine_id) REFERENCES factures_paiement(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS lignes_facture (
    id INT AUTO_INCREMENT PRIMARY KEY,
    facture_id INT NOT NULL,
    designation VARCHAR(255) NOT NULL,
    detail VARCHAR(500) NULL,
    quantite INT NOT NULL,
    prix_unitaire DOUBLE NOT NULL,
    INDEX idx_lignes_facture_facture (facture_id),
    CONSTRAINT fk_lignes_facture_facture
        FOREIGN KEY (facture_id) REFERENCES factures_paiement(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS compteurs_facture (
    annee INT NOT NULL PRIMARY KEY,
    dernier_numero INT NOT NULL DEFAULT 0
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================
-- 5. PRESENCES ET POINTAGE QR
-- ============================================================

CREATE TABLE IF NOT EXISTS presences_physiques (
    id INT AUTO_INCREMENT PRIMARY KEY,
    membre_id INT NOT NULL,
    enregistre_par_utilisateur_id INT NULL,
    present_le DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    source VARCHAR(30) NULL,
    note VARCHAR(255) NULL,
    resultat VARCHAR(20) NOT NULL DEFAULT 'ACCEPTE',
    motif VARCHAR(255) NULL,
    INDEX idx_presences_membre_date (membre_id, present_le),
    INDEX idx_presences_resultat_date (resultat, present_le),
    CONSTRAINT fk_presences_membre
        FOREIGN KEY (membre_id) REFERENCES membres(id) ON DELETE CASCADE,
    CONSTRAINT fk_presences_utilisateur
        FOREIGN KEY (enregistre_par_utilisateur_id) REFERENCES utilisateurs(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS scans_presence (
    id INT AUTO_INCREMENT PRIMARY KEY,
    contenu VARCHAR(255) NOT NULL,
    statut VARCHAR(20) NOT NULL,
    motif VARCHAR(255) NULL,
    membre_id INT NULL,
    utilisateur_id INT NULL,
    scan_le DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_scans_date (scan_le),
    CONSTRAINT fk_scans_membre
        FOREIGN KEY (membre_id) REFERENCES membres(id) ON DELETE SET NULL,
    CONSTRAINT fk_scans_utilisateur
        FOREIGN KEY (utilisateur_id) REFERENCES utilisateurs(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================
-- 6. PARCOURS SPORTIF
-- ============================================================

CREATE TABLE IF NOT EXISTS exercices (
    id INT AUTO_INCREMENT PRIMARY KEY,
    nom VARCHAR(150) NOT NULL,
    unite_metrique VARCHAR(40) NULL,
    actif TINYINT(1) NOT NULL DEFAULT 1,
    UNIQUE KEY uq_exercices_nom (nom)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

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
    INDEX idx_prescriptions_ordre (programme_entrainement_id, ordre),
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
    INDEX idx_entrainement_exercices_entrainement (entrainement_id),
    CONSTRAINT fk_entrainement_exercices_entrainement
        FOREIGN KEY (entrainement_id) REFERENCES entrainements(id) ON DELETE CASCADE,
    CONSTRAINT fk_entrainement_exercices_exercice
        FOREIGN KEY (exercice_id) REFERENCES exercices(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS objectifs (
    id INT AUTO_INCREMENT PRIMARY KEY,
    membre_id INT NOT NULL,
    coach_id INT NULL,
    titre VARCHAR(120) NOT NULL,
    description TEXT NULL,
    mesurable TINYINT(1) NOT NULL DEFAULT 0,
    direction VARCHAR(20) NOT NULL,
    code_metrique VARCHAR(50) NULL,
    unite VARCHAR(40) NULL,
    cible DECIMAL(12,3) NULL,
    cible_binaire TINYINT(1) NULL,
    exercice_id INT NULL,
    programme_id INT NULL,
    statut VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    debut DATE NOT NULL,
    echeance DATE NULL,
    cree_le DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_objectifs_membre_debut (membre_id, debut, id),
    INDEX idx_objectifs_membre_statut (membre_id, statut),
    INDEX idx_objectifs_programme (programme_id),
    CONSTRAINT fk_objectifs_membre
        FOREIGN KEY (membre_id) REFERENCES membres(id) ON DELETE CASCADE,
    CONSTRAINT fk_objectifs_coach
        FOREIGN KEY (coach_id) REFERENCES coachs(id) ON DELETE SET NULL,
    CONSTRAINT fk_objectifs_exercice
        FOREIGN KEY (exercice_id) REFERENCES exercices(id) ON DELETE SET NULL,
    CONSTRAINT fk_objectifs_programme
        FOREIGN KEY (programme_id) REFERENCES programmes(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS performances (
    id INT AUTO_INCREMENT PRIMARY KEY,
    entrainement_exercice_id INT NOT NULL,
    coach_id INT NULL,
    source VARCHAR(20) NOT NULL DEFAULT 'COACH',
    statut_validation VARCHAR(20) NOT NULL DEFAULT 'VALIDE',
    code_metrique VARCHAR(50) NOT NULL,
    valeur DECIMAL(12,3) NULL,
    valeur_binaire TINYINT(1) NULL,
    unite VARCHAR(40) NULL,
    enregistre_le DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    valide_le DATETIME NULL,
    valide_par_utilisateur_id INT NULL,
    commentaire_validation VARCHAR(500) NULL,
    INDEX idx_performances_ee_metrique (entrainement_exercice_id, code_metrique),
    INDEX idx_performances_date (enregistre_le),
    CONSTRAINT fk_performances_ee
        FOREIGN KEY (entrainement_exercice_id) REFERENCES entrainement_exercices(id) ON DELETE CASCADE,
    CONSTRAINT fk_performances_coach
        FOREIGN KEY (coach_id) REFERENCES coachs(id) ON DELETE SET NULL,
    CONSTRAINT fk_performances_validateur
        FOREIGN KEY (valide_par_utilisateur_id) REFERENCES utilisateurs(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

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
    objectif_profil VARCHAR(40) NULL,
    echeance DATE NULL,
    statut VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    objectif_id INT NULL,
    commentaire_coach VARCHAR(500) NULL,
    cree_le DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    traite_le DATETIME NULL,
    INDEX idx_propositions_membre_date (membre_id, cree_le),
    CONSTRAINT fk_propositions_membre
        FOREIGN KEY (membre_id) REFERENCES membres(id) ON DELETE CASCADE,
    CONSTRAINT fk_propositions_objectif
        FOREIGN KEY (objectif_id) REFERENCES objectifs(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================
-- 7. NOTIFICATIONS, PARAMETRES ET JOURNAL
-- ============================================================

CREATE TABLE IF NOT EXISTS notifications (
    id INT AUTO_INCREMENT PRIMARY KEY,
    utilisateur_id INT NOT NULL,
    membre_id INT NULL,
    titre VARCHAR(160) NOT NULL,
    message TEXT NOT NULL,
    cree_le DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    lue_le DATETIME NULL,
    INDEX idx_notifications_membre_date (membre_id, cree_le),
    INDEX idx_notifications_utilisateur_lue (utilisateur_id, lue_le),
    CONSTRAINT fk_notifications_utilisateur
        FOREIGN KEY (utilisateur_id) REFERENCES utilisateurs(id) ON DELETE CASCADE,
    CONSTRAINT fk_notifications_membre
        FOREIGN KEY (membre_id) REFERENCES membres(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS parametres (
    cle VARCHAR(64) PRIMARY KEY,
    valeur VARCHAR(255) NOT NULL,
    modifie_le TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Valeurs par defaut (INSERT IGNORE : ne remplace jamais une valeur personnalisee).
INSERT IGNORE INTO parametres (cle, valeur) VALUES
    ('salle.nom',                 'GymFit'),
    ('salle.adresse',             ''),
    ('salle.telephone',           ''),
    ('salle.email',               ''),
    ('salle.devise',              'FCFA'),
    ('salle.slogan',              'PLUS FORT CHAQUE JOUR'),
    ('securite.session_minutes',  '30'),
    ('securite.mdp_longueur_min', '8'),
    ('securite.tentatives_max',   '5'),
    ('securite.suspendre_auto',   'false'),
    ('apparence.theme',           'clair'),
    ('apparence.densite',         'confort'),
    ('maintenance.alertes_jours', '7'),
    ('presences.fenetre_doublon_minutes', '5');

CREATE TABLE IF NOT EXISTS logs_actions (
    id INT AUTO_INCREMENT PRIMARY KEY,
    utilisateur_id INT NULL,
    action VARCHAR(80) NOT NULL,
    entite VARCHAR(60) NULL,
    entite_id INT NULL,
    detail VARCHAR(500) NULL,
    cree_le DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_logs_actions_date (cree_le),
    INDEX idx_logs_actions_entite (entite, entite_id),
    CONSTRAINT fk_logs_actions_utilisateur
        FOREIGN KEY (utilisateur_id) REFERENCES utilisateurs(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================
-- 8. MIGRATIONS CONDITIONNELLES DES BASES EXISTANTES
-- ============================================================

DROP PROCEDURE IF EXISTS gss_completer_schema_complet;
DELIMITER //
CREATE PROCEDURE gss_completer_schema_complet()
BEGIN
    -- Utilisateurs: colonnes attendues par l'authentification et les comptes.
    IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS
                   WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='utilisateurs' AND COLUMN_NAME='type') THEN
        ALTER TABLE utilisateurs ADD COLUMN type VARCHAR(30) NULL AFTER password_hash;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS
                   WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='utilisateurs' AND COLUMN_NAME='numero_membre') THEN
        ALTER TABLE utilisateurs ADD COLUMN numero_membre VARCHAR(20) NULL;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS
                   WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='utilisateurs' AND COLUMN_NAME='changement_mot_de_passe_requis') THEN
        ALTER TABLE utilisateurs ADD COLUMN changement_mot_de_passe_requis TINYINT(1) NOT NULL DEFAULT 0;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS
                   WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='utilisateurs' AND COLUMN_NAME='date_derniere_connexion') THEN
        ALTER TABLE utilisateurs ADD COLUMN date_derniere_connexion DATETIME NULL;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS
                   WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='utilisateurs' AND COLUMN_NAME='photo') THEN
        ALTER TABLE utilisateurs ADD COLUMN photo VARCHAR(255) NULL;
    END IF;

    -- Membres: profil, poids/taille, photo et QR.
    IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS
                   WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='membres' AND COLUMN_NAME='objectif') THEN
        ALTER TABLE membres ADD COLUMN objectif VARCHAR(30) NULL;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS
                   WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='membres' AND COLUMN_NAME='poids') THEN
        ALTER TABLE membres ADD COLUMN poids DECIMAL(5,2) NULL;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS
                   WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='membres' AND COLUMN_NAME='taille') THEN
        ALTER TABLE membres ADD COLUMN taille DECIMAL(5,2) NULL;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS
                   WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='membres' AND COLUMN_NAME='qr_token') THEN
        ALTER TABLE membres ADD COLUMN qr_token VARCHAR(36) NULL;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.STATISTICS
                   WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='membres' AND INDEX_NAME='uq_membres_qr_token') THEN
        IF NOT EXISTS (SELECT 1 FROM membres
                       WHERE qr_token IS NOT NULL AND qr_token <> ''
                       GROUP BY qr_token HAVING COUNT(*) > 1) THEN
            ALTER TABLE membres ADD UNIQUE KEY uq_membres_qr_token (qr_token);
        END IF;
    END IF;

    -- Abonnements: formule de rattachement.
    IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS
                   WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='abonnements' AND COLUMN_NAME='formule_id') THEN
        ALTER TABLE abonnements ADD COLUMN formule_id INT NULL;
    END IF;

    -- Seances: indicateur d'annulation attendu par le planning.
    IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS
                   WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='seances' AND COLUMN_NAME='annulee') THEN
        ALTER TABLE seances ADD COLUMN annulee TINYINT(1) NOT NULL DEFAULT 0;
    END IF;

    -- Paiements: historique PayDunya et unicite prudente.
    IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS
                   WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='paiements' AND COLUMN_NAME='token_paydunya') THEN
        ALTER TABLE paiements ADD COLUMN token_paydunya VARCHAR(120) NULL;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS
                   WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='paiements' AND COLUMN_NAME='url_paydunya') THEN
        ALTER TABLE paiements ADD COLUMN url_paydunya VARCHAR(512) NULL;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS
                   WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='paiements' AND COLUMN_NAME='date_paiement') THEN
        ALTER TABLE paiements ADD COLUMN date_paiement DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.STATISTICS
                   WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='paiements' AND INDEX_NAME='uq_paiements_reference') THEN
        IF NOT EXISTS (SELECT 1 FROM paiements
                       WHERE reference IS NOT NULL AND reference <> ''
                       GROUP BY reference HAVING COUNT(*) > 1) THEN
            ALTER TABLE paiements ADD UNIQUE KEY uq_paiements_reference (reference);
        END IF;
    END IF;

    -- Presences: colonnes du pointage QR.
    IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS
                   WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='presences_physiques' AND COLUMN_NAME='present_le') THEN
        ALTER TABLE presences_physiques ADD COLUMN present_le DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS
                   WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='presences_physiques' AND COLUMN_NAME='resultat') THEN
        ALTER TABLE presences_physiques ADD COLUMN resultat VARCHAR(20) NOT NULL DEFAULT 'ACCEPTE';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS
                   WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='presences_physiques' AND COLUMN_NAME='motif') THEN
        ALTER TABLE presences_physiques ADD COLUMN motif VARCHAR(255) NULL;
    END IF;

    -- Performances: colonnes exactes utilisees par le parcours membre.
    IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS
                   WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='performances' AND COLUMN_NAME='source') THEN
        ALTER TABLE performances ADD COLUMN source VARCHAR(20) NOT NULL DEFAULT 'COACH';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS
                   WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='performances' AND COLUMN_NAME='statut_validation') THEN
        ALTER TABLE performances ADD COLUMN statut_validation VARCHAR(20) NOT NULL DEFAULT 'VALIDE';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS
                   WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='performances' AND COLUMN_NAME='enregistre_le') THEN
        ALTER TABLE performances ADD COLUMN enregistre_le DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS
                   WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='performances' AND COLUMN_NAME='valide_le') THEN
        ALTER TABLE performances ADD COLUMN valide_le DATETIME NULL;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS
                   WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='performances' AND COLUMN_NAME='valide_par_utilisateur_id') THEN
        ALTER TABLE performances ADD COLUMN valide_par_utilisateur_id INT NULL;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS
                   WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='performances' AND COLUMN_NAME='commentaire_validation') THEN
        ALTER TABLE performances ADD COLUMN commentaire_validation VARCHAR(500) NULL;
    END IF;

    -- Objectifs / propositions: liens ajoutes par les migrations parcours.
    IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS
                   WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='propositions_objectifs' AND COLUMN_NAME='objectif_profil') THEN
        ALTER TABLE propositions_objectifs ADD COLUMN objectif_profil VARCHAR(40) NULL;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS
                   WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='objectifs' AND COLUMN_NAME='programme_id') THEN
        ALTER TABLE objectifs ADD COLUMN programme_id INT NULL;
    END IF;

    -- Presences: source/note (bases anciennes).
    IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS
                   WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='presences_physiques' AND COLUMN_NAME='source') THEN
        ALTER TABLE presences_physiques ADD COLUMN source VARCHAR(30) NULL;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS
                   WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='presences_physiques' AND COLUMN_NAME='note') THEN
        ALTER TABLE presences_physiques ADD COLUMN note VARCHAR(255) NULL;
    END IF;

    -- Notifications: compatibilite avec une ancienne table sans membre_id.
    IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS
                   WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='notifications' AND COLUMN_NAME='membre_id') THEN
        ALTER TABLE notifications ADD COLUMN membre_id INT NULL;
    END IF;

    ALTER TABLE abonnements MODIFY COLUMN statut VARCHAR(30) NOT NULL DEFAULT 'ACTIF';
END//
DELIMITER ;

CALL gss_completer_schema_complet();
DROP PROCEDURE gss_completer_schema_complet;

-- ============================================================
-- 9. EVOLUTION QR
-- ============================================================

DROP TRIGGER IF EXISTS gss_membres_qr_avant_insert;
DELIMITER //
CREATE TRIGGER gss_membres_qr_avant_insert
BEFORE INSERT ON membres
FOR EACH ROW
BEGIN
    IF NEW.qr_token IS NULL OR TRIM(NEW.qr_token) = '' THEN
        SET NEW.qr_token = LOWER(REPLACE(UUID(), '-', ''));
    END IF;
END//
DELIMITER ;

UPDATE membres
SET qr_token = LOWER(REPLACE(UUID(), '-', ''))
WHERE qr_token IS NULL OR qr_token = '';

-- ============================================================
-- 10. VUES RAPPORTS
-- ============================================================

CREATE OR REPLACE VIEW v_adherents AS
SELECT m.id,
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
                 AND a.date_debut <= CURDATE()
                 AND a.date_fin >= CURDATE()
           ) THEN 'ACTIF'
           ELSE 'EXPIRE'
       END AS statut_affiche,
       m.qr_token,
       GREATEST(COALESCE((
           SELECT MAX(DATEDIFF(a.date_fin, CURDATE()))
           FROM abonnements a
           WHERE a.membre_id = m.id
             AND UPPER(a.statut) = 'ACTIF'
             AND a.date_debut <= CURDATE()
             AND a.date_fin >= CURDATE()
       ), 0), 0) AS jours_restants
FROM membres m;

CREATE OR REPLACE VIEW v_abonnements_expirant_bientot AS
SELECT m.numero_membre,
       m.nom,
       m.prenom,
       a.type,
       a.date_fin,
       DATEDIFF(a.date_fin, CURDATE()) AS jours_restants
FROM abonnements a
JOIN membres m ON m.id = a.membre_id
WHERE UPPER(a.statut) = 'ACTIF'
  AND a.date_fin BETWEEN CURDATE() AND DATE_ADD(CURDATE(), INTERVAL 30 DAY);

CREATE OR REPLACE VIEW v_revenus_par_mode_paiement AS
SELECT mode_paiement,
       COUNT(*) AS nombre_paiements,
       SUM(montant) AS total_montant
FROM paiements
WHERE UPPER(COALESCE(statut, '')) IN ('PAYE', 'VALIDE')
GROUP BY mode_paiement;

-- ============================================================
-- 11. CONTROLES APRES EXECUTION
-- ============================================================
-- SHOW TABLES;
-- DESCRIBE performances;
-- SELECT * FROM v_adherents LIMIT 20;
