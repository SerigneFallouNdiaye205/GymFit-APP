-- Comptes utilisateurs : photo de profil.
-- Les comptes d'equipe (receptionnistes, coachs, administrateurs) peuvent
-- porter une photo comme les adherents ; sans elle, l'Avatar retombe sur
-- les initiales, ce qui reste correct mais moins humain dans la liste.
ALTER TABLE utilisateurs ADD COLUMN photo VARCHAR(255) NULL;
