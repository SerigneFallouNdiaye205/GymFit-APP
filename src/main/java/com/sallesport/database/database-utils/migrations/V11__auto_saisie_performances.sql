-- Progression P2 : auto-saisie membre et validation coach.
--
-- Une mesure saisie par le membre n'a pas de coach attestant sa valeur :
-- coach_id devient donc nullable. Les mesures historiques restent officielles
-- (source COACH, statut VALIDE) et ne changent pas de comportement.
-- Le validateur est un utilisateur, pas un coach : la décision reste traçable
-- sans imposer de fiche coach à un administrateur.

-- La contrainte doit être supprimée dans un ALTER séparé : MySQL conserve son
-- nom dans le dictionnaire jusqu'à la fin de l'instruction et refuserait de la
-- recréer dans le même lot (errno 121).
ALTER TABLE performances DROP FOREIGN KEY performances_ibfk_2;

ALTER TABLE performances
  MODIFY coach_id INT NULL,
  ADD COLUMN source VARCHAR(16) NOT NULL DEFAULT 'COACH' AFTER coach_id,
  ADD COLUMN statut_validation VARCHAR(16) NOT NULL DEFAULT 'VALIDE' AFTER source,
  ADD COLUMN valide_le DATETIME NULL AFTER enregistre_le,
  ADD COLUMN valide_par_utilisateur_id INT NULL AFTER valide_le,
  ADD COLUMN commentaire_validation VARCHAR(300) NULL AFTER valide_par_utilisateur_id,
  ADD CONSTRAINT performances_valideur_fk
    FOREIGN KEY (valide_par_utilisateur_id) REFERENCES utilisateurs(id),
  ADD CONSTRAINT performances_source_chk
    CHECK (source IN ('COACH', 'MEMBRE')),
  ADD CONSTRAINT performances_statut_chk
    CHECK (statut_validation IN ('EN_ATTENTE', 'VALIDE', 'REFUSEE')),
  ADD INDEX idx_performances_validation (statut_validation, enregistre_le),
  ADD INDEX idx_performances_source (source);

ALTER TABLE performances
  ADD CONSTRAINT performances_ibfk_2
    FOREIGN KEY (coach_id) REFERENCES coachs(id);
