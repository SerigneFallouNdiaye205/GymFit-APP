# Paiement en ligne PayDunya

L'écran **Paiements → Enregistrer un paiement** sait encaisser en espèces,
mais aussi générer un lien de paiement Wave, Orange Money, MTN ou carte
bancaire. Ce lien est une facture hébergée par **PayDunya** : le client paie
sur la page sécurisée de PayDunya, puis l'accueil vérifie le statut avant
d'enregistrer le règlement.

> **Sans compte marchand validé, aucun paiement réel n'est possible.**
> PayDunya, comme Wave Business, Orange Money Marchand, CinetPay ou Kkiapay,
> exige une entreprise déclarée : **NINEA** (et souvent **RCCM**), pièce
> d'identité du dirigeant, justificatif d'adresse et compte de règlement.
> Tant que ces documents ne sont pas fournis, l'application reste en mode
> démonstration locale (aucun argent ne circule).

---

## 1. Ouvrir un compte marchand PayDunya (Sénégal)

1. Créer un compte **Business** sur <https://paydunya.com/signup>.
2. Renseigner l'identité de la salle :
   - raison sociale et enseigne (ex. GymFit) ;
   - **NINEA** et, si disponible, **RCCM** ;
   - adresse, téléphone, e-mail ;
   - pièce d'identité du représentant légal ;
   - compte bancaire ou compte marchand mobile money pour les règlements.
3. Transmettre les justificatifs demandés et attendre la validation KYC.
   PayDunya peut demander des précisions ; le compte n'est pas opérationnel
   avant cette validation.
4. Une fois le compte activé, ouvrir **Integration API** dans le menu de
   gauche, puis **Set up a new application**.
5. Dans l'application créée, activer :
   - **Test mode, I want to make payment tests** ;
   - **Enable production mode** (à conserver pour plus tard).
6. Récupérer les trois clés de l'application :
   - `PAYDUNYA-MASTER-KEY` ;
   - `PAYDUNYA-PRIVATE-KEY` ;
   - `PAYDUNYA-TOKEN`.
7. Créer un **client fictif** dans l'onglet *Fictitious customers* du sandbox,
   avec un solde suffisant pour les tests. C'est ce compte qui simule le
   paiement, sans argent réel.

Les clés de test et de production sont différentes. Ne mélangez jamais les
deux : une clé de test sur l'endpoint de production (ou l'inverse) renvoie
une erreur d'authentification.

---

## 2. Configurer l'application

Deux méthodes, au choix. Les variables d'environnement sont prioritaires sur
le fichier, et les propriétés système (`-Dpaydunya.masterKey=...`) sont
prioritaires sur les variables.

### A. Fichier local (recommandé pour un poste de travail)

```powershell
Copy-Item paydunya.properties.example paydunya.properties
```

Remplir ensuite `paydunya.properties` :

```properties
paydunya.masterKey=...
paydunya.privateKey=...
paydunya.token=...
paydunya.mode=test
paydunya.storeName=GymFit
```

Le fichier `paydunya.properties` est **ignoré par Git**. Ne le joignez jamais
à un commit, un ticket ou une capture d'écran.

### B. Variables d'environnement (recommandé en production)

```powershell
$env:PAYDUNYA_MASTER_KEY="..."
$env:PAYDUNYA_PRIVATE_KEY="..."
$env:PAYDUNYA_TOKEN="..."
$env:PAYDUNYA_MODE="test"   # ou "live"
$env:PAYDUNYA_STORE_NAME="GymFit"
```

Sous Windows, ces variables peuvent être définies durablement via
*Paramètres système → Variables d'environnement*. Un redémarrage de
l'application est nécessaire après un changement.

### Tableau des réglages

| Clé | Variable d'environnement | Défaut | Rôle |
| --- | --- | --- | --- |
| `paydunya.masterKey` | `PAYDUNYA_MASTER_KEY` | vide | Clé master de l'application |
| `paydunya.privateKey` | `PAYDUNYA_PRIVATE_KEY` | vide | Clé privée |
| `paydunya.token` | `PAYDUNYA_TOKEN` | vide | Token de l'application |
| `paydunya.mode` | `PAYDUNYA_MODE` | `test` | `test` (sandbox) ou `live` |
| `paydunya.storeName` | `PAYDUNYA_STORE_NAME` | `GymFit` | Nom affiché sur la page de paiement |
| `paydunya.returnUrl` | `PAYDUNYA_RETURN_URL` | vide | Retour après paiement (URL publique) |
| `paydunya.cancelUrl` | `PAYDUNYA_CANCEL_URL` | vide | Retour après annulation (URL publique) |
| `paydunya.callbackUrl` | `PAYDUNYA_CALLBACK_URL` | vide | IPN PayDunya (URL publique) |
| `paydunya.baseUrl` | `PAYDUNYA_BASE_URL` | vide | Surcharge technique (tests) |

`returnUrl`, `cancelUrl` et `callbackUrl` sont **facultatifs**. Sans serveur
public (HTTPS), laissez-les vides : PayDunya affiche sa propre page de
confirmation et l'application vérifie le statut par API.

---

## 3. Utilisation dans l'écran d'encaissement

1. Choisir l'adhérent, l'abonnement et le montant.
2. Choisir un mode en ligne (Wave, Orange Money, MTN ou carte).
3. Cliquer sur **Ouvrir le paiement** :
   - si les clés sont configurées, une facture PayDunya est créée et le
     navigateur s'ouvre sur la page de paiement ;
   - le QR code affiché encode la même URL : le client peut le scanner avec
     son téléphone ;
   - si les clés manquent, l'application bascule sur la page de démonstration
     locale (aucun paiement réel).
4. Le client règle sur la page PayDunya.
5. Cliquer sur **Vérifier le paiement** :
   - `completed` : le statut passe à **Encaissé (validé)** ;
   - `pending` : le règlement est encore en cours ;
   - `cancelled` / `failed` : le statut du règlement est mis à jour en conséquence.
6. Cliquer sur **Enregistrer le paiement**. Si une facture a été générée et
   que le statut est « validé », l'application revérifie le paiement auprès de
   PayDunya, son montant et sa référence avant d'écrire en base.

Un règlement en ligne marqué « validé » ne peut pas être enregistré sans
facture PayDunya confirmée. L'application vérifie la signature, le statut,
le montant et la référence renvoyés par PayDunya. Une facture encore en
attente peut être enregistrée au statut « En attente de confirmation ».

Pour une souscription ou un renouvellement en ligne, l'abonnement reste
`EN_ATTENTE_PAIEMENT` jusqu'à cette confirmation. Le paiement et la facture
sont alors enregistrés dans la même transaction que l'activation, sous réserve
qu'aucun autre abonnement actif de l'adhérent ne chevauche la période.

Le bouton **Copier le lien** permet de partager l'URL par WhatsApp ou un autre
canal de messagerie externe si le client n'est pas devant le comptoir.

---

## 4. Passer en production

1. Dans PayDunya, ouvrir l'application → **Update the configuration** →
   **Yes, the application is ready** pour activer le mode production.
2. Remplacer les clés de test par les clés de production.
3. Mettre `paydunya.mode=live` (ou `PAYDUNYA_MODE=live`).
4. Redémarrer l'application.
5. Faire un test réel de faible montant, vérifier le règlement et le reçu
   dans le tableau de bord PayDunya.

L'interface indique le mode courant sous le bouton de paiement
(« test » ou « production »).

---

## 5. Sécurité

- Les clés ne sont **jamais** écrites dans le code ni dans un fichier suivi
  par Git. `paydunya.properties` et `src/main/resources/paydunya.properties`
  sont dans `.gitignore`.
- `PayDunyaConfig.toString()` masque les clés ; aucun journal applicatif ne
  les affiche.
- La réponse de vérification est authentifiée par le **hash SHA-512** de la
  clé master renvoyé par PayDunya. Un hash invalide interrompt la
  confirmation.
- Si une clé a été exposée (capture, commit, message), révoquez-la
  immédiatement dans **Integration API** et générez-en une nouvelle.
- En production, utilisez un compte PayDunya dédié à la salle, avec un mot de
  passe fort et la double authentification si elle est proposée.

---

## 6. Limites connues

- **MTN Mobile Money** n'a pas de canal PayDunya pour le Sénégal. Le mode
  reste proposé, mais sans restriction de canal : PayDunya affiche les moyens
  réellement actifs du compte. Pour un déploiement au Bénin, ajoutez le canal
  `mtn-benin` dans `ModePaiement.getCanalPayDunya()`.
- Avant l'enregistrement du paiement, le token et le lien sont conservés en
  mémoire. Après l'enregistrement au statut `EN_ATTENTE`, ils sont persistés
  dans la base et peuvent être rouverts ou réconciliés après redémarrage.
- **Pas d'IPN** : l'application vérifie le statut à la demande (bouton
  « Vérifier le paiement » et contrôle final à l'enregistrement). Pour un
  fonctionnement multi-poste ou sans intervention de l'accueil, exposez un
  endpoint HTTPS public et renseignez `paydunya.callbackUrl`.
- **Sans NINEA/RCCM validés**, PayDunya ne délivre pas de clés de production.
  La simulation locale n'est jamais enregistrée comme paiement encaissé.
- Le sandbox PayDunya ne doit jamais être utilisé pour encaisser de l'argent
  réel.

---

## 7. Dépannage

| Symptôme | Cause probable | Solution |
| --- | --- | --- |
| « PayDunya n'est pas configuré » | Clés absentes ou incomplètes | Renseigner les trois clés puis redémarrer |
| HTTP 401 / 403 | Mauvaise clé ou clé de test sur l'endpoint live | Vérifier `paydunya.mode` et les clés |
| « Clé invalide » | Application PayDunya désactivée ou clé révoquée | Régénérer les clés dans Integration API |
| « Transaction not found » | Token inconnu, facture expirée ou mauvais environnement | Recréer un lien de paiement |
| « La réponse PayDunya n'a pas pu être authentifiée » | Hash différent de SHA-512(masterKey) | Vérifier la clé master, recréer la facture |
| « Impossible de joindre PayDunya » | Pas d'Internet, proxy ou pare-feu | Vérifier la connexion du poste |
| Le QR ouvre une page locale | PayDunya non configuré | Normal : mode démonstration |
| Le QR ne s'ouvre pas sur le téléphone | Téléphone hors du réseau local | Utiliser « Copier le lien » ou configurer PayDunya |

---

## 8. Fichiers concernés

| Fichier | Rôle |
| --- | --- |
| `src/main/java/com/sallesport/payment/paydunya/PayDunyaConfig.java` | Lecture des clés et du mode |
| `src/main/java/com/sallesport/payment/paydunya/PayDunyaClient.java` | Création de facture, vérification, hash |
| `src/main/java/com/sallesport/payment/paydunya/PayDunyaException.java` | Erreur lisible |
| `src/main/java/com/sallesport/controller/AjouterPaiementController.java` | Boutons, QR, vérification, enregistrement |
| `src/main/resources/fxml/ajouter-paiement.fxml` | Zone de paiement en ligne |
| `paydunya.properties.example` | Modèle de configuration (sans secrets) |
| `docs/paydunya.md` | Ce guide |

Le mode démonstration locale reste dans
`src/main/java/com/sallesport/payment/PaiementDemoServeur.java` et
`src/main/resources/web/paiement-demo.html`. Il s'active automatiquement
quand les clés PayDunya sont absentes.

---

## 9. Références

- Documentation HTTP/JSON : <https://developers.paydunya.com/doc/EN/http_json>
- Introduction et opérateurs disponibles :
  <https://developers.paydunya.com/doc/EN/introduction>
- Création de compte : <https://paydunya.com/signup>
