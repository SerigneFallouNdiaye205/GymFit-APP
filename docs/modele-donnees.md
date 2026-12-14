# Modèle de données

Le schéma de développement est défini dans
[`../src/main/java/com/sallesport/database/database-utils/gestion_salle_sport.sql`](../src/main/java/com/sallesport/database/database-utils/gestion_salle_sport.sql).
Ce fichier représente une base neuve complète et contient les données de
démonstration. Les évolutions d'une base existante sont décrites séparément dans
[`../src/main/java/com/sallesport/database/database-utils/migrations/`](../src/main/java/com/sallesport/database/database-utils/migrations/).

```mermaid
erDiagram
    UTILISATEURS {
        int id PK
        string username UK
        string password_hash
        string type
        string numero_membre
    }
    MEMBRES {
        int id PK
        string numero_membre UK
        string nom
        string prenom
        string statut
    }
    COACHS {
        int id PK
        string nom
        string prenom
        string specialite
    }
    COACH_UTILISATEURS {
        int coach_id PK, FK
        int utilisateur_id UK, FK
    }
    COACH_MEMBRES {
        int coach_id PK, FK
        int membre_id PK, FK
        boolean actif
    }
    FORMULES_ABONNEMENT {
        int id PK
        string nom
        string type_abonnement UK
        int duree_jours
        double prix
        boolean actif
    }
    ABONNEMENTS {
        int id PK
        int membre_id FK
        string type
        double prix
        date date_debut
        date date_fin
        string statut
        int formule_id FK
    }
    PAIEMENTS {
        int id PK
        int membre_id FK
        int abonnement_id FK
        decimal montant
    }
    SEANCES {
        int id PK
        int coach_id FK
        date date_seance
        time heure_debut
        int capacite
    }
    INSCRIPTIONS_SEANCES {
        int id PK
        int membre_id FK
        int seance_id FK
        string statut
    }
    PROGRAMMES {
        int id PK
        int membre_id FK
        int coach_id FK
        int version_active_id FK
    }
    PROGRAMME_VERSIONS {
        int id PK
        int programme_id FK
        int auteur_coach_id FK
        int numero_version
    }
    PROGRAMME_ENTRAINEMENTS {
        int id PK
        int programme_version_id FK
        string titre
        int ordre
    }
    PRESCRIPTIONS_EXERCICES {
        int id PK
        int programme_version_id FK
        int programme_entrainement_id FK
        int exercice_id FK
        int ordre
    }
    EXERCICES {
        int id PK
        string nom UK
        string unite_metrique
    }
    ENTRAINEMENTS {
        int id PK
        int membre_id FK
        int programme_version_id FK
        int programme_entrainement_id FK
        string statut
    }
    ENTRAINEMENT_EXERCICES {
        int id PK
        int entrainement_id FK
        int exercice_id FK
        json prescription_snapshot
    }
    PERFORMANCES {
        int id PK
        int entrainement_exercice_id FK
        int coach_id FK
        decimal valeur
    }
    OBJECTIFS {
        int id PK
        int membre_id FK
        int coach_id FK
        string statut
    }
    PROPOSITIONS_OBJECTIFS {
        int id PK
        int membre_id FK
        int objectif_id FK
        string statut
    }
    HISTORIQUE_OBJECTIFS {
        int id PK
        int objectif_id FK
        int modifie_par_utilisateur_id FK
    }
    PRESENCES_PHYSIQUES {
        int id PK
        int membre_id FK
        int enregistre_par_utilisateur_id FK
    }
    NOTIFICATIONS {
        int id PK
        int utilisateur_id FK
        int membre_id FK
    }

    UTILISATEURS o|--o| MEMBRES : numero_membre
    MEMBRES ||--o{ ABONNEMENTS : possede
    FORMULES_ABONNEMENT o|--o{ ABONNEMENTS : tarife
    MEMBRES ||--o{ PAIEMENTS : effectue
    ABONNEMENTS ||--o{ PAIEMENTS : regle
    COACHS ||--o{ SEANCES : anime
    MEMBRES ||--o{ INSCRIPTIONS_SEANCES : reserve
    SEANCES ||--o{ INSCRIPTIONS_SEANCES : accueille
    COACHS ||--o{ COACH_UTILISATEURS : compte
    UTILISATEURS ||--o| COACH_UTILISATEURS : authentifie
    COACHS ||--o{ COACH_MEMBRES : suit
    MEMBRES ||--o{ COACH_MEMBRES : est_suivi
    MEMBRES ||--o{ PROGRAMMES : recoit
    COACHS ||--o{ PROGRAMMES : construit
    PROGRAMMES ||--o{ PROGRAMME_VERSIONS : versionne
    COACHS ||--o{ PROGRAMME_VERSIONS : publie
    PROGRAMME_VERSIONS ||--o{ PROGRAMME_ENTRAINEMENTS : organise
    PROGRAMME_ENTRAINEMENTS ||--o{ PRESCRIPTIONS_EXERCICES : prescrit
    EXERCICES ||--o{ PRESCRIPTIONS_EXERCICES : reference
    MEMBRES ||--o{ ENTRAINEMENTS : realise
    PROGRAMME_VERSIONS ||--o{ ENTRAINEMENTS : source
    PROGRAMME_ENTRAINEMENTS ||--o{ ENTRAINEMENTS : planifie
    ENTRAINEMENTS ||--|{ ENTRAINEMENT_EXERCICES : capture
    EXERCICES ||--o{ ENTRAINEMENT_EXERCICES : snapshot
    ENTRAINEMENT_EXERCICES ||--o{ PERFORMANCES : mesure
    COACHS ||--o{ PERFORMANCES : observe
    MEMBRES ||--o{ OBJECTIFS : poursuit
    COACHS ||--o{ OBJECTIFS : formalise
    MEMBRES ||--o{ PROPOSITIONS_OBJECTIFS : propose
    OBJECTIFS o|--o{ PROPOSITIONS_OBJECTIFS : formalise
    OBJECTIFS ||--o{ HISTORIQUE_OBJECTIFS : historise
    UTILISATEURS ||--o{ HISTORIQUE_OBJECTIFS : modifie
    MEMBRES ||--o{ PRESENCES_PHYSIQUES : frequente
    UTILISATEURS ||--o{ PRESENCES_PHYSIQUES : enregistre
    UTILISATEURS ||--o{ NOTIFICATIONS : recoit
    MEMBRES o|--o{ NOTIFICATIONS : concerne
```

Les cours collectifs (`seances` / `inscriptions_seances`) sont distincts des
entraînements individuels issus d'un programme (`programme_entrainements` /
`entrainements`). Le compte membre est relié à sa fiche par
`utilisateurs.numero_membre`; il ne faut pas déduire ce lien du nom d'utilisateur.

## Conventions de contribution

- Toute nouvelle table ou colonne doit être ajoutée au schéma de développement,
  à une migration versionnée pour les bases existantes et à ce diagramme.
- Les noms de migration suivent `V<version>__<description>.sql`. Une version
  appliquée ne se modifie pas : on ajoute la suivante.
- Le script de schéma est un point de départ local, pas un outil de mise à jour
  d'une base existante. Ne l'exécutez pas sur une base qui contient des données.
