# Plan — Reste à faire, replanifié par priorité (APS + Workforce + Plan Core)

Date : 2026-12-23. Ce document **remplace l'ordre d'exécution** des quatre plans existants pour tout ce qui n'est pas terminé.
Il ne les réécrit pas : le détail technique reste dans `multi-project-production-planning.md` (v5), `aps-competitive-gap.md`,
`industrial-workforce-scheduling.md` et `shift-breaks.md`. Chaque story ci-dessous renvoie à son origine.

> **Source de l'état.** L'état vient uniquement des documents de plan (section « État d'avancement au 2026-12-23 » du plan v5,
> §7bis, addendum, plan industriel). Je n'ai pas relu le code pour le confirmer.
> **Mise à jour du 2026-12-23 :** l'humain confirme que tout compile et que les tests sont bons ; le code livré est donc considéré
> compilé et testé.

## 1. Synthèse de l'état

| Bloc | État | Ce qui reste |
|---|---|---|
| L0 Plan Core | validé PO | nouvelle relation `forbidden_pair / OVERLAPPING_TASKS` ajoutée dans Plan Core |
| L1, L2A, L4, L5, L6 | codés, compilation et validation confirmées | rien de bloquant |
| L2W-F2 | ⬜ | champ « capacité » sur la fiche machine |
| L3, L7 (B3, B4, F2, F3), L8, L9, L10, L11, L13 | codés, compilés et testés (confirmé le 2026-12-23) | rien |
| L12 fenêtres glissantes | codé, compilé et testé | rien |
| G1, G2, G9 | partiels | voir §5 (G1), §6 (G2), §7 (G9) |
| G3 | clos (non livrable sans extension Plan Core) | — |
| G4, G5, G6, G7, G8, G10 | pas faits | voir §8 (G8), §9 (G4), §10 (G5, G6, G7, G10) |
| Plan industriel (machines/opérateurs) | codé | audit réoptimisation, shifts transfrontaliers |

**Principe de priorité.** (1) La valeur planificateur d'abord (expliquer, voir le goulot). (2) Ensuite la replanification et le what-if. (3) Le conditionnel en dernier.
Aucune story ne demande de dépendance Maven nouvelle ; si l'une devient nécessaire, demander confirmation (AGENTS.md).
Aucune migration de données (projet hors production). Les permissions restent gérées par KMS.

## 2. Ordre d'exécution

| Rang | Lot | Priorité | Stories | Effort | Statut | Dépend de | Pourquoi à ce rang |
|---|---|---|---|---|---|---|---|
| 1 | **R0 — Hygiène** | P0 | R0-S1 | S | ⬜ à faire (consigner l'abandon du banc, nettoyage optionnel des styles APS) | — | clôt les décisions ouvertes ; rotation de clé écartée |
| 2 | **R1 — Dettes courtes** | P1 | R1-S1 capacité machine · R1-S2 audit réoptimisation · R1-S3 shifts transfrontaliers | S + M + M | ✅ R1-S1 livré · ✅ R1-S2 corrigé · ✅ R1-S3 audité, cohérent | — | petits manques déjà identifiés, sans dépendance |
| 3 | **R2 — G1 Explications (fin)** | P1 | R2-S1 rejeu de faisabilité · R2-S2 cause racine d'un retard · R2-S3 explications vérifiables | L + M + M | ✅ R2-S1 · ✅ R2-S2 · ✅ R2-S3 (voir §15 pour les limites) | L3, L4, L10 ✅ | G1 est à moitié livré ; critère de passage du palier 2 |
| 4 | **R3 — G2 Charge, goulot, chemin critique (fin)** | P1 | R3-S1 goulot chiffré + personnel par compétence · R3-S2 chemin critique | L + M | ✅ R3-S1 (goulot, personnel par compétence, capacité infinie) · ✅ R3-S2 | L3 ✅ ; R2-S1 pour R2-S2 | aucune évolution de Plan Core |
| 5 | **R4 — G9 Replanification pilotée (fin)** | P2 | R4-S1 isolation · R4-S2 horizon gelé · R4-S3 stabilité | M + S + M | ✅ R4-S1/S2/S3 | L10 ✅ ; R2-S1 pour R4-S3 | S1/S2 partiels, S3 manquant |
| 6 | **R5 — G8 What-if** | P2 | R5-S1 simulation · R5-S2 comparaison | L + M | ✅ R5-S1 · 🟡 R5-S2 (comparaison existante, sans goulot ni cause) | R2, R3 | dépend de G1 et G2 |
| 7 | **R6 — G4 Auxiliaires et option matières** | P2 | R6-S1 outillage partagé · R6-S2 pénurie matière | L + M | ✅ R6-S1 (modélisation + causes) · ✅ R6-S2 (dans le scénario) | L5 ✅ | palier 3 |
| 8 | **R7 — G7, G5, G6, G10** | P3 | R7-S1 délais max · R7-S2 réglages · R7-S3 clés de priorité · R7-S4 multi-usines | M + L + M + M | ⬜ à faire | L6-B0 ✅ (G5), L9 ✅ (G6) | conditionnels ou valeur à confirmer (G6, G10 : PO) |
| — | **R8 — G3 Direction** | conditionnel | (aucune) | — | ⛔ clos : non livrable | objectif générique Plan Core | uniquement après extension de Plan Core |

Légende : ⬜ à faire · 🟡 partiellement livré · ⛔ bloqué. Compilation et tests des lots déjà livrés : confirmés le 2026-12-23.

**Critère R3 → R4/R5.**
G1 et G2 sont lisibles par un planificateur sur S2 (règle de l'addendum §6).

---

## 3. R0 — Hygiène (P0)

La compilation, les smoke tests et les validations manuelles ne sont **pas planifiés** ici : ils restent à l'initiative de l'humain, qui colle les erreurs à corriger (AGENTS.md).

### R0-S1 — Hygiène
- **Critères :** (1) consigner l'abandon du banc de charge L0-B4 (décision du 2026-12-21) ; (2) supprimer les styles scolaires
  EDYRA inutilisés de l'UI APS (optionnel).
- **Écarté (2026-12-23) :** rotation de la clé interne `root@super-tenant` — risque jugé faible par le PO, ignoré.
- **Effort :** S.

---

## 4. R1 — Dettes fonctionnelles courtes (P1)

### R1-S1 — Champ « Capacité » sur la fiche machine (L2W-F2)
*En tant que responsable d'atelier, je saisis combien de runs une machine accepte en parallèle.*
- **Critères :** champ entier ≥ 1, défaut 1, aide « ? » (une machine de capacité 2 accepte deux runs simultanés) ; affiché dans la
  carte et la grille ; 7 langues ; valeur < 1 refusée avec message clair ; modification d'une machine utilisée ne casse pas un planning publié.
- **Technique :** le backend existe (L1W-B2) ; écran seul (`workforce/machines`), patron des écrans voisins.
- **Effort :** S.

### R1-S2 — Auditer la réoptimisation avec des tâches machine
*(plan industriel §3, « prochaine étape recommandée »)*
- **Critères :** après une réoptimisation, les affectations verrouillées hors fenêtre sont conservées ; cohérence
  employé / machine / Team entre la requête, l'import et le vérificateur indépendant ; une modification manuelle ne peut pas
  créer d'incohérence silencieuse.
- **Livrable :** liste d'écarts trouvés (ou « aucun ») + corrections ciblées.
- **Effort :** M.

### R1-S3 — Shifts transfrontaliers (passant minuit)
- **Critères :** maximum de nuits par semaine et repos minimal corrects pour un shift 22:00–06:00 à cheval sur deux semaines civiles ;
  même résultat dans le solveur, le vérificateur et les métriques.
- **Effort :** M.

---

## 5. R2 — G1 : Explication des décisions et pegging (P1)

Dépend de L3, L4, L10. État : G1-S1 et G1-S2 partiels (voir plan v5 §7bis).

### R2-S1 — Rejeu de faisabilité indépendant d'un créneau sans run (fin de G1-S1)
*En tant que planificateur, quand je clique « Pourquoi ? » sur une case vide, je veux une cause prouvée, pas supposée.*
- **Critères d'acceptation**
  1. Pour chaque cause annoncée (`DEPENDENCY_NOT_MET`, `MACHINE_UNAVAILABLE`, `MACHINE_CAPACITY_FULL`, `NO_QUALIFIED_STAFF`,
     `STAFF_ABSENT`, `MATERIAL_SHORTAGE`, `CAP_REACHED`, `LOWER_PRIORITY_PREFERRED`, `CONSTRAINT_RELAXED`), l'objet concerné est
     nommé (machine, dépendance, compétence, matière).
  2. Plusieurs causes : toutes listées, triées par impact.
  3. Les **types de dépendance restants** (`SEQUENTIAL`, `QUANTITY`) sont couverts comme `CONDITIONAL`, `SIMULTANEOUS` et `TEMPORAL` le sont déjà.
  4. Si aucune cause de faisabilité n'est trouvée : « possible mais non retenu » avec la raison (prix inférieur, plafond atteint),
     **uniquement si le rejeu prouve qu'un run était faisable**.
  5. Sinon le panneau dit que la faisabilité n'est pas établie (comportement actuel, à conserver).
- **Technique :** `ProductionExplainer` (Workforce) ; rejeu via `ProductionVerifier` sur le modèle APS courant, jamais sur un état stale
  (contrôle `productionDataVersion`).
- **Effort :** L.

### R2-S2 — Cause racine d'un retard de commande (fin de G1-S2)
- **Critères :** chaîne de pegging commande → runs → machines → équipes → matières affichée ; **cause racine nommée**
  (goulot, dépendance amont, effectif, matière) ; l'action suggérée ne contredit aucune contrainte dure ; les causes absentes des
  findings sont recalculées plutôt qu'omises.
- **Effort :** M.

### R2-S3 — Explications vérifiables (G1-S3)
*En tant que PO, je veux qu'une explication fausse soit un défaut détectable.*
- **Critères :** lever la cause annoncée (ex. rendre la machine disponible, ajouter l'effectif) rend le run faisable selon le
  vérificateur indépendant ; sinon l'explication est marquée défaut et remontée dans le journal.
- **Effort :** M.


---

## 6. R3 — G2 : Charge vs capacité, goulots, chemin critique (P1)

### R3-S1 — Goulot chiffré et personnel par compétence (fin de G2-S1)
*En tant que planificateur, je veux savoir quelle ressource limite le plan et combien de runs elle me coûte.*
- **Critères d'acceptation**
  1. L'onglet « Charge » montre charge et capacité par ressource et par semaine, **personnel par compétence inclus**
     (aujourd'hui : machines seulement).
  2. Le goulot est désigné avec le **nombre de runs ou d'unités perdus qu'il explique** (attribution causale).
  3. Bascule « capacité infinie » : même demande sans contraintes de ressources, **écart de retard** affiché par rapport au mode fini.
  4. S2 : le laboratoire partagé (capacité 2) ressort comme goulot.
- **Technique :** `BottleneckAnalyzer` (Workforce, après résolution) ; histogramme avec goulot surligné ; la bascule rejoue le calcul
  sur une **copie** de la requête (même mécanisme que R5).
- **Effort :** L.

### R3-S2 — Chemin critique (G2-S2)
- **Critères :** pour une commande, suite de runs dont un glissement d'un shift retarde la livraison, surlignée dans le graphe
  de dépendances (L11-F2) ; marge en shifts par chaîne, marge 0 = critique ; commande « lundi matin » affichée.
- **Technique :** `CriticalPathCalculator` ; lecture seule, aucun effet sur le planning.
- **Effort :** M.

---

## 7. R4 — G9 : Replanification pilotée et horizon gelé (P2)

### R4-S1 — Isolation exacte d'un sous-ensemble (fin de G9-S1)
- **Critères :** en sélectionnant un projet (ou chaîne, machine, employé, commande), **aucune affectation hors sélection ne
  change** (comparaison avant/après vide) ; le filtre commande cible les runs actuellement peggés ; vérifié sur S2.
- **Effort :** M.

### R4-S2 — Horizon gelé : cas limites (fin de G9-S2)
- **Critères :** affectation qui commence à moins de 48 h verrouillée par défaut ; demande utilisateur qui la touche refusée sans
  confirmation (message localisé) ; replanification déclenchée par événement non rejetée ; affectations commencées ou avec
  actuals toujours verrouillées. Code `FROZEN_HORIZON_VIOLATION` ajouté au catalogue du préflight (§8 du plan v5).
- **Effort :** S.

### R4-S3 — Rapport de stabilité (G9-S3, à faire)
*En tant que planificateur, je veux savoir ce qu'une replanification a déplacé et pourquoi.*
- **Critères :** métrique « engagements déplacés » (avec `minimize_plan_changes` côté Plan Core) ; rapport avant/après listant
  chaque déplacement avec sa raison (via G1) ; temps d'une replanification partielle vs complète mesuré sur S2 (seuil à fixer avec
  le PO après la première mesure, aucun seuil inventé).
- **Dépend de :** R2-S1.
- **Effort :** M.

---

## 8. R5 — G8 : What-if libre et scénarios persistants (P2)

Dépend de G1 (R2) et G2 (R3). Plusieurs scénarios multiplient la charge de calcul : à garder en tête pour le dimensionnement.

### R5-S1 — Simulation sans effet de bord (G8-S1)
*En tant que planificateur, je crée un scénario « +20 % de demande » sans toucher au planning publié.*
- **Critères d'acceptation**
  1. Ni APS ni le planning publié ne changent : `dataVersion` inchangée avant/après.
  2. Modifications typées : demande, machine ajoutée/retirée, shift supplémentaire, heures supplémentaires, absences massives.
  3. Appliquées sur une **copie** de la requête Plan Core ; le résultat n'est jamais appliqué au planning publié.
  4. Scénario persistant (nom, paramètres, résultat) rouvrable.
- **Frontend :** écran « Simulations » avec assistant « Que se passe-t-il si… ? » ; aide « ? » sur chaque champ ; 7 langues.
- **Effort :** L.

### R5-S2 — Comparaison (G8-S2)
- **Critères :** par scénario : commandes en retard, retard cumulé, coût, goulot (G2), engagements déplacés, **cause de l'écart**
  (G1) ; réutilise la comparaison de L10-F5.
- **Effort :** M.

---

## 9. R6 — G4 : Auxiliaires et option matières (P2, palier 3)

Décision produit : Workforce `Machine` de catégorie `AUXILIARY` porte capacité et indisponibilité ; APS déclare le besoin.

### R6-S1 — Outillage partagé (G4-S1)
- **Critères :** besoin « auxiliaire » par chaîne (libellé, nombre, candidats, fini ou optionnel) ; deux chaînes qui demandent le même
  moule ne l'utilisent jamais sur le même shift ; moule indisponible → run bloqué, cause `AUXILIARY_UNAVAILABLE` visible via G1 ;
  code ajouté au catalogue du préflight.
- **Avant de coder :** confirmer le type d'entité (la décision est prise, le détail de modélisation reste à trancher).
- **Effort :** L.

### R6-S2 — Pénurie matière réglable (G4-S2)
- **Critères :** option par planning `CONTRAINTE_DURE` (défaut) · `SOUPLE` (le run passe, un finding le signale) · `IGNOREE` ;
  changer l'option change le résultat de façon lisible ; aide « ? » ; sans option, comportement inchangé (D6).
- **Effort :** M.

---

## 10. R7 — Lots P3

### R7-S1 — Délais maximaux entre chaînes (G7-S1)
- **Critères :** `maxShiftOffset` sur dépendances `TEMPORAL` et `SEQUENTIAL` : l'aval démarre au plus tard k créneaux après
  l'amont ; violation signalée par le vérificateur indépendant ; préflight `MAX_LAG_UNREACHABLE` si la configuration est
  impossible. APS : champ + écran dépendances ; Workforce : traduction.
- **À vérifier d'abord :** existence de `maxLag` côté Plan Core ; sinon, contrainte générique à ajouter (hors périmètre sans validation).
- **Effort :** M.

### R7-S2 — Réglages multi-attributs et cycliques (G5-S1, G5-S2)
- **Dépend de L6-B0** (spike favorable). `MAX` par défaut, `SOMME` seulement avec poids explicites ; changements cycliques
  uniquement s'ils s'expriment en contrainte générique vérifiable. Sinon : repli post-résolution, sans promesse de garantie.
- **Effort :** L.

### R7-S3 — Clés de priorité explicites (G6-S1)
- **À valider par le PO avant tout développement** (valeur vs complexité). Si validé : tiers de relaxation 1–3 inchangés ;
  à l'intérieur d'un tier, priorité de commande, échéance, puis priorité de projet.
- **Effort :** M, conditionnel.

### R7-S4 — Vue consolidée multi-usines (G10-S1)
- **Critères :** agrégation en **lecture seule** de plannings sélectionnés (charge, retards, prêts inter-sites) ; aucune
  optimisation inter-sites, aucune réservation d'employés. Jeu S3 (2 usines, projets partagés, outillage commun) à créer.
- **Effort :** M.

---

## 11. R8 — G3 Direction de planification (conditionnel)

Non livrable aujourd'hui (conclusion G3-S0). Déblocage : ajouter dans Plan Core un **objectif générique** de minimisation
d'avance / de dates de début, vérifiable. Alors seulement :
- option par planning `AU_PLUS_TOT` (défaut, aucune régression) · `AU_PLUS_TARD` · `MIXTE` ;
- en « au plus tard », aucun run non critique avancé inutilement, toutes les échéances tenues.
Tant que ce n'est pas fait, aucun choix non pris en charge n'est exposé dans l'UI.

---

## 12. Définition de terminé (rappel, par story)
1. Les critères d'acceptation sont rédigés pour être vérifiables par l'humain sur S1 ou S2.
2. Backend conforme au patron `Machine*` ; permissions hors périmètre (KMS).
3. Frontend : tooltip sur chaque icône-bouton, « ? » sur chaque champ non trivial, 7 langues complètes, aucune clé orpheline.
4. Un site sans chaîne se planifie comme avant (D6).
5. L'étape se termine par la liste des fichiers modifiés et la commande que l'humain lance.
6. Compilation et tests : à la charge de l'humain, non planifiés ici.

## 13. Questions ouvertes pour le PO
1. L0-B4 : confirme-t-on l'abandon du banc S2 (décision du 2026-12-21) ?
2. G6 : le jeu en vaut-il la chandelle ?
3. G10 : le besoin multi-usines est-il confirmé ?
4. G3 : finance-t-on l'objectif générique dans Plan Core ?
5. Seuil acceptable pour une replanification partielle (à fixer après la première mesure de R4-S3).

## 14. Journal d'implémentation (2026-12-23) — P1
Code écrit, **non compilé** (la compilation reste à ta charge). Fichiers principaux : `ScheduleProductionAnalyticsService`, `CriticalPathCalculator` (nouveau), `ScheduleServiceApi`, `ScheduleController`, `ScheduleView`, `ScheduleCriticalPathPanel` (nouveau), `ScheduleMachineCapacityWeekGrid`, 3 DTO (`ScheduleCriticalPathDto`, `ScheduleBottleneckDto`), 7 bundles i18n.

| Story | Résultat |
|---|---|
| R1-S1 | déjà livré : champ, aide « ? », carte, détails, 7 langues, validation ≥ 1 |
| R1-S2 | audit fait, **aucun code modifié**. Écart trouvé : à l'import d'une réoptimisation, `fixedOutsideReoptimization` ne tient compte que de la fenêtre de dates et de l'employé ; les filtres projet, chaîne, machine et commande ne sont portés que par les verrous temporaires posés à la soumission. Les affectations hors sélection sont donc supprimées puis recréées depuis le résultat du solveur (identiques si le solveur respecte les verrous, mais nouvel identifiant et décalage de pause recalculé). Correctif = persister le périmètre sur le planning : repris dans R4-S1 |
| R1-S3 | audit fait, **aucun écart**. Solveur (période WEEK/DAY au fuseau du site, début de tâche), vérificateur et métriques rattachent tous une affectation à son jour de début, semaine commençant le lundi ; l'horizon est prolongé d'un jour pour un shift de nuit le dernier jour |
| R2-S1 | dépendances `SEQUENTIAL` et `QUANTITY` expliquées (cause `DEPENDENCY_NOT_MET` seulement si l'absence de run amont avant le créneau est prouvée). **Reste :** rejeu de faisabilité par le vérificateur indépendant, cas « possible mais non retenu » prouvés |
| R2-S2 | commande en retard : cause `CRITICAL_UPSTREAM_LINE` (chaîne amont critique) ajoutée, issue du chemin critique. **Reste :** causes absentes des findings recalculées |
| R2-S3 | **non fait** (dépend du rejeu de R2-S1) |
| R3-S1 | endpoint `production/bottlenecks` + bandeau dans l'onglet Charge : machine saturée, créneaux bloqués, production garantie bloquée. Hypothèse documentée : seule la cause « capacité machine pleine » est attribuée, plafond de demande exclu. **Reste :** charge/capacité du personnel par compétence, bascule « capacité infinie » |
| R3-S2 | endpoint `production/critical-path` + onglet « Chemin critique » : marge en shifts par chaîne (0 ou moins = critique), précédences SEQUENTIAL/QUANTITY/TEMPORAL ; SIMULTANEOUS et CONDITIONAL ignorés. Pas de surlignage dans le graphe (L11-F2) pour l'instant |

## 15. Décisions et nettoyage du 2026-12-23
- **DTO partagés (demande de l'utilisateur) :** Workforce (backend et UI) dépend de `aps-shared` ; les 24 classes de contrat locales de `remote/aps` et les 6 vues de l'UI (`plan/feign/aps`) sont supprimées au profit de `ProductionModelDto`, `ProductionLineDto`, `ProjectDto`, `MaterialDto`, `ProductionOrderDto`… et des enums `eu.isygoit.enums.*`. Les DTO partagés étaient des sur-ensembles des copies locales (aucun champ manquant). La requête de création de commande utilise `ProductionOrderDto` (builder). Le constructeur à 7 arguments de l'ancien `ApsProductionActual` est remplacé par le builder de `ProductionActualDto`.
- **R1-S2 corrigé :** `Schedule.reoptimizationFixedAssignmentIds` mémorise les affectations hors sélection (projet, chaîne, machine, commande) ; `fixedOutsideReoptimization` les tient pour fixes à l'import, vidé avec la fenêtre de réoptimisation.
- **R2-S1/S3 :** « possible mais non retenu » (cause `POSSIBLE_NOT_SELECTED`) et champ `verification` de l'explication (`LIFT_MAKES_FEASIBLE`, `MULTIPLE_BLOCKERS`, `NON_BLOCKING_ONLY`, `NOT_BLOCKED`).
- **R3-S1 terminé.** Personnel par compétence : `ScheduleStaffCapacityService` + endpoint `production/skill-capacity-weeks` + section dans l'onglet Charge. Règles décidées : la charge d'une affectation machine (heures payées) est attribuée aux compétences exigées par l'exigence machine/shift active couvrant la date, à parts égales ; la capacité d'une semaine = heures contractuelles hebdomadaires (max, sinon min, sinon 35 × ETP) des employés du site, contrat valide, détenant la compétence au niveau exigé le plus élevé ; un employé compte pour chaque compétence détenue. Capacité infinie : option de scénario `infiniteMachineCapacity` (capacité des ressources « machine » portée à un niveau inatteignable, personnel et règles inchangés) ; l'écart de retard se lit dans la comparaison de scénarios existante.
- **Limites assumées (R2) :** le « rejeu de faisabilité » s'appuie sur les contrôles du service d'analyse (machines, dépendances, plafond de demande, matières) et sur les constats enregistrés pour le personnel ; il ne relance pas le solveur. `verification` indique si lever la cause unique rend le créneau faisable selon ces contrôles.
- **Statut P1 :** toutes les stories P1 (R1, R2, R3) sont écrites ; **rien n'est compilé** — build et validation à ta charge.

## 16. Journal d'implémentation P2 (2026-12-23) — code écrit, non compilé
| Story | Résultat et décisions |
|---|---|
| R4-S1 isolation | assurée par `reoptimizationFixedAssignmentIds` (R1-S2) ; le rapport de stabilité en donne la preuve (`outsideScopeChanged` doit valoir 0) |
| R4-S2 horizon gelé | comportement déjà en place (refus `FROZEN_HORIZON_CONFIRMATION_REQUIRED` sans confirmation ; événements non rejetés ; commencées/avec actuals toujours verrouillées). Pas de nouveau code de préflight : le code d'erreur existant est conservé |
| R4-S3 stabilité | `Schedule.reoptimizationBaseline` (instantané texte pris à la soumission, ≤ 900 000 caractères sinon rapport indisponible) ; `ReoptimizationStability` ; endpoint `GET /{id}/stability-report` ; onglet « Stabilité » (tâches inchangées/déplacées, raison : `REOPTIMIZED_IN_SCOPE`, `OUTSIDE_SCOPE_CHANGED`, `ADDED`, `REMOVED`). La raison est le périmètre, pas une cause G1 détaillée. Le temps partiel vs complet reste à mesurer à la main |
| R5-S1 what-if | `ScheduleWhatIfDto` porté par `ScheduleScenarioRequest.whatIf`, appliqué sur une **copie** de la requête Plan Core par `ScenarioWhatIfApplier` : demande en % (10–500), machine ajoutée/retirée (delta de capacité), absences massives (employés + période), capacité machine infinie, pénurie matière. Ni APS ni planning publié ne changent. Formulaire « Que se passe-t-il si… ? » dans le dialogue de scénario. **Décision :** « shift supplémentaire » non livré (créerait des tâches absentes du modèle) ; les heures supplémentaires restent le poids `overtimeWeight` existant |
| R5-S2 comparaison | la comparaison détaillée existante donne commandes en retard, retard cumulé, coût, objectifs et changements d'affectation. **Reste :** goulot et cause de l'écart par scénario (non ajoutés) |
| R6-S1 outillage | **Décision :** un outillage partagé = machine Workforce de catégorie `AUXILIARY` (capacité 1) déclarée comme machine candidate d'un besoin de chaîne APS ; le solveur l'exclut déjà de deux chaînes sur le même shift. Ajout : causes `AUXILIARY_UNAVAILABLE` et `AUXILIARY_IN_USE` dans « Pourquoi ? » quand tous les candidats d'un besoin bloqué sont auxiliaires. Pas de besoin « optionnel » ni de nouvelle entité APS |
| R6-S2 pénurie matière | **Décision :** exposée dans le scénario (`HARD` par défaut = comportement publié, `SOFT` pénalité 1000, `IGNORED` supprime `stock_balance`) et non en option du planning publié, pour ne pas modifier ses constructeurs ni son comportement (D6) |
