-- =====================================================
-- Photos de profil : compléter les adhérents sans portrait
-- =====================================================
-- Deux fiches avaient une photo NULL : la liste des adhérents affichait
-- leurs initiales au lieu d'un portrait. Les fichiers existent déjà dans
-- src/main/resources/photos et suivent l'ancien matricule MB.
--
-- Idempotent : une photo déjà renseignée n'est jamais écrasée.
-- =====================================================

USE gestion_salle_sport;

UPDATE membres
   SET photo = 'photos/MB0008.jpg'
 WHERE numero_membre = 'GYM-000008'
   AND (photo IS NULL OR TRIM(photo) = '');

UPDATE membres
   SET photo = 'photos/MB0010.jpg'
 WHERE numero_membre = 'GYM-000010'
   AND (photo IS NULL OR TRIM(photo) = '');

-- Contrôle après exécution :
-- SELECT id, numero_membre, nom, prenom, photo FROM membres
--  WHERE numero_membre IN ('GYM-000008', 'GYM-000010');
