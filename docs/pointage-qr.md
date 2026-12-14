# Pointage par QR code

Le QR d'une carte contient uniquement :

```text
GYM-000001|<jeton>
```

Le jeton est un UUID sans tirets (32 caractères hexadécimaux). Aucun nom,
téléphone ou autre donnée personnelle n'est écrit dans le QR : le matricule
et le jeton sont vérifiés en base au moment du scan.

## 1. Préparer la base

Sur une base existante, sauvegarder puis appliquer :

```text
database/migrations/2026-11-30_qr_pointage.sql
```

Cette migration :

- ajoute `membres.qr_token`, `objectif`, `poids` et `taille` si nécessaire ;
- remplit les jetons manquants avec `UUID()` ;
- crée le trigger d'insertion `gss_membres_qr_avant_insert` ;
- crée la table `scans_presence` (journal des scans acceptés et refusés) ;
- crée la vue `v_adherents`.

Vérifier ensuite :

```sql
SELECT numero_membre, nom, prenom, qr_token
FROM membres
ORDER BY numero_membre;

SELECT statut_affiche, jours_restants, qr_token
FROM v_adherents
ORDER BY numero_membre;
```

Sur une base neuve, `gestion_salle_sport.sql` contient déjà ces éléments.

### 1 bis. Compléter le pointage (résultat, historique, audit)

Appliquer ensuite :

```text
database/migrations/2026-12-01_presences_complet.sql
```

Cette seconde migration :

- ajoute `presences_physiques.resultat` (défaut `ACCEPTE`) et `motif` ;
- crée la table `logs_actions` (annulations et actions sensibles) ;
- enregistre `presences.fenetre_doublon_minutes` (5 par défaut) dans
  `parametres`.

La fenêtre anti-doublon est lue à chaque scan : la modifier dans
`parametres` prend effet immédiatement, sans redémarrer l'application.

```sql
UPDATE parametres
SET valeur = '10'
WHERE cle = 'presences.fenetre_doublon_minutes';
```

## 2. Générer une carte test

1. Se connecter avec un compte administrateur ou réceptionniste.
2. Ouvrir **Adhérents**, choisir un adhérent disposant d'un abonnement actif.
3. Ouvrir sa **carte d'adhérent**.
4. Vérifier que le QR est affiché (220 px à l'écran, au moins 60 × 60 pt
   dans le PDF).
5. Exporter la carte en PNG ou PDF, ou l'afficher sur un téléphone pour le
   test du scanner QR.

Un bouton **Régénérer le QR**, réservé à l'administrateur, invalide l'ancienne
carte après confirmation.

## 3. Tester la saisie manuelle

1. Se connecter avec un compte réceptionniste.
2. Ouvrir **Présences** et sélectionner **Saisie manuelle**.
3. Rechercher un adhérent par nom, matricule ou téléphone, sélectionner le
   résultat puis cliquer sur **Pointer l'adhérent sélectionné**.
4. Recommencer en saisissant directement un matricule tel que `GYM-000001`
   ou `MB0001`, puis cliquer sur **Pointer**.
5. Résultat attendu : le pointage apparaît avec la source **Saisie manuelle**.

## 4. Tester le scanner QR

1. Brancher ou activer une webcam.
2. Ouvrir **Présences** et sélectionner **Scanner QR**.
3. Choisir la caméra, puis cliquer sur **Démarrer le scanner**.
4. Présenter le QR à environ 20–30 cm, stable et bien éclairé.
5. Résultat attendu : le pointage apparaît avec la source **Scanner QR**. Le
   scanner attend 2,5 secondes avant de relire le même QR pour éviter les
   doublons en rafale.
6. Cliquer sur **Arrêter le scanner** ou quitter l'écran : la caméra est
   libérée.

## 5. Vérifier les refus

| Cas | Message attendu | Couleur |
| --- | --- | --- |
| Contenu hors format | QR non reconnu | rouge |
| Matricule inconnu ou jeton modifié | Adhérent introuvable ou QR invalide | rouge |
| Abonnement expiré ou absent | Abonnement expiré ou inexistant | rouge |
| Deuxième scan dans la fenêtre anti-doublon (5 minutes par défaut) | Déjà pointé | orange |
| Saisie manuelle par un compte non autorisé | Saisie réservée à la réception | — |

Après la fenêtre configurée, un nouveau scan du même adhérent crée une
nouvelle présence. Le doublon est journalisé dans `scans_presence` mais il
n'est pas notifié aux administrateurs : seuls les vrais refus le sont.

## 6. Saisie manuelle

Le mode **Saisie manuelle** est réservé à la réception. Il permet de rechercher
un adhérent ou de saisir directement son matricule, puis enregistre la présence
avec la source `MANUEL`.

## 7. Vérifier le journal

```sql
SELECT scan_le, contenu, statut, motif, membre_id, utilisateur_id
FROM scans_presence
ORDER BY scan_le DESC
LIMIT 20;
```

Les refus sont journalisés avec le statut `REFUSE`. Les acceptations QR et
manuelles utilisent `ACCEPTE` et `ACCEPTE_MANUEL`.

## 8. Tests automatisés

```powershell
mvn test
```

Les tests `QrUtilTest`, `MatriculeUtilTest` et `PresenceServiceTest` couvrent
le format du QR, le jeton invalide, l'abonnement expiré, le doublon de moins
de 5 minutes, la fenêtre anti-doublon configurable, la notification de refus,
les compteurs et la source `MANUEL`.

## 9. Historique et annulation

Le lien **Voir tout l'historique** de l'écran Présences ouvre un écran paginé
filtrable par date, adhérent, source et statut. Les pointages annulés restent
visibles avec le statut **Annulé**.

L'annulation est réservée à l'administrateur (`Permission.PRESENCE_OVERRIDE`).
Elle demande un motif, conserve la ligne et écrit une trace dans
`logs_actions` :

```sql
SELECT cree_le, utilisateur_id, action, entite, entite_id, detail
FROM logs_actions
ORDER BY id DESC
LIMIT 20;
```

## 10. Notification de refus

Chaque refus dépose une notification pour les comptes `ADMINISTRATEUR`
actifs. La cloche de l'en-tête affiche le nombre de refus non lus ; ouvrir le
panneau les marque comme lus.

```sql
SELECT n.cree_le, u.username, n.titre, n.message, n.lue_le
FROM notifications n
JOIN utilisateurs u ON u.id = n.utilisateur_id
ORDER BY n.id DESC
LIMIT 20;
```

## 11. Migration des matricules vers GYM-000001

La base historique stocke `MB0001`. L'application accepte les deux écritures
et affiche `GYM-000001` partout où une personne lit un matricule (cartes,
tableaux, QR). Toute conversion passe par `MatriculeUtil` :

- `versTechnique("GYM-000001")` donne `MB0001` ;
- `versAffichage("MB0001")` donne `GYM-000001` ;
- `normaliser(" gym 1 ")` donne `GYM1` ;
- `formatValide` accepte `MB0001` et `GYM-000001`.

La migration des données n'est pas nécessaire pour faire fonctionner
l'application. Si elle est souhaitée plus tard, elle doit se faire en une
transaction, après sauvegarde, en mettant à jour `membres.numero_membre`, les
cartes déjà imprimées restant lisibles puisque les deux formes sont acceptées.

