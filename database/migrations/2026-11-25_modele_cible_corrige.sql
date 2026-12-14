-- =====================================================
-- MODÈLE CIBLE CORRIGÉ (basé sur votre modélisation)
-- =====================================================
-- ATTENTION :
-- - Ne PAS exécuter ce script directement sur la base de production.
-- - C'est un schéma CIBLE. Pour migrer la base existante, il faut un
--   script de migration des données (mapping ancien -> nouveau).
-- - Faites un dump/backup complet avant toute migration.
--
-- CORRECTIONS APPORTÉES PAR RAPPORT À VOTRE SCRIPT :
-- 1. utilisateurs.password -> password_hash (stocker un hash BCrypt, jamais clair).
-- 2. utilisateurs : ajout statut, changement_mot_de_passe_requis,
--    date_derniere_connexion (utilisés par l'app actuelle).
-- 3. paiements : ajout date_paiement, token_paydunya (historique + PayDunya).
-- 4. abonnements : ajout prix (snapshot du prix à la souscription).
-- 5. presences : ajout note.
-- 6. types_abonnement : ajout ANNUEL (présent dans l'app actuelle).
-- 7. Commentaires sur les points à trancher (QR/numero, héritage, tables manquantes).
-- =====================================================

CREATE DATABASE IF NOT EXISTS gestion_salle_sport
  CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE gestion_salle_sport;

-- =====================================================
-- 1. TABLES DES ÉNUMÉRATIONS (référentiels)
-- =====================================================
CREATE TABLE roles (
  code VARCHAR(30) PRIMARY KEY,
  libelle VARCHAR(60) NOT NULL
) ENGINE=InnoDB;

CREATE TABLE types_sexe (
  code VARCHAR(30) PRIMARY KEY,
  libelle VARCHAR(60) NOT NULL
) ENGINE=InnoDB;

CREATE TABLE types_specialite (
  code VARCHAR(30) PRIMARY KEY,
  libelle VARCHAR(60) NOT NULL
) ENGINE=InnoDB;

CREATE TABLE statuts_adherent (
  code VARCHAR(30) PRIMARY KEY,
  libelle VARCHAR(60) NOT NULL
) ENGINE=InnoDB;

CREATE TABLE objectifs_adherent (
  code VARCHAR(30) PRIMARY KEY,
  libelle VARCHAR(60) NOT NULL
) ENGINE=InnoDB;

CREATE TABLE types_abonnement (
  code VARCHAR(30) PRIMARY KEY,
  libelle VARCHAR(60) NOT NULL
) ENGINE=InnoDB;

CREATE TABLE statuts_abonnement (
  code VARCHAR(30) PRIMARY KEY,
  libelle VARCHAR(60) NOT NULL
) ENGINE=InnoDB;

CREATE TABLE types_seance (
  code VARCHAR(30) PRIMARY KEY,
  libelle VARCHAR(60) NOT NULL
) ENGINE=InnoDB;

CREATE TABLE statuts_seance (
  code VARCHAR(30) PRIMARY KEY,
  libelle VARCHAR(60) NOT NULL
) ENGINE=InnoDB;

CREATE TABLE statuts_inscription (
  code VARCHAR(30) PRIMARY KEY,
  libelle VARCHAR(60) NOT NULL
) ENGINE=InnoDB;

CREATE TABLE types_programme (
  code VARCHAR(30) PRIMARY KEY,
  libelle VARCHAR(60) NOT NULL
) ENGINE=InnoDB;

CREATE TABLE modes_paiement (
  code VARCHAR(30) PRIMARY KEY,
  libelle VARCHAR(60) NOT NULL
) ENGINE=InnoDB;

CREATE TABLE statuts_paiement (
  code VARCHAR(30) PRIMARY KEY,
  libelle VARCHAR(60) NOT NULL
) ENGINE=InnoDB;

CREATE TABLE types_facture (
  code VARCHAR(30) PRIMARY KEY,
  libelle VARCHAR(60) NOT NULL
) ENGINE=InnoDB;

CREATE TABLE statuts_facture (
  code VARCHAR(30) PRIMARY KEY,
  libelle VARCHAR(60) NOT NULL
) ENGINE=InnoDB;

-- =====================================================
-- 2. VALEURS DES ÉNUMÉRATIONS
-- =====================================================
INSERT INTO roles VALUES
 ('ADMINISTRATEUR','Administrateur'),
 ('RECEPTIONNISTE','Réceptionniste'),
 ('COACH','Coach'),
 ('ADHERENT','Adhérent');

INSERT INTO types_sexe VALUES
 ('MASCULIN','Masculin'),
 ('FEMININ','Féminin');

INSERT INTO types_specialite VALUES
 ('MUSCULATION','Musculation'),
 ('CARDIO','Cardio'),
 ('FITNESS','Fitness'),
 ('YOGA','Yoga');

INSERT INTO statuts_adherent VALUES
 ('ACTIF','Actif'),
 ('INACTIF','Inactif');

INSERT INTO objectifs_adherent VALUES
 ('PRISE_DE_MASSE','Prise de masse'),
 ('PERTE_DE_POIDS','Perte de poids'),
 ('REMISE_EN_FORME','Remise en forme'),
 ('ENDURANCE','Endurance'),
 ('TONIFICATION','Tonification');

INSERT INTO types_abonnement VALUES
 ('JOURNALIER','Journalier'),
 ('HEBDOMADAIRE','Hebdomadaire'),
 ('MENSUEL','Mensuel'),
 ('TRIMESTRIEL','Trimestriel'),
 ('SEMESTRIEL','Semestriel'),
 ('ANNUEL','Annuel'); -- CORRECTION: présent dans l'app actuelle

INSERT INTO statuts_abonnement VALUES
 ('ACTIF','Actif'),
 ('EXPIRE','Expiré'),
 ('SUSPENDU','Suspendu');

INSERT INTO types_seance VALUES
 ('FITNESS','Fitness'),
 ('CARDIO','Cardio'),
 ('MUSCULATION','Musculation'),
 ('YOGA','Yoga');

INSERT INTO statuts_seance VALUES
 ('PLANIFIEE','Planifiée'),
 ('EN_COURS','En cours'),
 ('TERMINEE','Terminée'),
 ('ANNULEE','Annulée');

INSERT INTO statuts_inscription VALUES
 ('CONFIRMEE','Confirmée'),
 ('PRESENT','Présent'),
 ('ABSENT','Absent'),
 ('ATTENTE','En attente'),
 ('ANNULEE','Annulée');

INSERT INTO types_programme VALUES
 ('FULL_BODY','Full body'),
 ('SPLIT','Split'),
 ('PUSH_PULL_LEGS','Push Pull Legs'),
 ('CARDIO_ENDURANCE','Cardio endurance');

INSERT INTO modes_paiement VALUES
 ('ESPECES','Espèces'),
 ('WAVE','Wave'),
 ('ORANGE_MONEY','Orange Money'),
 ('CARTE_BANCAIRE','Carte bancaire');

INSERT INTO statuts_paiement VALUES
 ('EN_COURS','En cours'),
 ('VALIDE','Validé'),
 ('ECHEC','Échec'),
 ('REMBOURSE','Remboursé');

INSERT INTO types_facture VALUES
 ('AVOIR','Avoir'),
 ('FACTURE_ABONNEMENT','Facture abonnement'),
 ('FACTURE_SEANCE','Facture séance');

INSERT INTO statuts_facture VALUES
 ('EN_ATTENTE','En attente'),
 ('PAYEE','Payée'),
 ('ANNULEE','Annulée');

-- =====================================================
-- 3. UTILISATEURS ET HÉRITAGE
-- =====================================================
CREATE TABLE utilisateurs (
  id INT AUTO_INCREMENT PRIMARY KEY,
  username VARCHAR(50) NOT NULL UNIQUE,
  password_hash VARCHAR(255) NOT NULL, -- CORRECTION: hash BCrypt, jamais mot de passe clair
  nom VARCHAR(80) NOT NULL,
  prenom VARCHAR(80) NOT NULL,
  email VARCHAR(120) UNIQUE,
  telephone VARCHAR(20),
  sexe VARCHAR(30) NULL,
  date_naissance DATE,
  photo VARCHAR(255),
  role VARCHAR(30) NOT NULL,
  statut VARCHAR(10) NOT NULL DEFAULT 'ACTIF', -- CORRECTION: gestion activation/désactivation compte
  changement_mot_de_passe_requis TINYINT(1) NOT NULL DEFAULT 0, -- CORRECTION: 1er login
  date_derniere_connexion DATETIME NULL, -- CORRECTION: traçabilité
  FOREIGN KEY (sexe) REFERENCES types_sexe(code),
  FOREIGN KEY (role) REFERENCES roles(code)
) ENGINE=InnoDB;

CREATE TABLE administrateurs (
  id INT PRIMARY KEY,
  num_admin VARCHAR(30) NOT NULL UNIQUE,
  FOREIGN KEY (id) REFERENCES utilisateurs(id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE coachs (
  id INT PRIMARY KEY,
  matricule INT NOT NULL UNIQUE,
  specialite VARCHAR(30) NULL,
  salaire DOUBLE,
  disponibilite VARCHAR(100),
  FOREIGN KEY (id) REFERENCES utilisateurs(id) ON DELETE CASCADE,
  FOREIGN KEY (specialite) REFERENCES types_specialite(code)
) ENGINE=InnoDB;

CREATE TABLE receptionnistes (
  id INT PRIMARY KEY,
  matricule_recep INT NOT NULL UNIQUE,
  horaire_travail VARCHAR(50),
  FOREIGN KEY (id) REFERENCES utilisateurs(id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE adherents (
  id INT PRIMARY KEY,
  numero_adherent VARCHAR(20) NOT NULL UNIQUE,      -- ex. GYM-000001. POINT À TRANCHER: compatibilité QR actuel GYMFIT:MB0001 ?
  adresse VARCHAR(200),
  date_inscription DATE NOT NULL DEFAULT (CURRENT_DATE),
  statut VARCHAR(30) NOT NULL DEFAULT 'ACTIF',
  objectif VARCHAR(30) NULL,
  poids DECIMAL(5,2),
  taille DECIMAL(5,2),
  FOREIGN KEY (id) REFERENCES utilisateurs(id) ON DELETE CASCADE,
  FOREIGN KEY (statut) REFERENCES statuts_adherent(code),
  FOREIGN KEY (objectif) REFERENCES objectifs_adherent(code)
) ENGINE=InnoDB;

-- =====================================================
-- 4. ABONNEMENTS
-- =====================================================
CREATE TABLE formules_abonnement (
  id INT AUTO_INCREMENT PRIMARY KEY,
  nom VARCHAR(80) NOT NULL,
  type_abonnement VARCHAR(30) NOT NULL,
  duree_jours INT NOT NULL,
  prix DOUBLE NOT NULL,
  actif TINYINT(1) NOT NULL DEFAULT 1,
  FOREIGN KEY (type_abonnement) REFERENCES types_abonnement(code)
) ENGINE=InnoDB;

CREATE TABLE abonnements (
  id INT AUTO_INCREMENT PRIMARY KEY,
  date_debut DATE NOT NULL,
  date_fin DATE NOT NULL,
  statut VARCHAR(30) NOT NULL DEFAULT 'ACTIF',
  prix DOUBLE NOT NULL, -- CORRECTION: snapshot du prix au moment de la souscription
  adherent_id INT NOT NULL,
  formule_id INT NOT NULL,
  FOREIGN KEY (statut) REFERENCES statuts_abonnement(code),
  FOREIGN KEY (adherent_id) REFERENCES adherents(id),
  FOREIGN KEY (formule_id) REFERENCES formules_abonnement(id)
) ENGINE=InnoDB;

-- =====================================================
-- 5. PROGRAMMES, SÉANCES, INSCRIPTIONS
-- =====================================================
CREATE TABLE programmes_seance (
  id_programme INT AUTO_INCREMENT PRIMARY KEY,
  nom_programme VARCHAR(100) NOT NULL,
  objectif VARCHAR(200),
  type_programme VARCHAR(30) NULL,
  FOREIGN KEY (type_programme) REFERENCES types_programme(code)
) ENGINE=InnoDB;

CREATE TABLE seances (
  id INT AUTO_INCREMENT PRIMARY KEY,
  nom_seance VARCHAR(100) NOT NULL,
  type_seance VARCHAR(30) NOT NULL,
  niveau VARCHAR(30),
  date_seance DATE NOT NULL,
  heure_debut TIME NOT NULL,
  heure_fin TIME NOT NULL,
  salle VARCHAR(50),
  capacite INT NOT NULL,
  statut VARCHAR(30) NOT NULL DEFAULT 'PLANIFIEE',
  coach_id INT NOT NULL,
  programme_id INT NULL,
  FOREIGN KEY (type_seance) REFERENCES types_seance(code),
  FOREIGN KEY (statut) REFERENCES statuts_seance(code),
  FOREIGN KEY (coach_id) REFERENCES coachs(id),
  FOREIGN KEY (programme_id) REFERENCES programmes_seance(id_programme) ON DELETE SET NULL
) ENGINE=InnoDB;

CREATE TABLE inscriptions (
  adherent_id INT NOT NULL,
  seance_id INT NOT NULL,
  date_inscription DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  statut_inscription VARCHAR(30) NOT NULL DEFAULT 'CONFIRMEE',
  PRIMARY KEY (adherent_id, seance_id),
  FOREIGN KEY (adherent_id) REFERENCES adherents(id),
  FOREIGN KEY (seance_id) REFERENCES seances(id) ON DELETE CASCADE,
  FOREIGN KEY (statut_inscription) REFERENCES statuts_inscription(code)
) ENGINE=InnoDB;

-- =====================================================
-- 6. PRÉSENCES
-- =====================================================
CREATE TABLE presences (
  id_presence INT AUTO_INCREMENT PRIMARY KEY,
  date_presence DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  source VARCHAR(30),                                -- ex. QR_CODE, MANUEL
  note VARCHAR(255) NULL,                            -- CORRECTION: commentaire optionnel
  adherent_id INT NOT NULL,
  receptionniste_id INT NULL,
  FOREIGN KEY (adherent_id) REFERENCES adherents(id),
  FOREIGN KEY (receptionniste_id) REFERENCES receptionnistes(id) ON DELETE SET NULL
) ENGINE=InnoDB;

-- =====================================================
-- 7. PAIEMENTS ET FACTURES
-- =====================================================
CREATE TABLE paiements (
  id INT AUTO_INCREMENT PRIMARY KEY,
  montant DOUBLE NOT NULL,
  date_paiement DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP, -- CORRECTION: historique paiement
  mode_paiement VARCHAR(30) NOT NULL,
  statut VARCHAR(30) NOT NULL DEFAULT 'EN_COURS',
  reference VARCHAR(50) UNIQUE,
  token_paydunya VARCHAR(120) NULL,                  -- CORRECTION: intégration PayDunya
  adherent_id INT NOT NULL,
  abonnement_id INT NULL,
  seance_id INT NULL,
  FOREIGN KEY (mode_paiement) REFERENCES modes_paiement(code),
  FOREIGN KEY (statut) REFERENCES statuts_paiement(code),
  FOREIGN KEY (adherent_id) REFERENCES adherents(id),
  FOREIGN KEY (abonnement_id) REFERENCES abonnements(id) ON DELETE SET NULL,
  FOREIGN KEY (seance_id) REFERENCES seances(id) ON DELETE SET NULL,
  CHECK (NOT (abonnement_id IS NOT NULL AND seance_id IS NOT NULL))
) ENGINE=InnoDB;

CREATE TABLE factures_paiement (
  id INT AUTO_INCREMENT PRIMARY KEY,
  numero_facture VARCHAR(30) NOT NULL UNIQUE,        -- ex. FAC-2026-000001
  date_emission DATE NOT NULL,
  montant_total DOUBLE NOT NULL,
  type_facture VARCHAR(30) NOT NULL,
  statut VARCHAR(30) NOT NULL DEFAULT 'EN_ATTENTE',
  paiement_id INT NOT NULL,
  facture_origine_id INT NULL,                       -- renseigné pour les avoirs
  FOREIGN KEY (type_facture) REFERENCES types_facture(code),
  FOREIGN KEY (statut) REFERENCES statuts_facture(code),
  FOREIGN KEY (paiement_id) REFERENCES paiements(id),
  FOREIGN KEY (facture_origine_id) REFERENCES factures_paiement(id)
) ENGINE=InnoDB;

-- =====================================================
-- 8. JOURNAL D'ACTIONS
-- =====================================================
CREATE TABLE logs_actions (
  id INT AUTO_INCREMENT PRIMARY KEY,
  utilisateur_id INT NULL,
  action VARCHAR(255) NOT NULL,
  date_action DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  FOREIGN KEY (utilisateur_id) REFERENCES utilisateurs(id) ON DELETE SET NULL
) ENGINE=InnoDB;

-- =====================================================
-- 9. COMPLÉMENTS POUR FONCTIONNEMENT NORMAL DE L'APP
--    (hors diagramme de classe initial, mais nécessaires
--     pour conserver les fonctionnalités existantes)
-- =====================================================

-- Notifications in-app
CREATE TABLE notifications (
  id INT AUTO_INCREMENT PRIMARY KEY,
  utilisateur_id INT NOT NULL,
  adherent_id INT NULL,                              -- optionnel : lien vers l'adhérent concerné
  titre VARCHAR(160) NOT NULL,
  message TEXT NOT NULL,
  cree_le DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  lue_le DATETIME NULL,
  FOREIGN KEY (utilisateur_id) REFERENCES utilisateurs(id) ON DELETE CASCADE,
  FOREIGN KEY (adherent_id) REFERENCES adherents(id) ON DELETE SET NULL
) ENGINE=InnoDB;

-- Paramètres applicatifs (clé/valeur)
CREATE TABLE parametres (
  cle VARCHAR(64) PRIMARY KEY,
  valeur VARCHAR(255) NOT NULL,
  modifie_le TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB;

-- Liaison coach <-> adhérents suivis (utilisée par l'app actuelle)
CREATE TABLE coach_adherents (
  coach_id INT NOT NULL,
  adherent_id INT NOT NULL,
  actif TINYINT(1) NOT NULL DEFAULT 1,
  affecte_le DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (coach_id, adherent_id),
  FOREIGN KEY (coach_id) REFERENCES coachs(id) ON DELETE CASCADE,
  FOREIGN KEY (adherent_id) REFERENCES adherents(id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- =====================================================
-- 10. INDEX UTILES
-- =====================================================
CREATE INDEX idx_abonnements_adherent ON abonnements(adherent_id, statut);
CREATE INDEX idx_abonnements_fin ON abonnements(date_fin);
CREATE INDEX idx_seances_date ON seances(date_seance);
CREATE INDEX idx_presences_date ON presences(date_presence);
CREATE INDEX idx_paiements_adherent ON paiements(adherent_id);
CREATE INDEX idx_paiements_date ON paiements(date_paiement);
CREATE INDEX idx_factures_statut ON factures_paiement(statut, date_emission);
CREATE INDEX idx_notifications_utilisateur ON notifications(utilisateur_id, lue_le);
CREATE INDEX idx_coach_adherents_actif ON coach_adherents(coach_id, actif);

-- =====================================================
-- POINTS À TRANCHER (décisions métier/techniques)
-- =====================================================
-- A. QR/numéro adhérent : l'app actuelle utilise GYMFIT:MB0001 en QR.
--    Votre modèle stocke GYM-000001. Garder compatibilité ou migrer ?
-- B. Suivi sportif actuel (objectifs de suivi, performances, entrainements,
--    programmes versionnés, prescriptions, exercices) absent du diagramme cible.
--    À conserver à côté si ces fonctionnalités doivent continuer à fonctionner.
-- C. Sexe : l'app actuelle stocke souvent 'H'/'F' ou char(1) ; le cible utilise
--    MASCULIN/FEMININ. Prévoir un mapping de migration.
-- D. Paiements PayDunya : token_paydunya ajouté pour compatibilité ; vérifier
--    aussi le flux métier si paiement peut être lié à séance/abonnement.
-- E. Ce script est un SCHÉMA CIBLE. Il faut un script séparé pour migrer
--    les données de l'ancien schéma vers ce nouveau schéma (avec backup).
