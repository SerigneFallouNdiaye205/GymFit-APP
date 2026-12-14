-- Parametres de la plateforme : magasin cle/valeur unique.
--
-- L'ecran Parametres (role ADMINISTRATEUR) gere l'identite de la salle,
-- la securite des comptes, l'apparence et la maintenance. Ces reglages
-- doivent survivre au redemarrage : ils vivent donc en base, pas dans une
-- preference locale. Le modele cle/valeur evite une migration a chaque
-- nouveau reglage et laisse la table lisible en SQL.
CREATE TABLE IF NOT EXISTS parametres (
    cle         VARCHAR(64)  NOT NULL,
    valeur      VARCHAR(255) NOT NULL,
    modifie_le  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
                             ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (cle)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Valeurs par defaut, inserees une seule fois (INSERT IGNORE : la table
-- peut deja porter une valeur personnalisee, on ne l'ecrase jamais).
INSERT IGNORE INTO parametres (cle, valeur) VALUES
    ('salle.nom',                 'GymFit'),
    ('salle.adresse',             ''),
    ('salle.telephone',           ''),
    ('salle.email',               ''),
    ('salle.devise',              'FCFA'),
    ('salle.slogan',              'PLUS FORT CHAQUE JOUR'),
    ('securite.session_minutes',  '30'),
    ('securite.mdp_longueur_min', '8'),
    ('securite.tentatives_max',   '5'),
    ('securite.suspendre_auto',   'false'),
    ('apparence.theme',           'clair'),
    ('apparence.densite',         'confort'),
    ('maintenance.alertes_jours', '7');
