-- Un compte créé par le personnel doit changer son mot de passe temporaire
-- avant d'accéder à l'espace membre.
ALTER TABLE utilisateurs
    ADD COLUMN changement_mot_de_passe_requis TINYINT(1) NOT NULL DEFAULT 0
    AFTER numero_membre;
