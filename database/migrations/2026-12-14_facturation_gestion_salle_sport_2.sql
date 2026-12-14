-- Cree les tables de facturation attendues par FacturePaiementDAO.
-- Cible la base utilisee par defaut par l'application.
USE `gestion_salle_sport_2`;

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
