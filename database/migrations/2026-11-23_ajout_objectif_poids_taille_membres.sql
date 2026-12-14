-- Ajout des champs profil adhérent demandés (spec Liste des adhérents).
-- Table cible : membres (table adhérent du repo com.sallesport).
-- Note : la colonne "objectif" (profil) est distincte de la table "objectifs"
-- utilisée pour le suivi/progression sportif.

ALTER TABLE membres
    ADD COLUMN objectif ENUM(
        'PRISE_DE_MASSE',
        'PERTE_DE_POIDS',
        'REMISE_EN_FORME',
        'ENDURANCE',
        'TONIFICATION'
    ) NULL AFTER adresse,
    ADD COLUMN poids DECIMAL(5,2) NULL AFTER objectif,
    ADD COLUMN taille DECIMAL(5,2) NULL AFTER poids;
