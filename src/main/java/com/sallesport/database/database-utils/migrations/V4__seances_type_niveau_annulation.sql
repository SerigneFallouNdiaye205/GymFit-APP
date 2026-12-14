-- V4 : enrichissement de la table seances pour la nouvelle gestion des
-- seances (type de cours, niveau, annulation logique conservee dans
-- l'historique). Les lignes existantes recupèrent des valeurs par defaut
-- reprises des listes de l'application (StylesSeance).

ALTER TABLE seances
  ADD COLUMN type_seance VARCHAR(50) NOT NULL DEFAULT 'Fitness' AFTER nom,
  ADD COLUMN niveau VARCHAR(30) NOT NULL DEFAULT 'Tous niveaux' AFTER type_seance,
  ADD COLUMN annulee TINYINT(1) NOT NULL DEFAULT 0 AFTER capacite;
