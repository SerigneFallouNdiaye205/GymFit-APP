# Architecture du paiement en ligne

Cette note explique **comment le paiement en ligne est organisé** dans GymFit et
**pourquoi ce choix est le bon** pour une application desktop. Elle complète
[`paydunya.md`](paydunya.md), qui décrit la configuration du compte marchand.

---

## 1. Contrainte de départ

GymFit est une application **desktop monoposte** (Java 21 + JavaFX), sans serveur
applicatif. Le poste d'accueil est à la fois le client et le marchand. Il n'existe
donc **aucun backend** pour héberger des secrets ou recevoir des notifications :
tout doit tenir dans l'application.

---

## 2. Deux modes, une bascule automatique

| Mode | Condition | Comportement |
| --- | --- | --- |
| **Réel** | les 3 clés PayDunya sont présentes (`estConfigure()`) | l'application crée une facture chez PayDunya et ouvre sa **page de paiement hébergée** |
| **Démonstration locale** | clés absentes | page de paiement **simulée** servie en local (QR + `PaiementDemoServeur`), aucun argent réel |

La bascule est **automatique** : `PayDunyaConfig.estConfigure()` est testé à
l'affichage de l'écran d'encaissement. Aucune modification de code n'est requise
pour passer de l'un à l'autre.

---

## 3. Parcours nominal (mode réel)

1. L'accueil choisit l'adhérent, l'abonnement, le montant et un mode en ligne
   (Wave, Orange Money, MTN ou carte).
2. **Ouvrir le paiement** crée une facture (`checkout-invoice/create`) et ouvre la
   page sécurisée PayDunya ; le QR encode la même URL. Après l'enregistrement du
   paiement en attente, son `token` et son URL sont persistés
   (`paiements.token_paydunya`, `paiements.url_paydunya`).
3. Le client règle sur la page PayDunya (le canal est restreint à l'opérateur
   choisi, ex. `wave-senegal`).
4. **Vérifier le paiement** interroge le statut (`checkout-invoice/confirm`).
5. Si `COMPLETED`, l'écran affiche **« Membre payé »** et le **reçu officiel**
   (`receipt_url`) devient consultable.
6. **Enregistrer le paiement** : le statut est **re-vérifié** auprès de PayDunya
   avec contrôle du montant et de la référence avant l'écriture en base.

## 3.1 Souscription et renouvellement

- En espèces, l'abonnement actif, le paiement encaissé et sa facture sont créés
  dans la même transaction.
- En ligne, la souscription reste `EN_ATTENTE_PAIEMENT` et le paiement
  `EN_ATTENTE` jusqu'à confirmation PayDunya. La confirmation enregistre le
  paiement, active l'abonnement si sa période ne chevauche pas un autre contrat
  et émet la facture, atomiquement.
- Une seule période active par adhérent est autorisée. Les contrôles portent sur
  le chevauchement complet des périodes et sont sérialisés par adhérent.
- Si un contrat actif chevauche exceptionnellement une souscription déjà payée,
  le paiement et la facture restent enregistrés, mais l'abonnement passe à
  `EN_ATTENTE_ACTIVATION` au lieu de créer un second contrat actif.

---

## 4. Pourquoi un agrégateur plutôt qu'une API opérateur en direct

- **Une seule intégration** couvre Wave, Orange Money, MTN et la carte.
- La **page de paiement est hébergée** par le prestataire : l'application ne voit
  jamais les coordonnées bancaires, donc aucune contrainte PCI.
- Le prestataire fournit un **environnement de test (sandbox)** et un **reçu
  officiel**.
- Une intégration directe à Wave Business obligerait à construire soi-même
  l'écran de paiement, la confirmation et la réconciliation, opérateur par
  opérateur — plus de code et plus de risques, sans gain fonctionnel.

---

## 5. Sécurité

- Les clés ne sont **jamais** dans le code ni dans un fichier suivi par Git
  (`paydunya.properties` est ignoré) ; elles peuvent aussi venir de variables
  d'environnement.
- La vérification est **authentifiée** par le hash **SHA‑512** de la clé master :
  une réponse non authentifiée interrompt la confirmation.
- Les clés ne sont **jamais journalisées** (`PayDunyaConfig.toString()` les masque).
- Le statut « payé » n'est jamais déduit du navigateur : il est **re-vérifié**
  côté serveur avec son montant et sa référence, y compris au moment de
  l'enregistrement. Une validation manuelle est réservée aux paiements en
  espèces.

---

## 6. Limite assumée : les clés sont locales

Sur un poste monoposte sans backend, les clés marchandes vivent forcément **sur
le poste client**. C'est le compromis imposé par la contrainte « desktop
uniquement ».

Dans un déploiement de production multi-poste, l'architecture professionnelle
serait :

```
Desktop JavaFX  →  API backend (clés + création de facture)  →  PayDunya
                              ↑
                     IPN / webhook de confirmation
```

Le desktop ne détiendrait alors aucun secret, et la confirmation arriverait par
**IPN** sans intervention de l'accueil. Le code actuel est déjà structuré pour
cette évolution : la vérification passe par un client isolé
(`PayDunyaClient`), et l'IPN n'est pas utilisé volontairement (poste derrière un
NAT, sans URL publique), au profit d'une vérification à la demande.

---

## 7. Fichiers concernés

| Fichier | Rôle |
| --- | --- |
| `src/main/java/com/sallesport/payment/paydunya/PayDunyaConfig.java` | Lecture des clés et du mode |
| `src/main/java/com/sallesport/payment/paydunya/PayDunyaClient.java` | Création de facture, vérification, hash |
| `src/main/java/com/sallesport/payment/PaiementDemoServeur.java` | Mode démonstration local |
| `src/main/java/com/sallesport/controller/AjouterPaiementController.java` | Boutons, QR, vérification, enregistrement |
| `paydunya.properties.example` | Modèle de configuration (sans secrets) |

---

## 8. Références

- Configuration du compte marchand et des clés : [`paydunya.md`](paydunya.md)
- Modèle de données : [`modele-donnees.md`](modele-donnees.md)
- Documentation PayDunya : <https://developers.paydunya.com/doc/EN/introduction>
