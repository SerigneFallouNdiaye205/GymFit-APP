# Progression membre v2 — spécification benchmarkée

> Statut : spec de référence pour l'implémentation P0/P1/P2.
> Périmètre : espace MEMBRE + vue COACH du parcours. Hors périmètre : wearables,
> IA/LLM, social, multi-site.

---

## 1. Principe directeur

Un indicateur de progression n'est pas une décoration. Chaque élément affiché
doit répondre à **une question que le membre se pose réellement**, avoir une
**source de données unique et vérifiable**, une **période explicite**, un
**état vide utile**, et un **rendu lisible sans couleur**.

Règles non négociables :

1. **Aucun chiffre sans source.** Pas de pourcentage inventé, pas de tendance
   dessinée à partir de moins de 2 points.
2. **Aucune double vérité.** `performances` = mesure officielle validée.
   `entrainement_exercices` = exécution déclarée, non officielle tant que la
   séance n'est pas terminée. L'interface nomme la différence.
3. **Le vocabulaire métier est traduit.** Aucun `COMPLETED`, `ACHIEVED` ou
   `IN_PROGRESS` brut à l'écran (règle design system + heuristique Nielsen n°2
   « correspondance avec le monde réel »).
4. **Le statut cible ≠ le statut administratif.** Une cible atteinte mais non
   validée affiche « Cible atteinte — à valider », jamais « Atteint ».
5. **Pas de graphique sans question.** Un graphique qui ne change aucune
   décision est supprimé.

---

## 2. Benchmarks et justifications

### 2.1 Perception graphique

| Référence | Apport | Décision |
|---|---|---|
| Cleveland & McGill (1984), *Graphical Perception*, JASA | Hiérarchie de lecture : position sur échelle commune > longueur > angle > aire > couleur. | Courbes pour l'évolution temporelle, barres pour les volumes comparables. Aucun camembert pour la progression. |
| Tufte (1983), *The Visual Display of Quantitative Information* | Ratio donnée/encre, « small multiples », suppression de la décoration. | Sparklines dans les cartes, pas d'ombres, pas de 3D, pas de dégradés décoratifs. |
| Few (2013), *Information Dashboard Design* | 5 à 9 indicateurs maximum, un écran = une décision, sparkline = tendance sans axe. | 6 KPI maximum sur la page progression, chacun avec une question. |

### 2.2 Charge d'entraînement

| Référence | Apport | Décision |
|---|---|---|
| NSCA / ACSM (position stands, programmation de la force) | Le volume d'entraînement se mesure par `séries × répétitions × charge externe` (volume load). | KPI « Volume déclaré » = Σ(répétitions totales × charge) sur les séances terminées, en kg, hors poids du corps. |
| Epley (1985) / Brzycki (1993) | Estimation du 1RM à partir d'une série sous-maximale. | Réservé P2, avec mention « estimation » et formule affichée. Jamais en P1. |
| Surcharge progressive (principe fondamental) | La progression se lit sur une tendance, pas sur une séance isolée. | Les courbes affichent au minimum 2 points, sinon état vide explicite. |

### 2.3 Objectifs et motivation

| Référence | Apport | Décision |
|---|---|---|
| Kivetz, Urminsky & Zheng (2006), *The Goal-Gradient Hypothesis* | L'effort augmente à mesure que la cible se rapproche, si la progression est visible. | Jauge de progression vers la cible, avec départ → actuel → cible. |
| Amabile & Kramer (2011), *The Progress Principle* | Le progrès perçu est le premier moteur d'engagement. | Mettre en avant les faits accomplis (séances, PR) avant les objectifs. |
| Locke & Latham (2002), théorie des objectifs | Un objectif doit être spécifique, mesurable, daté. | Baseline obligatoire, cible, échéance. Sinon « progression non calculable ». |

### 2.4 Produits de référence

| Produit | Pattern retenu | Ce qu'on ne copie pas |
|---|---|---|
| Hevy / Strong | Historique par exercice, badges « record personnel », volume hebdomadaire. | La surcharge de badges et la gamification agressive. |
| Strava | Records personnels datés, volume hebdomadaire, comparaison à soi-même. | Le classement social (hors périmètre). |
| Whoop / Oura | Tendance vs baseline personnelle, pas vs moyenne d'inconnus. | Les scores propriétaires opaques. |
| Apple Fitness | Anneaux avec objectif explicite et état vide actionnable. | Les anneaux sans données réelles. |

### 2.5 Accessibilité et UI

| Référence | Apport | Décision |
|---|---|---|
| WCAG 2.2 AA — 1.4.1 Usage of Color | La couleur ne porte jamais seule l'information. | Chaque badge a un libellé ; chaque courbe a une légende textuelle. |
| WCAG 2.2 AA — 1.4.11 Non-text Contrast | Contraste ≥ 3:1 pour les éléments graphiques. | Jetons du design system uniquement, pas de couleur en dur. |
| Nielsen (1994/2020), 10 heuristiques | Visibilité de l'état, prévention des erreurs, langage utilisateur. | Chargement explicite, erreurs compréhensibles, aucun statut brut. |
| NN/g — Empty States | Un état vide doit expliquer quoi faire ensuite. | Chaque KPI vide propose l'action qui le remplira. |

---

## 3. Modèle de données et sémantique

### 3.1 Deux pipelines, une seule vérité officielle

```
Membre : entrainements → entrainement_exercices (reps, charge déclarées)
                              │
                              │ séance COMPLETED
                              ▼
Coach  : performances (valeur officielle, code_metrique, unité, date)
                              │
                              ▼
Objectifs : cible + baseline + valeur actuelle → atteint / à valider
```

- `performances` reste la source **officielle** en P1.
- L'auto-saisie membre (P2) écrira dans `performances` avec
  `source = MEMBRE` et `statut_validation = EN_ATTENTE`; elle ne comptera
  dans les KPI officiels qu'après validation coach.
- Une performance officielle ne peut être enregistrée que sur une séance
  `COMPLETED` et une métrique prescrite (règle existante conservée).

### 3.2 Fenêtre temporelle d'un objectif

Pour un objectif `[debut, echeance]` :

- **baseline** = première performance de la métrique (et de l'exercice si
  renseigné) avec `enregistre_le >= debut`.
- **valeur actuelle** = dernière performance de la même fenêtre, plafonnée à
  `echeance` si elle existe.
- Si aucune performance dans la fenêtre → progression **non calculable**,
  affichage « Pas encore de mesure depuis le début de l'objectif ».
- Une performance antérieure à `debut` ne peut jamais servir de baseline.

### 3.3 Formules de progression

Soit `d` = baseline, `a` = valeur actuelle, `c` = cible.

| Direction | Formule | Garde-fou |
|---|---|---|
| `INCREASE` | `(a − d) / (c − d) × 100` | `c ≠ d` sinon non calculable |
| `DECREASE` | `(d − a) / (d − c) × 100` | `d ≠ c` sinon non calculable |
| `MAINTAIN` | `100 − |a − c| / |d − c| × 100` | si `d = c`, 100 seulement si `a = c` |
| `BINARY` | `100` si réalisé, `0` sinon | aucune si aucune mesure |

- Le pourcentage brut peut dépasser 100 ou être négatif : c'est une
  information honnête. La **jauge** est bornée à `[0, 100]` pour le rendu,
  mais le **texte** affiche la valeur réelle (ex. `112 %`).
- Arrondi : 1 décimale maximum, `HALF_UP`. Aucun arrondi sur la comparaison
  d'atteinte (comparaison exacte `BigDecimal`).
- Si baseline absente → `progressionPourcent = null`, jamais `0 %`.

---

## 4. KPI retenus (6 maximum)

Chaque KPI suit le même contrat : **question → formule → source → période →
état vide → rendu**.

### KPI 1 — Séances terminées

- **Question** : « Est-ce que je m'entraîne régulièrement ? »
- **Formule** : nombre de `entrainements` avec `statut = COMPLETED`.
- **Source** : `entrainements`.
- **Période** : 30 derniers jours, avec sparkline sur 12 semaines.
- **État vide** : « Aucune séance terminée sur les 30 derniers jours. »
- **Rendu** : `carte-stat` valeur + meta « sur 30 jours » + `MiniCourbe`
  12 points (1 point par semaine, 0 inclus). Pas de sparkline sous 2 points.

### KPI 2 — Volume déclaré

- **Question** : « Combien de travail ai-je réellement accumulé ? »
- **Formule** : Σ(`repetitions_effectuees` × `charge_effectuee`) sur les
  exercices des séances `COMPLETED`, sur la semaine calendaire en cours
  (lundi → aujourd'hui) ; les 8 semaines précédentes alimentent le graphique.
- **Source** : `entrainement_exercices` + `entrainements`.
- **Période** : semaine courante (lundi → aujourd'hui), barres sur 8 semaines.
- **Limite assumée** : ne compte que les exercices avec charge externe ;
  le poids du corps et les séries non détaillées sont exclus. Mention
  « hors poids du corps » sous le chiffre.
- **État vide** : « Aucune charge déclarée cette semaine. »
- **Rendu** : `BarChart` 8 semaines, barre de la semaine courante mise en
  avant, tooltip par barre. Pas de camembert.

### KPI 3 — Régularité

- **Question** : « Suis-je constant, ou est-ce un pic isolé ? »
- **Formule** : nombre de semaines avec ≥ 1 séance terminée ÷ 8.
- **Source** : `entrainements`.
- **Période** : 8 semaines glissantes.
- **État vide** : « Pas encore assez de recul (8 semaines). »
- **Rendu** : valeur `x/8` + texte « semaines actives », pas de score abstrait.

### KPI 4 — Records personnels

- **Question** : « Ai-je battu mon meilleur résultat ? »
- **Formule** : pour chaque couple (exercice, code_metrique), maximum des
  performances officielles, avec sa date.
- **Source** : `performances`.
- **Période** : depuis toujours, limité aux 8 meilleurs récents.
- **État vide** : « Aucun record tant qu'une performance n'est pas validée. »
- **Rendu** : liste compacte, `BadgeStatut("Record", SUCCES)` + date + valeur.
  Pas de graphique : un PR est un fait ponctuel, pas une série.

### KPI 5 — Progression vers l'objectif

- **Question** : « Suis-je en train d'atteindre ma cible ? »
- **Formule** : §3.3.
- **Source** : `objectifs` + `performances`.
- **Période** : `[debut, echeance]`.
- **État vide** : « Pas encore de mesure depuis le début de l'objectif. »
- **Rendu** : jauge + `départ → actuel → cible` + badge « À valider » si
  cible atteinte mais statut ≠ `ACHIEVED`. Jamais de jauge sans baseline.

### KPI 6 — Dernière mesure corporelle (P2)

- **Question** : « Mon poids / masse grasse évolue-t-il dans le bon sens ? »
- **Formule** : dernière mesure + variation depuis la première mesure de la
  période.
- **Source** : `mesures_corporelles` (à créer en P2).
- **Période** : 90 jours.
- **État vide** : « Ajoutez une mesure pour suivre votre composition. »
- **Rendu** : valeur + delta signé + courbe hebdomadaire.

> En P1, le KPI 6 n'est pas affiché. On ne simule pas une donnée absente.

---

## 5. Règles de rendu

### 5.1 Cartes

- `carte-stat` existante, 6 maximum, grille 3 × 2 sur desktop, 2 × 3 sur
  largeur moyenne, 1 colonne sur petit écran.
- Une carte porte : libellé, valeur, meta (période ou variation), icône.
- La variation n'est affichée que si la période précédente existe.

### 5.2 Graphiques

- `LineChart` : évolution temporelle (performance d'un exercice, poids).
- `BarChart` : volumes comparables par semaine.
- `PieChart` : interdit pour la progression.
- Axes : unités explicites, pas de `lowerBound` négatif, pas d'animation.
- Tooltip : `date — valeur unité`, jamais un identifiant technique.
- Légende visible seulement si ≥ 2 séries.

#### Courbe d'évolution d'un exercice (P1)

Ce n'est pas un KPI de plus : c'est la vue détaillée qui explique la
progression. Elle répond à « est-ce que je progresse sur cet exercice, et à
quel rythme ? ».

- **Source** : mesures officielles de `performances`, groupées par couple
  `(exercice, code_metrique)` — jamais charge et répétitions sur le même axe,
  leurs unités ne sont pas comparables (Hevy / Strong).
- **Minimum** : deux mesures. Une mesure isolée est un fait, pas une tendance.
- **Période** : toutes les mesures chargées ; au-delà de 24, seules les 24
  plus récentes sont tracées et l'écran le dit explicitement.
- **Axe X** : temps numérique (jours epoch), pas une catégorie par mesure :
  deux points séparés de deux mois ne doivent pas paraître aussi proches que
  deux points séparés d'une semaine.
- **Axe Y** : unité de la métrique, échelle depuis zéro — une charge n'est
  jamais négative et une origine tronquée exagérerait un écart minime.
- **Rendu** : `LineChart`, un seul couple affiché à la fois, sélecteur
  `exercice — métrique`, points symbolisés, infobulle `date — valeur unité`,
  légende masquée, animation désactivée, tokens `-gy-*` uniquement.
- **État vide** : « Deux mesures validées sur un même exercice sont
  nécessaires pour afficher une courbe. »

### 5.3 Couleurs et badges

- Jetons du design system uniquement (`-gy-*`), jamais de hex en Java.
- Badge toujours avec un mot : `À valider` (alerte), `Atteint` (succès),
  `En cours` (info), `En pause` (alerte).
- La couleur de la jauge suit l'état, mais le texte porte l'information.

### 5.4 États vides

Trois niveaux :

1. **Aucune donnée** : icône + phrase + action (« Démarrer une séance »).
2. **Données insuffisantes** : « 2 séances nécessaires pour afficher une
   tendance ».
3. **Erreur** : message compréhensible + action de rechargement, jamais une
   `RuntimeException` brute.

### 5.5 Performance

- Chargement : un seul passage par écran, requêtes batchées.
- `lireEntrainements` : 1 requête + 1 requête batch pour les exercices
  (fin du N+1).
- `LIMIT` explicites sur les historiques (200 séances, 500 performances).
- Aucune requête sur le thread JavaFX au-delà du chargement initial ;
  les rechargements lourds passent par `Task` (P2).

---

## 6. Permissions

| Action | Membre | Coach affecté | Admin |
|---|---|---|---|
| Lire ses performances | oui | oui (membre affecté) | oui |
| Saisir une performance officielle | non | oui | non |
| Proposer une auto-saisie | oui | — | — |
| Valider une auto-saisie | non | oui (coach affecté) | non |
| Créer / modifier un objectif | non | oui (propriétaire) | oui |
| Faire passer à `ACHIEVED` | non | oui, si cible atteinte | oui |

`MEASUREMENT_READ` et `REPORT_READ` restent réservées à la lecture.
`PERFORMANCE_CREATE` n'est jamais accordée au membre : sa mesure est une
proposition (`source = MEMBRE`, `statut_validation = EN_ATTENTE`), pas un fait
établi. `PERFORMANCE_VALIDATE` est réservée au coach : l'administrateur n'a
pas d'identité coach dans l'architecture actuelle et ne peut donc pas attester
une mesure. Le cycle est `EN_ATTENTE → VALIDE | REFUSEE` ; un refus exige un
motif, et seul `VALIDE` alimente KPI, courbes, records et objectifs.

---

## 7. Séquencement

### P0 — Fiabiliser la démo et corriger les mensonges

1. Seed de démonstration MB0001 : programme publié, 8 semaines de séances,
   performances, 4 objectifs (dont un atteint non validé).
2. Baseline d'objectif + filtre `objectifs.debut`.
3. Badge « Cible atteinte — à valider » + notification coach à la première
   atteinte.
4. Libellés français partout.
5. `charger()` attrape aussi `RuntimeException` avec message propre.
6. Timeline unifiée performances + séances, triée chronologiquement.

### P1 — Lire la progression

1. Migration des métriques (dictionnaire de codes + unités).
2. `ProgressionService` dédié (calculs testables, hors contrôleur).
3. Cartes KPI 1–5, courbes performance, barres volume, liste PR.
4. Objectif % + jauge + départ/actuel/cible.
5. Batch des requêtes + `Task` JavaFX pour les rechargements.

### P2 — Agir

1. Auto-saisie membre (`source = MEMBRE`, `statut_validation = EN_ATTENTE`,
   notification du coach affecté, file « à valider », décision traçable
   `VALIDE` / `REFUSEE` avec motif obligatoire au refus). Aucun passage
   automatique à `ACHIEVED`.
2. Mesures corporelles + KPI 6.
3. Vue coach : file « à valider », édition/suppression.
4. Suggestion de charge déterministe (double progression), sans IA.
5. Export CSV/PDF.

---

## 8. Critères d'acceptation

- [ ] Aucun statut brut (`COMPLETED`, `ACHIEVED`…) visible dans l'UI.
- [ ] Aucun pourcentage affiché sans baseline.
- [ ] Aucune jauge > 100 % visuellement, mais le texte réel est conservé.
- [ ] Un objectif neuf avec performances antérieures à `debut` n'est pas
      « atteint » à la création.
- [ ] Une cible atteinte non validée affiche « À valider » et notifie le coach
      une seule fois.
- [ ] La timeline est triée du plus récent au plus ancien, tous types mêlés.
- [ ] Le N+1 de `lireEntrainements` est supprimé.
- [ ] Un `RuntimeException` de chargement affiche une alerte propre, pas un
      écran vide.
- [ ] Une auto-saisie membre n'entre jamais dans un KPI, une courbe, un record
      ni un objectif avant validation du coach.
- [ ] Le refus d'une mesure exige un motif et laisse `coach_id` nul.
- [ ] `DesignSystemAuditTest` passe.
- [ ] `mvn test` passe.
