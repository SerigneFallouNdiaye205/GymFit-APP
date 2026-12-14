-- Migration : portraits separes du jeu GymFit (10 avatars 600x600).
--
-- Le jeu precedent reutilisait des fichiers basse resolution et plusieurs
-- adherents partageaient le meme portrait. Les dix fichiers de ce jeu sont
-- des portraits distincts, ranges dans src/main/resources/images/avatars/.
--
-- Objectif : chaque adherent recent du tableau de bord receptionniste a un
-- portrait different. Les comptes d'equipe gardent leur portrait de role.
--
-- Application : mysql -u root gestion_salle_sport < ce_fichier

USE gestion_salle_sport;

UPDATE membres SET photo = CASE numero_membre
    WHEN 'MB0001' THEN 'images/avatars/06_adherente.png'
    WHEN 'MB0002' THEN 'images/avatars/05_adherent_homme.png'
    WHEN 'MB0003' THEN 'images/avatars/08_adherente_queue_cheval.png'
    WHEN 'MB0004' THEN 'images/avatars/07_adherent_sweat.png'
    WHEN 'MB0005' THEN 'images/avatars/10_adherente_bandeau.png'
    WHEN 'MB0006' THEN 'images/avatars/09_adherent_tshirt_noir.png'
    WHEN 'MB0007' THEN 'images/avatars/05_adherent_homme.png'
    -- Sans portrait distinct disponible, on laisse les initiales teintees.
    WHEN 'MB0008' THEN NULL
    WHEN 'MB0009' THEN 'images/avatars/07_adherent_sweat.png'
    -- Meme nom que MB0011 : les initiales evitent la confusion entre les deux.
    WHEN 'MB0010' THEN NULL
    WHEN 'MB0011' THEN 'images/avatars/10_adherente_bandeau.png'
    WHEN 'MB0012' THEN 'images/avatars/06_adherente.png'
    WHEN 'MB0013' THEN 'images/avatars/04_adherent.png'
    WHEN 'MB0014' THEN 'images/avatars/10_adherente_bandeau.png'
    WHEN 'MB0015' THEN 'images/avatars/08_adherente_queue_cheval.png'
    WHEN 'MB0016' THEN 'images/avatars/06_adherente.png'
    WHEN 'MB0017' THEN 'images/avatars/05_adherent_homme.png'
    ELSE photo
END
WHERE numero_membre IN (
    'MB0001', 'MB0002', 'MB0003', 'MB0004', 'MB0005', 'MB0006',
    'MB0007', 'MB0008', 'MB0009', 'MB0010', 'MB0011', 'MB0012',
    'MB0013', 'MB0014', 'MB0015', 'MB0016', 'MB0017'
);

-- Comptes d'equipe : un portrait de role par compte.
UPDATE utilisateurs SET photo = CASE username
    WHEN 'admin' THEN 'images/avatars/01_administrateur.png'
    WHEN 'reception' THEN 'images/avatars/03_receptionniste.png'
    WHEN 'coach' THEN 'images/avatars/02_coach.png'
    ELSE photo
END
WHERE username IN ('admin', 'reception', 'coach');

-- Comptes adherents : la photo suit toujours la fiche membres.
UPDATE utilisateurs u
JOIN membres m ON m.numero_membre = u.numero_membre
SET u.photo = m.photo
WHERE u.type = 'MEMBRE';

-- Comptes adherents orphelins (fiche supprimee) : initiales.
UPDATE utilisateurs SET photo = NULL
WHERE type = 'MEMBRE'
  AND numero_membre NOT IN (SELECT numero_membre FROM membres);
