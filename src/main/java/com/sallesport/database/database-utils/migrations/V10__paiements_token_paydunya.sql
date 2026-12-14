-- Ajoute la colonne token PayDunya aux paiements pour permettre la
-- verification ulterieure d'un reglement en ligne (y compris apres
-- fermeture de l'application ou depuis un autre poste).
ALTER TABLE paiements
    ADD COLUMN token_paydunya VARCHAR(120) NULL AFTER reference;
