# Addendum — Analyse d'écarts APS concurrents (Ortems, Opcenter, Asprova) et lots complémentaires

> **Version 1 — 2026-12-21.** Complète `multi-project-production-planning.md` (v5, lots L0–L13) sans le remplacer. Aucun code n'est modifié par ce document. Les lots ajoutés s'appellent **G1 à G9** pour ne pas entrer en collision avec L0–L13.
> Règle d'honnêteté : ce qui n'est pas documenté publiquement est écrit **« non documenté »**. Une amélioration proposée sur un point non documenté est une **amélioration**, pas une reproduction.

## 1. Fiabilité des sources

| Produit | Sources obtenues | Limite |
|---|---|---|
| DELMIA Ortems | pages 3DS, revendeur GoEngineer, article tiers (Habr, russe, date inconnue) | pas de documentation technique publique ; chiffres commerciaux non vérifiés |
| Siemens Opcenter APS (ex-Preactor) | pages Siemens, guide Preactor 17.01 (ancien), consultants | manuel Opcenter actuel derrière authentification ; extraits paraphrasés, non cités |
| Asprova APS | pages officielles, e-learning « old version », notes de version 17.8/17.9 | aide en ligne derrière login ; e-learning possiblement daté |

**Conséquence** : la comparaison porte sur le **comportement fonctionnel**, jamais sur les algorithmes internes (inconnus). Pour lever les « non documenté », il faudrait un accès licencié aux manuels (action humaine, hors périmètre).

## 2. Capacités observées (synthèse)

| Capacité | Ortems | Opcenter APS | Asprova |
|---|---|---|---|
| Capacité finie | oui (« finite-capacity, constraint-based ») | oui, bascule finie/infinie | oui |
| Avant / arrière | non documenté | avant, arrière, bidirectionnel, ordre par ordre | paramètre « Assignment direction » ; squeezing (17.9) ; goulot figé, amont en arrière, aval en avant |
| Priorité / dispatch | « 70 critères d'enchaînement » (tiers) ; règles non documentées | classement/pondération des ordres ; règles exactes non documentées | « dispatching rules » en clés ordonnées (priorité ↓, échéance ↑ par défaut), modifiables |
| Ressources alternatives | OU entre ressources aptes ; équilibrage de charge | primaire → secondaires (anciennes versions) | « resource evaluation » pondérée (11 critères : lissage, réglage, retard…) |
| Multi-ressources | machine + outil + opérateur (détail non documenté) | secondaires finies/infinies, groupes = équipes de compétences (source ancienne) | machines, opérateurs, outils au Gantt ; co-allocation non documentée |
| Compétences | qualifications et minimum d'opérateurs (source tierce) | via groupes de secondaires (ancien) | matrice de compétences |
| Réglage dépendant de la séquence | 4 modes : fixe, matrices par paramètres (agrégation max/somme, pondérés), cycliques forcés, cuves ; regroupement automatique | selon attributs de l'opération ; matrice non mentionnée | dynamic setups, réglage externe, post-setup ; matrice non détaillée |
| Matières | planner synchronisé sur BOM multi-niveaux | Material Explorer : courbe de stock, pénurie gardée en contrainte ou ignorée | pegging vente/fab/achat ; péremption ; matière finie non documentée |
| Goulots / chemin critique | vues de charge par ressource ; chemin critique non documenté | alertes demande > capacité ; goulot non documenté | graphe de charge ; chemin critique non documenté |
| What-if | simulations interactives (ressources, sous-traitants, demande) | plusieurs scénarios, import d'un changement de demande | non documenté (outil de comparaison de résultats 17.8) |
| Replanification | « rapide » (marketing) ; partielle non documentée | glisser les points sur les graphes ; automatique non documentée | **paramètres d'ordonnancement** : filtre d'opérations puis ré-affectation d'un sous-ensemble ; passes composées |
| Explication d'une décision | non documenté (IA « causes racines » = marketing) | non documenté | non documenté (pegging + Gantt par commande) |

**Constat clé** : aucun des trois ne documente publiquement l'**explication des décisions**. C'est le meilleur terrain pour dépasser les références.

## 3. Cartographie : capacité concurrente → Workforce / APS (v5) → écart

Légende : ✅ couvert par le plan v5 · 🟡 partiel · ⬜ absent.

| Capacité | Couverture v5 | Écart / lot |
|---|---|---|
| Capacité finie multi-ressources, alternatives, compétences | ✅ CP-SAT, runs + opérateurs (`same_presence`), D9 | — |
| Dépendances entre opérations | ✅ 5 types (L1A-B3) | délai **maximal** (séchage, péremption) ⬜ → G7 |
| Cibles, commandes, échéances | ✅ `cumulative_target` (L4) | — |
| Priorités / stratégies | 🟡 L9 : 9 poids, tiers fixes ; 3 poids sans effet | clés de priorité explicites → G6 |
| Réglage dépendant de la séquence | 🟡 L6 : matrice classe × classe, **spike** avec repli post-résolution | multi-attributs, cyclique, regroupement → G5 |
| Matières | ⬜ L5 prévu (`stock_balance`) | pénurie « contrainte / ignorée » → amendement L5 (G4) |
| Ressources auxiliaires (outillage, moules) | 🟡 L6-B3 : capacité > 1 seulement | besoins d'outillage par chaîne → G4 |
| Goulots | 🟡 L6-B4 : alerte > 90 % sur machines ; G2 affiche aussi la charge/capacité machine hebdomadaire | goulots personnel/compétences, causalité des pertes, chemin critique, marge → G2 |
| Charge vs capacité (rough-cut) | 🟡 charge/capacité machine hebdomadaire partielle | personnel par compétence et comparaison capacité finie/infinie → G2 |
| Direction avant/arrière | ⬜ (le solveur choisit, sans notion de direction) | → G3 |
| What-if | 🟡 L10-B4 : scénarios par profil, déclenchés par un événement | what-if libre persistant → G8 |
| Replanification partielle | 🟡 L10 : déclenchée par événement, sélection par fenêtre/projet/chaîne/machine/employé/commande ; gel G9 de 48 h par défaut ; demande utilisateur couvrant l'horizon gelé refusée sans confirmation (les événements gardent le gel sans rejet) | métrique « engagements déplacés » et rapport avant/après → G9 |
| Explication des décisions | 🟡 findings, `RUN_WAITING_MATERIAL` ; panneau « Pourquoi ? » pour les créneaux libres avec causes machine, matière, personnel, plafond atteint et dépendances conditionnelles, simultanées et temporaires sans run amont ; retard de commande avec `LOWER_PRIORITY_PREFERRED` si une commande moins prioritaire, mais plus urgente, reçoit une allocation avant elle | rejeu de faisabilité, causes de non-sélection vérifiées et dépendances restantes → G1 |
| Pegging commande → run → matière | 🟡 `ScheduleOrderAllocation` (commande ↔ run) | chaîne complète → G1 |
| Gantt / charge | ✅ L11 (non écrit) | — |
| Multi-usines | 🟡 un planning = un site | vue consolidée multi-sites → G10 (P3) |

## 4. Principes de conception (contraintes du mandat)

1. **Pas de moteur concurrent** : tout ce qui est généraliste va dans Plan Core comme contrainte/objectif **générique** (sans champ Workforce) ; tout ce qui est interprétation industrielle (explication, chemin critique, charge) est calculé **dans Workforce après résolution**, à partir du résultat et des violations déjà renvoyées.
2. **Une donnée = un propriétaire** (D12) : APS garde les données de production, Workforce les résultats.
3. **Hard / soft / objectif / priorité métier** distingués partout (§3.7 du plan v5, inchangé) ; tout nouveau paramètre déclare sa classe.
4. **Compatibilité** (D6) : sans option activée, comportement identique à aujourd'hui.
5. Pas de dépendance Maven nouvelle sans confirmation (AGENTS.md). Aucune migration (projet hors production).

## 5. Lots complémentaires

Priorités : **P1** valeur forte et faisable sur l'existant ; **P2** valeur forte, travail moyen ; **P3** conditionnel ou après paliers 2–3.

### G1 — Explication des décisions et pegging (P1) — *amélioration, non documentée chez les 3*
Dépend de L3, L4, L10.
- **Comportement requis** : pour un run, une commande, une chaîne ou un employé, répondre à « pourquoi ce résultat ? » avec des **causes typées** et classées : `DEPENDENCY_NOT_MET`, `MACHINE_UNAVAILABLE`, `MACHINE_CAPACITY_FULL`, `NO_QUALIFIED_STAFF`, `STAFF_ABSENT`, `MATERIAL_SHORTAGE` (L5), `CAP_REACHED`, `LOWER_PRIORITY_PREFERRED`, `CONSTRAINT_RELAXED`.
- **Backend (Workforce)** : `ProductionExplainer` (nouvelle classe) ; lit le résultat Plan Core (relaxations, violations), le modèle APS et les affectations ; pour un run **absent**, rejoue des tests de faisabilité unitaires (dépendances, indisponibilités, effectif éligible ce shift) ; pour une commande en retard, liste la **chaîne de pegging** commande → runs → machines → équipes → matières. Endpoints de lecture `…/explain/run|order|line`.
- **Frontend** : bouton « Pourquoi ? » sur les cases vides du Gantt, sur les commandes en retard et sur les findings ; panneau latéral : verdict, causes triées par impact, action suggérée (ex. « ajouter un opérateur qualifié niveau 3 au shift X »).
- **Limite assumée** : l'explication est **déterministe et vérifiable** (tests de faisabilité), pas une interprétation du solveur ; si plusieurs causes coexistent, toutes sont listées.
- *Livrable* : sur S2, chaque commande en retard et chaque créneau sans run a au moins une cause typée.

### G2 — Charge vs capacité, goulots, chemin critique (P1) — *Ortems/Opcenter : charge ; chemin critique : non documenté*
Dépend de L3 ; complète L11.
- **Backend** : `BottleneckAnalyzer` + `CriticalPathCalculator` (Workforce, calcul post-résolution). (a) charge/capacité par ressource et par semaine, **y compris personnel par compétence** (au-delà des machines) ; (b) goulot = ressource dont la saturation explique le plus de retard ou de runs perdus ; (c) **chemin critique** = plus long chemin de runs liés par dépendances jusqu'à l'échéance d'une commande, avec marge (en shifts) par chaîne ; (d) mode « capacité infinie » : même demande sans contraintes de ressource, pour montrer l'écart (équivalent de la bascule finie/infinie d'Opcenter).
- **Frontend** : onglet « Charge » (histogramme charge/capacité, goulot surligné), surbrillance du chemin critique dans le graphe de dépendances (L11-F2), colonne « marge » dans la liste des chaînes.
- *Livrable* : S2 : le laboratoire partagé (capacité 2) ressort comme goulot ; le chemin critique de la commande « lundi matin » est affiché.

### G3 — Direction de planification : avant / au plus tard / mixte (P2) — *Asprova, Opcenter documentés*
Dépend de L3. **Spike obligatoire G3-B0.**
- **Contexte** : le plan v5 laisse le solveur placer les runs sans notion de direction. Plan Core n'a **pas** d'objectif « minimiser l'avance » dans la liste vérifiée (§2.1 du plan v5).
- **G3-B0 (spike)** : vérifier si un objectif générique d'avance (`minimize_earliness` ou équivalent) est réalisable dans Plan Core, ou si un **second passage** (déplacer les runs non critiques vers la fin de leur marge, sans toucher à la faisabilité du personnel) suffit. Décision consignée avant G3-B1.
- **G3-B1** : option par planning `direction` ∈ {AU_PLUS_TOT (défaut = comportement actuel), AU_PLUS_TARD, MIXTE : goulot au plus tôt, amont en arrière, aval en avant (Asprova)}.
- **Frontend** : liste déroulante « Direction » avec « ? » (cas d'usage : réduire les en-cours et la consommation anticipée de matières).
- *Livrable* : même jeu, deux directions → écart d'en-cours mesuré, échéances toujours tenues.

### G4 — Ressources auxiliaires et amendement matières (P2)
Dépend de L3 ; amende L5/L6-B3.
- **Outillage / moules / ressources secondaires** : besoin « auxiliaire » par chaîne (libellé, nombre, ressources candidates, finie ou **optionnelle**, comme Ortems : « contraintes optionnelles selon le choix du planificateur »). Traduction : rôle de ressource supplémentaire du run (Plan Core multi-ressources existant). Propriétaire : APS (besoin) ; capacité/indisponibilité : Workforce (`Machine` de type outillage ou entité dédiée à trancher).
- **Pénurie matière** (amendement L5) : option par planning `matières` ∈ {CONTRAINTE_DURE, SOUPLE (le run passe mais finding), IGNORÉE} — équivalent du choix « garder ou ignorer » de l'explorateur de matières d'Opcenter.
- *Livrable* : un moule partagé entre deux chaînes n'est jamais utilisé simultanément ; basculer l'option matières change le résultat de façon lisible.

### G5 — Réglages avancés (P3) — *Ortems 4 modes, Asprova dynamic setups*
Dépend de **L6-B0** (si le spike échoue, G5 se limite au repli post-résolution).
- Matrice multi-attributs : un réglage = f(attributs produit) avec agrégation **max** ou **somme** pondérée (mode Ortems), en plus de la matrice classe × classe de L6.
- **Changements cycliques forcés** (nettoyage tous les N runs ou toutes les X heures), exprimés comme contrainte générique (`max_tasks_per_period`/cumul existants à vérifier) plutôt que comme nouvelle logique de solveur.
- Regroupement par classe : objectif `minimize_setup` (existant) ; **campagnes** : déjà proches de la dépendance `SEQUENTIAL`.
- Hors périmètre : vidange/remplissage de cuves (industrie de process, non justifié ici).

### G6 — Clés de priorité explicites (P3) — *Asprova : dispatching rules*
- Remplacer l'opacité des 3 poids sans effet (L9-B2) par des **clés de priorité ordonnées** (priorité de commande, échéance, priorité de projet, client) qui alimentent le **prix** des runs et l'ordre de relaxation, sans modifier les tiers 1–3 fixes. Ne reproduit **pas** un dispatch heuristique séquentiel : le moteur reste global (CP-SAT), les clés ne servent que d'arbitrage.
- Dépend de L9. À décider avec le PO : valeur réelle vs. complexité (Asprova en a besoin car heuristique ; ici l'optimisation globale le rend moins utile).

### G7 — Délais maximaux entre chaînes (P3) — *Asprova : contraintes de temps entre processus*
- Ajouter `maxShiftOffset` aux dépendances `TEMPORAL`/`SEQUENTIAL` (séchage, durée de vie matière) : B doit démarrer **au plus tard** k créneaux après A. Traduction : `precedence` avec `maxLag` (à vérifier dans Plan Core) ; sinon contrainte générique à ajouter.
- Propriétaire : APS (champ + écran dépendances) ; Workforce : traduction + préflight.

### G8 — What-if libre et scénarios persistants (P2) — *Opcenter documenté ; Asprova/Ortems : partiel*
Dépend de L10-B4.
- **Scénario nommé** = copie de travail d'un planning avec **modifications hypothétiques** : demande (+X % ou nouvelle commande), machine ajoutée/retirée, shift supplémentaire, heures supplémentaires autorisées, absence massive. Jamais publié ; comparable à la référence et aux autres (réutilise la comparaison L10-F5).
- **Backend** : `WhatIfScenario` (Workforce) = planning source + liste de modifications typées ; application sur une **copie** de la requête Plan Core, jamais sur APS (pas de pollution des données de production).
- **Frontend** : écran « Simulations » ; assistant « Que se passe-t-il si… ? » ; tableau comparatif étendu avec la **cause de l'écart** (réutilise G1).
- *Livrable* : « +20 % de demande sur le projet P2 » → commandes en retard et goulot identifiés, sans toucher au planning publié.

### G9 — Replanification partielle pilotée par le planificateur et horizon gelé (P2) — *Asprova : ré-affectation d'un sous-ensemble ; Opcenter/Ortems : non documenté*
Dépend de L10-B3.
- **Sélection** par projet, chaîne, ressource, période ou commande : seul ce sous-ensemble est ré-optimisé, le reste est verrouillé (mécanisme de verrous de L10-B3 réutilisé).
- **Horizon gelé** paramétrable (ex. 48 h) : plus aucun run ni affectation de cette zone n'est modifié sans confirmation explicite.
- **Stabilité** : métrique « engagements déplacés » et garde `minimize_plan_changes` (existant) ; affichage avant/après (équivalent de l'outil de comparaison Asprova).
- **État d'implémentation (2026-12-23)** : les filtres de période, projet, chaîne, machine, employé et commande verrouillent les affectations hors sélection ; l'affectation d'une commande à ses runs est recalculée par l'ordre d'allocation courant. Le gel fixe de 48 h est actif ; les appels utilisateur qui couvrent des affectations futures déverrouillées sont rejetés sans confirmation explicite. Les événements de production continuent à déclencher une replanification en conservant le gel. La métrique « engagements déplacés » et le rapport de stabilité avant/après restent non implémentés.
- *Livrable* : une panne n'altère aucune affectation hors de son impact ; le rapport liste les engagements déplacés et pourquoi (G1).

### G10 — Vue consolidée multi-usines (P3)
Aujourd'hui un planning = un site. Vue lecture seule agrégeant plusieurs plannings (charge, retards, prêts d'employés inter-sites) ; **pas** d'optimisation inter-sites tant que le besoin n'est pas confirmé (employés mobiles entre sites = changement de modèle important).

## 6. Feuille de route priorisée

| Ordre | Lot | Priorité | Prérequis | Palier v5 | Statut (2026-12-23) | Story de la roadmap |
|---|---|---|---|---|---|---|
| 1 | G1 Explication et pegging | P1 | L3, L4, L10 (livrés, compilés et testés) | 2 | 🟡 S1/S2 partiels, S3 ⬜ | R2 |
| 2 | G2 Charge, goulots, chemin critique | P1 | L3 ; s'intègre à L11 | 2 | 🟡 S1 partiel, S2 ⬜ | R3 |
| 3 | G9 Replanification pilotée + gel | P2 | L10 | 2 | 🟡 S1/S2 partiels, S3 ⬜ | R4 |
| 4 | G8 What-if libre | P2 | L10-B4, G1 | 2 | ⬜ | R5 |
| 5 | G4 Auxiliaires + option matières | P2 | L5 pour la partie matières | 3 | ⬜ | R6 |
| 6 | G3 Direction (spike puis lot) | P2 | L3 | 3 | ⛔ spike conclu négatif : non livrable | R8 |
| 7 | G7, G5, G6, G10 | P3 | L6-B0, L9 | 3 | ⬜ | R7 |

Le détail des stories restantes est dans `remaining-work-roadmap.md` (R1 à R8).

**Critère de passage** : G1 et G2 sont lisibles par un planificateur sur S2 **avant** d'engager G8/G9. Ordre déterminé par la valeur et par le fait que G1/G2 ne demandent **aucune** évolution de Plan Core.

## 7. User stories (critères d'acceptation)

**G1-S1 — Expliquer un créneau sans run.** *En tant que planificateur, je clique « Pourquoi ? » sur un créneau vide.*
- Le panneau liste au moins une cause typée, avec l'objet concerné (machine, dépendance, compétence).
- Si plusieurs causes, elles sont toutes présentes, triées par impact.
- Si aucune cause de faisabilité n'est trouvée (le run était possible), le panneau dit « possible mais non retenu : prix inférieur / plafond atteint ».

**G1-S2 — Expliquer un retard de commande.**
- La chaîne de pegging commande → runs → machines → équipes est affichée.
- La cause racine (goulot, dépendance amont, effectif) est nommée ; l'action suggérée ne contredit aucune contrainte dure.

**G2-S1 — Voir le goulot.**
- Charge et capacité par ressource et par semaine, personnel inclus par compétence.
- Le goulot est désigné avec le nombre de runs ou d'unités perdus qu'il explique.
- Basculer « capacité infinie » affiche l'écart de retard par rapport au mode fini.

**G2-S2 — Chemin critique.**
- Pour une commande, la suite de runs dont tout glissement d'un shift retarde la livraison est surlignée ; marge en shifts affichée par chaîne ; marge 0 = critique.

**G3-S1 — Choisir la direction.**
- Option « Direction » enregistrée par planning ; valeur par défaut = comportement actuel (aucune régression).
- En « au plus tard », aucun run non critique n'est avancé inutilement et toutes les échéances restent tenues.
- Si le spike G3-B0 conclut à l'infaisabilité, la fonctionnalité n'est pas livrée et la décision est consignée.

**G4-S1 — Outillage partagé.** Deux chaînes demandant le même moule ne le consomment jamais sur le même shift ; un moule indisponible bloque le run avec la cause `AUXILIARY_UNAVAILABLE` (G1).

**G7-S1 — Délai maximal.** Une dépendance avec `maxShiftOffset = 2` interdit de démarrer l'aval plus de 2 créneaux après l'amont ; la violation est signalée par le vérificateur indépendant.

**G8-S1 — Simulation sans effet de bord.**
- Créer un scénario « +20 % demande » ne modifie ni APS ni le planning publié (vérifiable par `dataVersion` inchangée).
- Le tableau comparatif donne, par scénario : commandes en retard, retard cumulé, coût, goulot, engagements déplacés.

**G9-S1 — Replanifier un sous-ensemble.**
- Le scope de replanification est transmis aux requêtes de validation et de soumission ; les nouveaux runs candidats sont bornés par la fenêtre et les filtres applicables, tandis que les tâches existantes restent représentées pour préserver les affectations verrouillées. Implémentation partielle, à confirmer sur S2.
- En sélectionnant un projet, aucune affectation d'un autre projet n'est modifiée (comparaison avant/après vide pour ces projets).
- Les affectations de l'horizon gelé ne changent pas ; une demande qui les toucherait est refusée avec un message actionnable.

## 8. Stratégie de validation

- **Jeux de référence** : S1, S2, « lundi matin » (L10-B5) + un jeu **S3** à créer : 2 usines, projets partagés, outillage commun, délais maximaux (démo `workforce-demo/seed?scenario=S3` et son pendant APS).
- **Contrôle indépendant** : tout lot qui modifie le résultat passe par le vérificateur indépendant (`ProductionVerifier`) ; une explication (G1) est validée en la **contredisant** : lever la cause annoncée doit rendre le run possible.
- **Qualité du planning** : indicateurs comparés avant/après chaque lot : commandes en retard, retard cumulé, utilisation machines, engagements déplacés, temps de calcul. Banc de charge L0-B4 ré-exécuté avant G8/G9 (scénarios multiples = charge multipliée).
- **Replanification** : mesurer le temps d'une replanification partielle vs complète sur S2 ; objectif à fixer avec le PO après la première mesure (aucun seuil inventé ici).
- **Tests** : conformément à `AGENTS.md`, aucun test automatisé n'est créé par l'agent ; les scénarios ci-dessus sont exécutés par l'humain.

## 9. Décisions produit

1. **G3 — Direction :** le spike G3-B0 est conclu négativement : les objectifs actuels incluent `minimize_makespan`, mais pas de minimisation d'avance/début. Un décalage post-résolution ne garantit pas la faisabilité ; `AU_PLUS_TARD` et `MIXTE` ne seront pas exposés avant l'ajout d'un objectif générique vérifiable dans Plan Core.
2. **G6 — Priorités :** conserver les tiers de relaxation 1–3 ; à l'intérieur d'un même tier, ordonner par priorité de commande, échéance, puis priorité de projet. Ne pas augmenter le poids d'une contrainte dure ni déplacer une relaxation entre tiers.
3. **G10 — Multi-usines :** consolidation strictement en lecture seule de plannings sélectionnés ; aucune optimisation inter-sites ni réservation automatique d'employés.
4. **G4 — Auxiliaires et matières :** APS déclare les besoins et candidats ; Workforce `Machine` porte capacité et indisponibilité, avec la catégorie `AUXILIARY`. La pénurie matière reste `CONTRAINTE_DURE` par défaut ; `SOUPLE` et `IGNOREE` sont des choix explicites par planning.
5. **G5 — Réglages :** `MAX` est l'agrégation par défaut des attributs ; `SOMME` exige des poids explicites. Les changements cycliques ne sont livrés que s'ils se traduisent par des contraintes génériques vérifiables.
6. **G8/G9 — Isolation et gel :** une simulation travaille sur une copie de la requête et n'applique jamais ses résultats au planning publié ; une replanification protège par défaut les 48 prochaines heures et refuse un changement qui touche cette zone tant qu'il n'est pas explicitement confirmé.
7. Les manuels sous licence restent une piste de recherche, pas un prérequis fonctionnel ; aucune capacité concurrente non documentée ne sera présentée comme vérifiée.

## 10. Sources

- Ortems : https://www.3ds.com/products/delmia/ortems · …/manufacturing-planner · …/production-scheduler · https://habr.com/ru/post/533788 (tiers) · https://goengineer.com/delmia-ortems
- Opcenter / Preactor : https://www.siemens.com/en-us/technology/preactor-aps/ · https://www.siemens.com/en-us/products/opcenter/advanced-planning-scheduling-aps/advanced-scheduling-software/ · Preactor 17.01 User Guide (docs.ufpr.br) · http://www.tooltrac.co.uk/preactor-300.html
- Asprova : https://www.asprova.com/en/asprova/modules/asprova_ap.html · …/asprova_ms.html · …/visual_management.html · …/newfeature/ver1780.html, ver1790.html · https://lib.asprova.com/en/e-learning/old-version-e-learning/12665-begginerslesson10.html et 12666-begginerslesson11.html · https://www.asprova.com/en/faq/scheduling-parameters/
