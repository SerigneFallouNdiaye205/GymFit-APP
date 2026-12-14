CREATE TABLE IF NOT EXISTS programme_entrainements (
    id INT NOT NULL AUTO_INCREMENT,
    programme_version_id INT NOT NULL,
    titre VARCHAR(120) NOT NULL,
    ordre SMALLINT NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_programme_entrainement_ordre (programme_version_id, ordre),
    KEY ix_programme_entrainements_version (programme_version_id),
    CONSTRAINT fk_programme_entrainements_version
        FOREIGN KEY (programme_version_id) REFERENCES programme_versions(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

ALTER TABLE prescriptions_exercices
    ADD COLUMN programme_entrainement_id INT NULL,
    ADD KEY ix_prescriptions_entrainement (programme_entrainement_id, ordre),
    ADD CONSTRAINT fk_prescriptions_entrainement
        FOREIGN KEY (programme_entrainement_id) REFERENCES programme_entrainements(id);

ALTER TABLE entrainements
    ADD COLUMN programme_entrainement_id INT NULL,
    ADD KEY ix_entrainements_programme_entrainement (programme_entrainement_id, statut),
    ADD CONSTRAINT fk_entrainements_programme_entrainement
        FOREIGN KEY (programme_entrainement_id) REFERENCES programme_entrainements(id);

INSERT INTO programme_entrainements (programme_version_id, titre, ordre)
SELECT programme_version_id, 'Entraînement 1', 1
FROM prescriptions_exercices
GROUP BY programme_version_id;

UPDATE prescriptions_exercices pe
JOIN programme_entrainements pt
    ON pt.programme_version_id = pe.programme_version_id
SET pe.programme_entrainement_id = pt.id;

CREATE TABLE IF NOT EXISTS propositions_objectifs (
    id INT NOT NULL AUTO_INCREMENT,
    membre_id INT NOT NULL,
    titre VARCHAR(120) NOT NULL,
    description TEXT NULL,
    echeance DATE NULL,
    statut ENUM('PENDING', 'ACCEPTED', 'DECLINED') NOT NULL DEFAULT 'PENDING',
    objectif_id INT NULL,
    commentaire_coach VARCHAR(500) NULL,
    cree_le TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    traite_le TIMESTAMP NULL,
    PRIMARY KEY (id),
    KEY ix_propositions_objectifs_membre (membre_id, statut, cree_le),
    CONSTRAINT fk_propositions_objectifs_membre
        FOREIGN KEY (membre_id) REFERENCES membres(id),
    CONSTRAINT fk_propositions_objectifs_objectif
        FOREIGN KEY (objectif_id) REFERENCES objectifs(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
