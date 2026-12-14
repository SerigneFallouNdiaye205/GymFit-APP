-- Parcours sportif persistant: affectations sûres, prescriptions versionnées,
-- instantanés d'exécution, mesures coach, objectifs historisés et présence réelle.
-- Les comptes coach ne sont volontairement pas pré-associés aux coachs.

CREATE TABLE IF NOT EXISTS coach_utilisateurs (
  coach_id INT NOT NULL PRIMARY KEY,
  utilisateur_id INT NOT NULL UNIQUE,
  FOREIGN KEY (coach_id) REFERENCES coachs(id),
  FOREIGN KEY (utilisateur_id) REFERENCES utilisateurs(id)
);

CREATE TABLE IF NOT EXISTS coach_membres (
  coach_id INT NOT NULL,
  membre_id INT NOT NULL,
  actif TINYINT(1) NOT NULL DEFAULT 1,
  affecte_le DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (coach_id, membre_id),
  FOREIGN KEY (coach_id) REFERENCES coachs(id),
  FOREIGN KEY (membre_id) REFERENCES membres(id)
);

CREATE TABLE IF NOT EXISTS exercices (
  id INT AUTO_INCREMENT PRIMARY KEY,
  nom VARCHAR(120) NOT NULL UNIQUE,
  unite_metrique VARCHAR(30),
  actif TINYINT(1) NOT NULL DEFAULT 1
);

CREATE TABLE IF NOT EXISTS programmes (
  id INT AUTO_INCREMENT PRIMARY KEY,
  membre_id INT NOT NULL,
  coach_id INT NOT NULL,
  titre VARCHAR(120) NOT NULL,
  description TEXT,
  statut VARCHAR(16) NOT NULL DEFAULT 'DRAFT',
  version_active_id INT NULL,
  cree_le DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  FOREIGN KEY (membre_id) REFERENCES membres(id),
  FOREIGN KEY (coach_id) REFERENCES coachs(id),
  INDEX idx_programmes_membre_statut (membre_id, statut)
);

CREATE TABLE IF NOT EXISTS programme_versions (
  id INT AUTO_INCREMENT PRIMARY KEY,
  programme_id INT NOT NULL,
  numero_version INT NOT NULL,
  note_coach TEXT,
  auteur_coach_id INT NOT NULL,
  cree_le DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uq_programme_version (programme_id, numero_version),
  FOREIGN KEY (programme_id) REFERENCES programmes(id),
  FOREIGN KEY (auteur_coach_id) REFERENCES coachs(id)
);

CREATE TABLE IF NOT EXISTS prescriptions_exercices (
  id INT AUTO_INCREMENT PRIMARY KEY,
  programme_version_id INT NOT NULL,
  exercice_id INT NOT NULL,
  ordre INT NOT NULL,
  consigne VARCHAR(500),
  series INT NULL,
  repetitions INT NULL,
  charge DECIMAL(12,3) NULL,
  unite_charge VARCHAR(30),
  repos_secondes INT NULL,
  code_metrique VARCHAR(40),
  unite_metrique VARCHAR(30),
  UNIQUE KEY uq_prescription_ordre (programme_version_id, ordre),
  FOREIGN KEY (programme_version_id) REFERENCES programme_versions(id),
  FOREIGN KEY (exercice_id) REFERENCES exercices(id)
);

CREATE TABLE IF NOT EXISTS entrainements (
  id INT AUTO_INCREMENT PRIMARY KEY,
  membre_id INT NOT NULL,
  programme_version_id INT NOT NULL,
  titre_snapshot VARCHAR(120) NOT NULL,
  numero_version_snapshot INT NOT NULL,
  statut VARCHAR(16) NOT NULL DEFAULT 'IN_PROGRESS',
  commence_le DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  termine_le DATETIME NULL,
  note_membre TEXT,
  FOREIGN KEY (membre_id) REFERENCES membres(id),
  FOREIGN KEY (programme_version_id) REFERENCES programme_versions(id),
  INDEX idx_entrainements_membre_date (membre_id, commence_le)
);

CREATE TABLE IF NOT EXISTS entrainement_exercices (
  id INT AUTO_INCREMENT PRIMARY KEY,
  entrainement_id INT NOT NULL,
  exercice_id INT NOT NULL,
  exercice_nom_snapshot VARCHAR(120) NOT NULL,
  prescription_snapshot JSON NOT NULL,
  repetitions_effectuees INT NULL,
  charge_effectuee DECIMAL(12,3) NULL,
  note TEXT,
  FOREIGN KEY (entrainement_id) REFERENCES entrainements(id),
  FOREIGN KEY (exercice_id) REFERENCES exercices(id),
  INDEX idx_entrainement_exercice (entrainement_id)
);

CREATE TABLE IF NOT EXISTS performances (
  id INT AUTO_INCREMENT PRIMARY KEY,
  entrainement_exercice_id INT NOT NULL,
  coach_id INT NOT NULL,
  code_metrique VARCHAR(40) NOT NULL,
  valeur DECIMAL(14,4) NULL,
  valeur_binaire TINYINT(1) NULL,
  unite VARCHAR(30),
  enregistre_le DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CHECK ((valeur IS NOT NULL AND valeur_binaire IS NULL)
      OR (valeur IS NULL AND valeur_binaire IS NOT NULL)),
  FOREIGN KEY (entrainement_exercice_id) REFERENCES entrainement_exercices(id),
  FOREIGN KEY (coach_id) REFERENCES coachs(id),
  INDEX idx_performances_metric_date (code_metrique, enregistre_le)
);

CREATE TABLE IF NOT EXISTS objectifs (
  id INT AUTO_INCREMENT PRIMARY KEY,
  membre_id INT NOT NULL,
  coach_id INT NOT NULL,
  titre VARCHAR(160) NOT NULL,
  description TEXT,
  mesurable TINYINT(1) NOT NULL,
  direction VARCHAR(12) NOT NULL,
  code_metrique VARCHAR(40),
  unite VARCHAR(30),
  cible DECIMAL(14,4) NULL,
  cible_binaire TINYINT(1) NULL,
  exercice_id INT NULL,
  statut VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
  debut DATE NOT NULL,
  echeance DATE NULL,
  cree_le DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CHECK (direction IN ('INCREASE', 'DECREASE', 'MAINTAIN', 'BINARY')),
  CHECK ((mesurable = 0 AND code_metrique IS NULL AND cible IS NULL AND cible_binaire IS NULL)
      OR (mesurable = 1 AND direction = 'BINARY' AND code_metrique IS NOT NULL
          AND cible IS NULL AND cible_binaire IS NOT NULL)
      OR (mesurable = 1 AND direction <> 'BINARY' AND code_metrique IS NOT NULL
          AND cible IS NOT NULL AND cible_binaire IS NULL)),
  FOREIGN KEY (membre_id) REFERENCES membres(id),
  FOREIGN KEY (coach_id) REFERENCES coachs(id),
  FOREIGN KEY (exercice_id) REFERENCES exercices(id),
  INDEX idx_objectifs_membre_statut (membre_id, statut)
);

CREATE TABLE IF NOT EXISTS historique_objectifs (
  id INT AUTO_INCREMENT PRIMARY KEY,
  objectif_id INT NOT NULL,
  ancien_statut VARCHAR(16),
  nouveau_statut VARCHAR(16) NOT NULL,
  modifie_par_utilisateur_id INT NOT NULL,
  modifie_le DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  commentaire VARCHAR(500),
  FOREIGN KEY (objectif_id) REFERENCES objectifs(id),
  FOREIGN KEY (modifie_par_utilisateur_id) REFERENCES utilisateurs(id),
  INDEX idx_historique_objectif_date (objectif_id, modifie_le)
);

CREATE TABLE IF NOT EXISTS presences_physiques (
  id INT AUTO_INCREMENT PRIMARY KEY,
  membre_id INT NOT NULL,
  enregistre_par_utilisateur_id INT NOT NULL,
  present_le DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  source VARCHAR(20) NOT NULL DEFAULT 'ACCUEIL',
  note VARCHAR(255),
  FOREIGN KEY (membre_id) REFERENCES membres(id),
  FOREIGN KEY (enregistre_par_utilisateur_id) REFERENCES utilisateurs(id),
  INDEX idx_presence_membre_date (membre_id, present_le)
);

CREATE TABLE IF NOT EXISTS notifications (
  id INT AUTO_INCREMENT PRIMARY KEY,
  utilisateur_id INT NOT NULL,
  membre_id INT NULL,
  titre VARCHAR(160) NOT NULL,
  message TEXT NOT NULL,
  cree_le DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  lue_le DATETIME NULL,
  FOREIGN KEY (utilisateur_id) REFERENCES utilisateurs(id),
  FOREIGN KEY (membre_id) REFERENCES membres(id),
  INDEX idx_notifications_utilisateur (utilisateur_id, cree_le)
);
