# GymFit — Gestion d'une salle de sport

GymFit est une application de bureau JavaFX pour gérer une salle de sport. Elle
utilise Java 21, Maven et MySQL avec JDBC. Le dépôt contient aussi une page
vitrine statique publiée sur Vercel.

## Contenu du dépôt

- `src/main/java/com/sallesport/` : application, contrôleurs, accès aux
  données, règles métier et composants d'interface.
- `src/main/resources/fxml/` et `src/main/resources/css/` : écrans et styles
  JavaFX.
- `database/` : script SQL maître, migrations, configuration Docker et scripts
  de démarrage local.
- `src/test/java/` : tests unitaires et test d'intégration MariaDB.
- `site/` : page vitrine HTML/CSS/JavaScript, sans étape de compilation.
- `docs/` : modèle de données et configuration PayDunya.

Le script maître pour créer ou mettre à niveau la base est
[`database/gestion_salle_sport_complete.sql`](database/gestion_salle_sport_complete.sql).
Il cible **`gestion_salle_sport`**, crée les tables applicatives, ajoute les
colonnes manquantes des schémas historiques et installe les vues nécessaires.
Le dossier `database/migrations/` conserve les migrations individuelles pour
consulter ou appliquer les évolutions une par une.

## Prérequis

- Java 21
- Maven
- Docker Desktop et Docker Compose, uniquement si vous ne disposez pas déjà
  d'une base MariaDB locale

## Base locale déjà installée (XAMPP / MariaDB)

Lorsque MariaDB écoute déjà sur le port **3307** avec le schéma
`gestion_salle_sport`, aucune variable d'environnement n'est nécessaire : la
configuration par défaut de `DatabaseConfig` pointe dessus avec `root` sans mot
de passe.

```powershell
mvn clean javafx:run
```

Les comptes de démonstration sont `admin/admin123`, `reception/reception123`,
`coach/coach123` et `MB0001/membre123`. Si votre base utilise d'autres
identifiants, surchargez `SALLESPORT_DB_URL`, `SALLESPORT_DB_USER` et
`SALLESPORT_DB_PASSWORD` comme indiqué dans la section Docker ci-dessous.

## Démarrer avec Docker sous Windows

Depuis la racine du dépôt, dans PowerShell :

```powershell
$db = 'database'
Copy-Item "$db\.env.example" "$db\.env"
```

Le fichier `.env` contient les paramètres locaux de MySQL et de l'application.
Modifiez-les si nécessaire, puis démarrez la base :

```powershell
docker compose --env-file "$db\.env" -f "$db\compose.yaml" up -d
docker compose --env-file "$db\.env" -f "$db\compose.yaml" ps
```

Le premier démarrage initialise le volume Docker `gymfit_mysql_data` avec le
schéma courant. Les données persistent lorsque le conteneur est arrêté. Les
changements ultérieurs du fichier SQL ne sont pas rejoués automatiquement sur
un volume déjà initialisé.

Avant de lancer l'application depuis ce même terminal, configurez les variables
de connexion Java en accord avec le fichier `.env` :

```powershell
$env:SALLESPORT_DB_URL = 'jdbc:mysql://localhost:3307/gestion_salle_sport?useSSL=false&serverTimezone=UTC&useUnicode=true&characterEncoding=UTF-8'
$env:SALLESPORT_DB_USER = 'gymfit_app'
$env:SALLESPORT_DB_PASSWORD = 'gymfit_local_password'
mvn javafx:run
```

Si vous avez modifié les identifiants dans `.env`, utilisez ici les mêmes
valeurs pour `SALLESPORT_DB_USER` et `SALLESPORT_DB_PASSWORD`. Il est également
possible de lancer `mvn javafx:run` depuis IntelliJ IDEA ou un autre IDE, en
définissant ces variables d'environnement dans sa configuration d'exécution.
La base à utiliser est `gestion_salle_sport`.

Pour arrêter MySQL :

```powershell
docker compose --env-file "$db\.env" -f "$db\compose.yaml" down
```

Pour supprimer aussi le volume et toutes les données locales :

```powershell
docker compose --env-file "$db\.env" -f "$db\compose.yaml" down --volumes
```

Cette dernière commande est destructive : ne l'utilisez pas si vous souhaitez
conserver les données.

## Comptes de démonstration

Le schéma local fournit les comptes suivants : `admin/admin123`,
`reception/reception123`, `coach/coach123` et
`MB0001/membre123`. Ils sont réservés au développement et doivent être
supprimés ou remplacés avant toute utilisation réelle. Un compte coach doit
être associé à une fiche coach et à des membres pour accéder au suivi sportif.

## Pointage des arrivées

Le réceptionniste ouvre **Présences**. L'écran propose deux modes :

- **Saisie manuelle** : recherche par nom, matricule ou téléphone, ou saisie
  directe d'un matricule comme `GYM-000001` ou `MB0001` ;
- **Scanner QR** : lecture de la carte par webcam (ZXing), avec choix de la
  caméra et arrêt propre.

Le QR d'une carte contient `GYM-000001|<jeton>` : aucun nom, téléphone ou autre
donnée personnelle. Le matricule et le jeton sont vérifiés en base à chaque
scan. Un pointage exige un dossier actif et un abonnement valable le jour même.
Un second scan du même adhérent est refusé sous 5 minutes, puis accepté de
nouveau. Chaque scan, accepté ou refusé, est conservé dans `scans_presence`.

La procédure de test complète (saisie manuelle, scanner QR, refus, journal) est
décrite dans [`docs/pointage-qr.md`](docs/pointage-qr.md).

## Schéma et migrations

- Pour une base **neuve** ou une base **existante**, faites une sauvegarde puis
  lancez [`database/gestion_salle_sport_complete.sql`](database/gestion_salle_sport_complete.sql).
  Il cible uniquement `gestion_salle_sport`.
- Le script maître contient toutes les tables applicatives actuelles : comptes,
  membres, coachs, abonnements, paiements, séances, présences, QR, parcours
  sportif, objectifs, performances, notifications, paramètres et vues.
- Il contient aussi les migrations nécessaires aux schémas historiques :
  profil membre, jeton QR, profil PayDunya, formules d'abonnement, présences
  physiques et colonnes `source` / `statut_validation` des performances.
- Les fichiers individuels de [`database/migrations/`](database/migrations/)
  restent disponibles comme historique des évolutions. Ils ne doivent pas être
  rejoués par-dessus le script maître après son application.
- Le script ajoute les index ou colonnes manquants uniquement lorsqu'ils sont
  absents. Les index uniques ne sont posés que si aucune doublure n'est
  détectée.

Le modèle relationnel et les règles de données sont décrits dans
[`docs/modele-donnees.md`](docs/modele-donnees.md). Les tests MariaDB sont
opt-in et utilisent la configuration locale définie par l'environnement.

## Tests

Les tests unitaires se lancent depuis la racine du projet :

```powershell
mvn test
```

## Paiement en ligne

L'écran d'encaissement peut générer un lien de paiement PayDunya pour les
moyens activés sur le compte marchand. Sans clés API, l'application utilise
son mode de démonstration local : aucun paiement réel n'est effectué.
Consultez [`docs/paydunya.md`](docs/paydunya.md) pour la configuration. Le
modèle sans clés est [`paydunya.properties.example`](paydunya.properties.example).

## Page vitrine

La page statique publiée sur Vercel se trouve dans `site/`. Pour la déployer
avec l'outil Vercel :

```powershell
vercel deploy site --prod
```

## Contribution et données sensibles

## Organisation du projet

```
gestion-salle-sport/
├── pom.xml                         → dépendances et commandes Maven
├── database/
│   ├── gestion_salle_sport_complete.sql → script maître complet
│   ├── compose.yaml                → MySQL local pour l'équipe
│   └── migrations/                 → changements SQL versionnés
├── docs/
│   ├── modele-donnees.md           → diagramme relationnel et conventions
│   ├── architecture-paiement.md    → choix techniques du paiement
│   └── paydunya.md                 → configuration du paiement
├── src/main/java/com/sallesport/
│   ├── app/                        → démarrage JavaFX
│   ├── config/                     → base, paiement et paramètres
│   ├── controller/                 → contrôleurs d'écrans
│   ├── dao/                        → accès aux données et services métier
│   ├── model/                      → modèles et objets de transfert
│   ├── security/                   → session, authentification, autorisations
│   └── shared/                     → composants et enums partagés
├── src/main/resources/
│   ├── fxml/                       → vues JavaFX
│   └── css/                        → styles
└── src/test/java/                  → tests JUnit
```

## Démarrer en équipe

Prérequis : Java 21, Maven et Docker Desktop avec le plugin `docker compose`.
Le dépôt contient le schéma complet de développement, les migrations et le modèle
relationnel ; aucun collègue n'a besoin de récupérer la base de données d'un autre.

Depuis la racine du dépôt, sous PowerShell :

```powershell
Copy-Item database\.env.example database\.env
# Modifiez database\.env si nécessaire, puis démarrez MySQL et l'application :
.\database\dev.ps1
```

Le script démarre MySQL 8.4 en local sur le port 3307 et lance l'application.
Pour initialiser ou mettre à niveau la base, utilisez
[`database/gestion_salle_sport_complete.sql`](database/gestion_salle_sport_complete.sql).
Les données persistent dans le volume Docker `gymfit_mysql_data`. Arrêter le
conteneur ne les efface pas.

Pour repartir de zéro en développement uniquement :

```powershell
docker compose --env-file database\.env -f database\compose.yaml down
docker compose --env-file database\.env -f database\compose.yaml down --volumes
```

La seconde commande supprime définitivement le volume local et toutes ses
données. Ne l'utilisez pas sur une base qui contient des données à conserver.

Comptes de démonstration : `admin/admin123`, `reception/reception123`,
`coach/coach123` et `MB0001/membre123`. Ils sont
réservés au développement et ne doivent jamais être utilisés en production.
Le compte coach doit être associé explicitement à une fiche coach et à des
membres pour accéder au suivi sportif.

### Schéma et migrations

- [`docs/modele-donnees.md`](docs/modele-donnees.md) : modèle relationnel,
  séparation cours collectifs / entraînements du programme et conventions.
- [`database/gestion_salle_sport_complete.sql`](database/gestion_salle_sport_complete.sql) :
  création ou mise à niveau complète de `gestion_salle_sport`.
- [`database/migrations/`](database/migrations/) : évolutions à appliquer une
  seule fois à une base existante, conservées pour référence.
- Pour une installation complète, exécutez le script maître avec
  `SOURCE C:/chemin/gestion_salle_sport_complete.sql;` dans MariaDB/MySQL.
  Sauvegardez d'abord toute base contenant des données à conserver.

Pour ouvrir la base sans démarrer l'application :

```powershell
docker compose --env-file database\.env -f database\compose.yaml up -d
docker compose --env-file database\.env -f database\compose.yaml ps
```

Dans IntelliJ IDEA : ouvrez le dossier comme projet Maven. Pour partager le même
schéma, démarrez d'abord le service MySQL ci-dessus et configurez les variables
`SALLESPORT_DB_URL`, `SALLESPORT_DB_USER` et `SALLESPORT_DB_PASSWORD` dans la
configuration d'exécution de l'IDE à partir des valeurs de `database/.env`.

## Paiement en ligne PayDunya

L'écran d'encaissement peut générer un lien de paiement Wave, Orange Money,
MTN ou carte via PayDunya. Sans clés API, l'application utilise une page de
démonstration locale (aucun paiement réel).

Pour ouvrir le compte marchand (NINEA/RCCM), obtenir les clés et configurer
le mode test ou production, consultez **[docs/paydunya.md](docs/paydunya.md)**.
Le modèle de configuration sans secrets est
[`paydunya.properties.example`](paydunya.properties.example).

Le détail des choix techniques (agrégateur, page hébergée, vérification,
limite « clés locales ») est expliqué dans
**[docs/architecture-paiement.md](docs/architecture-paiement.md)**.

## Workflow de contribution

1. Créer une branche dédiée à la tâche et garder les changements ciblés.
2. Pour toute évolution du modèle, mettre à jour le script de création, ajouter
   une migration numérotée pour les bases existantes et actualiser
   [`docs/modele-donnees.md`](docs/modele-donnees.md).
3. Ne jamais modifier une migration déjà appliquée : ajouter une nouvelle version.
4. Lancer `mvn test` avant de proposer les changements.
5. Ne pas versionner `database/.env`, de vrais identifiants, ni des données de
   membres réels.

## Sécurité

Les mots de passe sont stockés sous forme de condensats BCrypt. Les comptes et
données insérés par le script SQL sont des exemples réservés au développement :
réinitialisez ou supprimez-les avant tout déploiement réel. Les secrets
d'application et de base doivent être fournis hors du dépôt.

