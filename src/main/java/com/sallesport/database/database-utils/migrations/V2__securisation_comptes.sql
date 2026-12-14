-- =====================================================================
-- Migration V2 - Securisation des comptes
-- ---------------------------------------------------------------------
-- Constat : la colonne `utilisateurs.password` contenait le mot de passe en
-- clair, compare par egalite SQL lors de la connexion. Le mot de passe de
-- chaque compte etait donc lisible par quiconque pouvait consulter la table,
-- et une sauvegarde de la base suffisait a detruire tous les acces.
--
-- Correction : le mot de passe est remplace par un condensat BCrypt. La
-- verification se fait desormais en Java (PasswordService) et non plus en SQL,
-- une requete etant incapable d'evaluer un hachage.
--
-- La colonne `password` est supprimee et non renommee : la conservere, meme
-- vide, laisserait la porte ouverte a une reecriture future.
--
-- Motifs des comptes de demonstration, en clair, a documenter au jury :
--   admin / admin123          Administrateur
--   reception / reception123  Receptionniste
--   coach / coach123          Coach
--   MB0001 / membre123        Membre
--
-- En usage reel, ces comptes doivent etre reinitialises et les comptes de
-- demonstration supprimes avant toute mise en production.
-- =====================================================================

-- 1. Colonnes attendues par le code.
ALTER TABLE utilisateurs
    ADD COLUMN password_hash VARCHAR(60) NOT NULL DEFAULT '' AFTER password,
    ADD COLUMN date_derniere_connexion DATETIME NULL;

-- 2. Condensats BCrypt (cout 12, sel propre a chaque compte).
UPDATE utilisateurs
    SET password_hash = '$2a$12$rdoqtX6Bm9IbfbstQj3owOQm4gV77l/FaxqHDpY6tH6RwTkdBf4Ju'
    WHERE username = 'admin';

UPDATE utilisateurs
    SET password_hash = '$2a$12$DJBl2f28mps.w28gl2msyurp76q4Sf21R2PP2XUuEKAAFm6nqkPwO'
    WHERE username = 'reception';

UPDATE utilisateurs
    SET password_hash = '$2a$12$T.MPljmdvj3/XHWgD1PF6OVPh5tFCR9A04m0VquMlNapz6kcmUNJu'
    WHERE username = 'coach';

UPDATE utilisateurs
    SET password_hash = '$2a$12$lHpAHYMRjn3t81o4tbM9HeQd25Fq.v970kXe/FfGvu6PgtqriZwFi'
    WHERE username = 'MB0001';

-- 3. Suppression de la colonne en clair.
ALTER TABLE utilisateurs DROP COLUMN password;

