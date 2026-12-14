-- Lien explicite entre un compte MEMBRE et sa fiche membre.
--
-- L'espace membre resolvait la fiche en supposant que l'identifiant de
-- connexion ETAIT le numero (MB0001). L'inscription publique autorise un
-- identifiant libre : sans ce lien, un membre auto-inscrit ne pouvait plus
-- acceder a son espace (« Espace membre indisponible »).
ALTER TABLE utilisateurs
    ADD COLUMN numero_membre VARCHAR(10) NULL DEFAULT NULL,
    ADD UNIQUE KEY uq_utilisateurs_numero_membre (numero_membre);

-- Retour arriere : les comptes dont l'identifiant est deja un numero membre.
UPDATE utilisateurs
   SET numero_membre = username
 WHERE type = 'MEMBRE'
   AND username REGEXP '^MB[0-9]{4}$';
