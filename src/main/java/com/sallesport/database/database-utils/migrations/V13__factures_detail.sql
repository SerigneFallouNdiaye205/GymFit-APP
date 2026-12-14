-- V13 : Factures détaillées et journal des actions.
--
-- La facture est émise après validation d'un paiement. Le lien est strict :
-- un paiement possède au plus une facture (clé UNIQUE sur paiement_id).
-- Les lignes sont supprimées avec la facture, et le compteur annuel
-- (FAC-AAAA-NNNN) est incrémenté dans la même transaction que l'émission.
--
-- Le journal logs_actions reprend le schéma déjà utilisé par le pointage
-- (2026-12-01_presences_complet.sql) : utilisateur_id, action, entite,
-- entite_id, detail, cree_le. La création est idempotente pour ne pas
-- casser les bases où la table existe déjà.

CREATE TABLE IF NOT EXISTS factures_paiement (
  id INT AUTO_INCREMENT PRIMARY KEY,
  numero_facture VARCHAR(30) NOT NULL,
  date_emission DATE NOT NULL,
  type_facture VARCHAR(30) NOT NULL DEFAULT 'FACTURE_ABONNEMENT',
  statut VARCHAR(20) NOT NULL DEFAULT 'PAYEE',
  montant_total DOUBLE NOT NULL,
  sous_total DOUBLE NOT NULL,
  remise DOUBLE NOT NULL DEFAULT 0,
  paiement_id INT NOT NULL,
  facture_origine_id INT NULL,
  chemin_pdf VARCHAR(500) NULL,
  cree_le DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_factures_numero (numero_facture),
  UNIQUE KEY uk_factures_paiement (paiement_id),
  KEY idx_factures_date (date_emission),
  CONSTRAINT fk_factures_paiement FOREIGN KEY (paiement_id)
    REFERENCES paiements(id) ON DELETE CASCADE,
  CONSTRAINT fk_factures_origine FOREIGN KEY (facture_origine_id)
    REFERENCES factures_paiement(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS lignes_facture (
  id INT AUTO_INCREMENT PRIMARY KEY,
  facture_id INT NOT NULL,
  designation VARCHAR(200) NOT NULL,
  detail VARCHAR(255) NULL,
  quantite INT NOT NULL DEFAULT 1,
  prix_unitaire DOUBLE NOT NULL,
  CONSTRAINT fk_lignes_facture FOREIGN KEY (facture_id)
    REFERENCES factures_paiement(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS compteurs_facture (
  annee INT PRIMARY KEY,
  dernier_numero INT NOT NULL DEFAULT 0
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS logs_actions (
  id INT AUTO_INCREMENT PRIMARY KEY,
  utilisateur_id INT NULL,
  action VARCHAR(80) NOT NULL,
  entite VARCHAR(60) NOT NULL,
  entite_id INT NULL,
  detail VARCHAR(500) NULL,
  cree_le DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  INDEX idx_logs_actions_date (cree_le),
  INDEX idx_logs_actions_entite (entite, entite_id),
  CONSTRAINT fk_logs_actions_utilisateur FOREIGN KEY (utilisateur_id)
    REFERENCES utilisateurs(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Compteur de l'année courante : la première facture de l'année sera 0001.
INSERT INTO compteurs_facture (annee, dernier_numero)
SELECT YEAR(CURDATE()), 0
WHERE NOT EXISTS (SELECT 1 FROM compteurs_facture WHERE annee = YEAR(CURDATE()));
