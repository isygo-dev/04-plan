# Plan d'implémentation — Planification industrielle multi-projets / multi-chaînes (APS + Workforce + Plan Core)

> **Version 5** — remplace les versions 1 à 4 (même fichier). Le domaine production est porté par **APS**, Workforce orchestre le calcul (voir « Révision v5 »). Corrige les points bloquants et les omissions relevés lors de la validation conjointe production / architecture, et s'appuie sur des **faits vérifiés dans le code** (§2).
> Chaque lot sépare **Backend (B)** et **Frontend (F)**. Les tests unitaires ne sont pas planifiés (consigne) ; compilation et validation restent à la charge de l'humain. Chaque lot a un **livrable vérifiable** fonctionnel et une **définition de terminé** (§9).
> Scénarios de référence : (S1) usine simple, 3 projets / 5 chaînes ; (S2) usine complexe, 8 projets / 15 chaînes / 45 machines / 120 employés / 10 équipes / 3 shifts, stocks, commandes, pannes, replanification.

## 0. Journal des corrections v3 → v4

| # | Défaut relevé | Correction |
|---|---|---|
| C1 | Échéances de commande invisibles du solveur (répartition après coup) | Commandes et objectifs = contrainte générique **`cumulative_target`** relaxable dans Plan Core (§3.6, L0-B2) |
| C2 | Objectif « maximiser la valeur » → surproduction | Tiers lexicographiques explicites + plafond dur de production (`cap`) (§3.7) |
| C3 | Cadence indépendante de la machine | Cadence **garantie** = cadence chaîne × vitesse minimale des alternatives ; quantité réelle recalculée à l'import (§3.5) |
| C4 | Run lié aux opérateurs par `IMPLIES` bidirectionnel (cycle probable, arêtes doublées, non vérifié) | Contrainte générique **`same_presence`** (tout-ou-rien par groupe) (§3.2, L0-B1) |
| C5 | Machines alternatives avec profils d'opérateurs différents impossibles | Règle : alternatives d'un besoin = **même profil opérateurs** (préflight bloquant) ; la machine est portée par la tâche run (§3.3) |
| C6 | Sémantique des dépendances ambiguë (SEQUENTIAL, TEMPORAL) | Définitions exactes, alignées sur les shifts (§3.4) |
| C7 | `Machine.capacity` en conflit avec la capacité actuelle (= nb d'opérateurs) | Deux régimes explicites : mode classique inchangé ; mode chaîne = capacité en **runs simultanés** (§3.3) |
| C8 | Identification des tâches « par `Task.attributes` » | **Faux** : la réponse Plan Core n'a pas d'attributs → ids déterministes centralisés dans `ProductionTaskIds` (§3.2) |
| C9 | Changements de série avec `SetupMatrix` : infaisable entre shifts consécutifs sans trou | Spike dédié L6-B0 avant tout ; repli = perte de production calculée après résolution (§L6) |
| C10 | Poids « stocks » sans objectif Plan Core | Retiré du profil (9 poids) ; plafond de stock dur ; objectif de stock = extension ultérieure |
| C11 | Réalisations de production absentes | Entité `ProductionActual` + écran de saisie (L10) |
| C12 | Saisie manuelle irréaliste (45 machines, 15 chaînes) | Lot **import CSV** (L13) |
| C13 | Fenêtres glissantes sans lot | Lot conditionnel **L12** (spécifié) |
| C14 | Fichiers volumineux (`ScheduleService` 1 945 l., `PlanningRequestBuilder` 953 l.) | Nouvelles classes dédiées (§5.1) ; les classes existantes ne reçoivent que des appels |
| C15 | Oublis techniques : clients Feign UI, compatibilité de version Plan Core (**aucune migration de données** : projet pas encore en production ; **permissions et habilitations hors périmètre** : gérées par KMS) | Ajoutés (L1, L3-B8, §5.1) |
| C16 | 12 lots sans décision d'arrêt | **3 paliers** avec critères de passage (§6) |
| C17 | Cohésion d'équipe, shift commencé lors d'un événement, réservations de matières, séchage | Traités (§3.8, L10-B3, L5, L2) |

### Révision v5 — architecture APS / Workforce (décisions du 2026-12-21)
La feuille de route (`04-plan/docs/Analyse-PLAN.md`, §16 « P8 — APS ») réserve l'ordonnancement industriel (lignes, commandes, précédences, temps de préparation, matières) à l'application **APS** (`04-plan/03-aps`, squelette issu d'une copie renommée du modèle EDYRA). Décisions :
- **D3 remplacée** : le domaine production est codé dans **APS**, pas dans Workforce.
- **D11** : **Workforce orchestre le calcul** (requête globale à Plan Core, import, vérification, publication) ; **APS possède les données et écrans de production** et les expose à Workforce.
- **D12** : références entre services par identifiants + libellés de capture (§4.2). **D13** : **aucune dépendance Maven croisée** — couche anti-corruption (voir D13).
- Conséquences : lots L1 et L2 scindés en **A** (APS) et **W** (Workforce) ; ajout des préflights `APS_UNAVAILABLE` et `PRODUCTION_REFERENCE_BROKEN` ; case « Inclure la production » à la création d'un planning ; le tableau de bord de production reste dans Workforce (il lit les résultats de planning).

### État d'avancement (au 2026-12-23)
**Légende des user stories :** (X) fait (implémentation complète, code non compilé) · (🟡) en cours · (->) prochaine à traiter · (O) pas fait.

**Légende :** ✅ code écrit · 🟡 partiel · ⬜ à faire. Les compilations et validations confirmées par l'utilisateur sont précisées dans le détail ; les validations restantes sont listées plus bas.

| Lot | Élément | Statut | Détail |
|---|---|---|---|
| **L0** (Plan Core) | B1 `same_presence` | ✅ | famille, contributeur CP-SAT, vérificateur, clé i18n 7 langues |
| | B2 `cumulative_target` | ✅ | idem ; relaxable, souple, plafond |
| | B3 exemples g15/g16 + smoke tests | ✅ | valeurs attendues déduites ; **résultats non remis** (403 sur `/actuator/health` corrigé côté script) |
| | B4 banc de charge | 🟡 | générateur et procédure faits ; **mesures non remises** ; palier 1 levé par décision PO du 2026-12-21 (L0 « validé ») ; si S2 trop lent → L12 |
| **L1A** (APS backend) | B0 assainissement du squelette | ✅ | 39 fichiers `Student*` supprimés |
| | B1 projets | ✅ | `Project` + CRUD + validation du site chez Workforce |
| | B2 chaînes + besoins machines | ✅ | machines alternatives, shifts, responsable |
| | B3 dépendances | ✅ | 5 types, cycle, refus de désactivation |
| | B4 instantané de lecture | ✅ | `production-model` + `summary` |
| | B5 usage d'une machine | ✅ | `production-model/machine-usage` |
| | B6 données de démonstration | ✅ | `production-demo/seed` (profil `demo`) |
| **L1W** (Workforce backend) | B1 client APS (anti-corruption) | ✅ | `ApsProductionFeignService`, 12 classes de contrat locales, `ProductionModelClient`, `ApsUnavailableException` ; délais d'attente dans `workforce-service.yml` |
| | B2 `Machine.capacity` | ✅ | entité, DTO, validation (≥ 1, défaut 1) |
| | B3 `Team.homeProjectId` | ✅ | entité et DTO ; sans clé étrangère |
| | B4 `Schedule.includeProduction` | ✅ | entité, `ScheduleCreateRequest`, `ScheduleDto` (anciens constructeurs conservés) ; case à l'écran : L3-F1 |
| | B5 données de démonstration Workforce | ✅ | `workforce-demo/seed?scenario=S1|S2` (profil `demo`) |
| | B6 refus de désactiver une machine utilisée | ✅ | refus avec la liste des chaînes ; autorisé si APS injoignable |
| **L1** (clients UI) | L1A-F0 clients Feign de l'UI APS | ✅ | `ProjectFeignService`, `ProductionLineFeignService`, 4 clients de lecture Workforce |
| | L1W-F0 client APS dans l'UI Workforce | ✅ | `ApsProjectFeignService` + `ApsProjectRef` ; utilisé par la fiche équipe (L7-F1) |
| **L2A** (UI APS) | F0 menu APS et page Démarrage | ✅ | menu réécrit ; page « Démarrage » avec la liste des 5 étapes (projets, chaînes, dépendances faits/à faire d'après les données ; commandes et matières « à venir ») |
| | F1 écran Projets | ✅ | `ProjectView/Card/FormDialog` (`aps/projects`) : cartes + grille, filtres, site lu chez Workforce, priorité, échéance, couleur, aides « ? » |
| | F2 écran Chaînes (4 onglets) | ✅ | `ProductionLineView/Card/FormDialog` + `LineNeedsEditor` + `LineDependenciesEditor` (`aps/production-lines`) ; 133 clés de traduction en 6 langues |
| **L2W** (UI Workforce) | F1 menu revu | ✅ | section Équipements, renommages, 7 langues |
| | F2 champ capacité sur la fiche machine | ⬜ | dépend de L1W-B2 |
| **L3** génération multi-chaînes | B1 à B8, F1-F2 | ✅ | backend et UI écrits, **non compilés** : génération/import, vérification indépendante, préflight B7, compatibilité `getCapabilities()` Plan Core, sélection CP-SAT signalée dans l'UI, case de création liée au résumé APS et onglet Production avec runs, créneaux sans run et findings bloquants ; édition manuelle de date des affectations machine et couverture affichée avec compteurs |
| **L4** commandes | B1 `ProductionOrder` + CRUD (APS) | ✅ | entité, DTO, API `/production-order`, service (projet et chaîne actifs, chaîne du projet, référence unique par site, quantité ≥ 1, échéance non passée à la création, lot minimum ≤ quantité, annulation = clôture logique) ; un projet ou une chaîne **ne peut pas être désactivé tant qu'il a des commandes ouvertes** |
| | B2 contraintes des commandes | ✅ | un `cumulative_target` par commande à échéance dans l'horizon, seuils cumulatifs triés par échéance puis priorité ; les relaxations de commande sont prioritaires sur les cibles périodiques ; les commandes échues sont optimisées jusqu'à la fin de l'horizon |
| | Instantané APS → Workforce | ✅ | `orders[]` (commandes ouvertes) dans `ProductionModelDto` et dans la copie Workforce (`ApsProductionOrder`), `openOrders` dans le résumé, `dataVersion` tient compte des commandes |
| | F1 écran Commandes (APS) | ✅ | `ProductionOrderView/Card/FormDialog` (`aps/production-orders`) : lignes filtrées par projet, priorité initiale = celle du projet, fractionnement et lot minimum avec aides « ? », statut ; étape « commandes » de la page Démarrage lue sur les données ; 35 clés en 6 langues |
| | B3-B4 (allocations, métriques et findings), F2 (onglet enrichi) | B3-B4, F2 (X) | côté Workforce ; B2 est intégré au modèle de requête |
| **L5** matières et stocks | B0-B3 ✅, F1-F4 ✅ | ✅ | APS matières/livraisons/flux et Workforce réservations, courbe de stock par shift, alertes `STOCK_AT_MIN` et `RUN_WAITING_MATERIAL` ajoutés. Les alertes dérivées sont enregistrées lors de l’ouverture du dashboard ; calcul sur le snapshot APS courant contrôlé par `productionDataVersion`. Compilation et validation confirmées par l'utilisateur. |
| **L6** machines | B0-B4 ✅, F1-F4 ✅ | ✅ | Indisponibilités persistées (CRUD + UI) et événements appliqués transmis au solveur ; matrice de réglage APS consommée par le circuit CP-SAT, capacité machine, préférence pour la meilleure vitesse déclarée et alertes persistées sur lecture du dashboard. Compilation, validation S2 et spike L6-B0 confirmés par l'utilisateur. |
| **L7** personnel avancé | B1-B4 ✅, F1-F3 ✅ | ✅ | L7-B1/B2 et F1 validés par l'utilisateur. L7-B3 remplacements, B4 machines interdites, F2 sélection des machines interdites et F3 pastille/filtre INFO implémentés ; compilation et validation humaine encore en attente. |
| **L8** qualité et coûts | B1-B2 ✅, F1-F2 ✅ | ✅ | Contrôle qualité ouvrant les dépendances conditionnelles après un actual, bascule manuelle depuis le graphe, coûts horaires et ventilation projet implémentés ; compilation et validation manuelle en attente. |
| **L9** stratégies | B1-B3, F1-F2 (X) | ✅ | Profils, application des objectifs existants, sélection par planning et aides explicites livrés. `skillUse`, `workloadBalance` et `preferences` restent sans effet profilé selon la décision de conserver les tiers 1-3 ; `overtime` pénalise les heures au-delà du minimum contractuel sur les semaines complètes, sans relâcher le maximum strict. Compilation et validation manuelle en attente. |
| **L10** événements, réalisations, replanification | B0-B5, F1-F6 (X) | ✅ | événements, réalisations, replanification, scénarios batchés et comparaison détaillée livrés ; validation manuelle S2 encore attendue |
| **L11** vues de pilotage | B1-B3, F1-F3 (X) | ✅ | Analytics backend et coûts par projet ; dashboard (KPI, projets, alertes, checklist) ; Gantt global, grilles Machines/Employés, dépendances en couches avec arêtes ; filtres communs mémorisés ; export CSV runs/commandes/coûts livré. Limites explicites : Stocks reste informatif (L5), graphe fondé sur le snapshot APS courant et rendu en composants Vaadin (pas SVG), coûts estimatifs basés sur les taux employé/machine, les changements de série et le prix matière lorsqu’il est renseigné ; aucune majoration n’est appliquée. Code écrit, compilation et validation manuelle S2 en attente. |
| **L12** fenêtres glissantes | B1-B3, F1 | 🟡 | Implémentation écrite (mise à jour du 2026-12-22) : fenêtres de 7 jours avec 2 jours de recouvrement, chaînage séquentiel des jobs, report des affectations/runs, stocks et cibles, agrégation et progression UI. Compilation et démonstration S2 sur 8 semaines (11 fenêtres) à valider par l'humain. |
| **L13** import CSV | B1-B2, F1 (X) | ✅ | Implémentation complète, dont le socle minimal Matières/Livraisons confirmé par l'utilisateur ; L5 pourra l'étendre ensuite. Compilation et validation manuelle en attente. |
| **G1–G10** (addendum concurrentiel) | user stories §7bis | 🟡 | G1 (explications) et G2 (charge machine) partiels ; G3-S0 conclut de ne pas livrer la direction sans extension Plan Core ; G9-S1/S2 partiels. Le scope G9 est maintenant transmis aux builds de validation et de soumission : les nouveaux runs de production sont bornés par fenêtre et filtres sélectionnables, tandis que les tâches existantes sont conservées pour représenter les affectations verrouillées. L'isolation exacte des affectations Workforce, les scénarios S2 et G9-S3 restent à valider/implémenter. Dernière mise à jour G1 : causes `CAP_REACHED` (plafond dur avant le créneau) et `LOWER_PRIORITY_PREFERRED` (allocation antérieure selon échéance/priorité) explicitées. Détails et limites en §7bis ; aucune évolution de Plan Core |
| **Hors lots** | Configuration Docker de l'APS | ✅ | `00-root/01-docker/config-files/aps-service.yml` et `aps-ui.yml` : délais d'attente des clients Workforce (contexts `aps-workforce-*` et `aps-ui-workforce-*`), commentaire du profil `demo` |
| | Configuration Docker de Workforce pour le client APS | ✅ | `workforce-service.yml` (`workforce-aps-production-model`) et `workforce-ui.yml` (`workforce-ui-aps-project`) |
| | Écrans provisoires | ✅ | `WorkforcePlaceholderView` (4 routes) ; `ApsPlaceholderView` conserve la route changements de série. La route `aps/materials` est maintenant portée par `MaterialView`. |
| | Correction des styles de l'UI APS | ✅ | `_pilot-variables.scss` renommé `_aps-variables.scss`, 7 imports corrigés (l'UI APS ne se chargeait pas : import `workforce-variables` introuvable) ; reste de styles scolaires EDYRA inutilisés à nettoyer (⬜, optionnel) |

**Vérifications bloquées (2026-12-21)** — compilation APS : une erreur trouvée et corrigée (champ `final` lu dans une fonction de clic, deux éditeurs) ; à relancer. `smoke-test.ps1` : `plan-service` répond **403** sur `/actuator/health` (instance lancée sans la configuration du dossier `config-files`, donc périmètre strict) ; le script a été corrigé pour envoyer le jeton et afficher l'erreur ; il faut lancer `./smoke-test.ps1 -Scenario g15 -Token $env:TOKEN` (jeton sans le mot « Bearer »). La clé interne `root@super-tenant` (sans expiration) a été collée dans une conversation : à faire tourner si la conversation est partagée.

**Vérifications en attente (par l'humain)** — ① compiler Plan Core et exécuter `smoke-test.ps1 -Scenario g15` puis `g16` et `-Engine timefold` (L0) ; ② exécuter le banc de charge et consigner la décision go/no-go (L0-B4) ; ③ compiler APS (`mvn -q -DskipTests compile` dans `04-plan/03-aps`) : surveiller MapStruct (listes imbriquées), les requêtes JPQL sur collections et la nouvelle API d'import ; ④ compiler Workforce ; ⑤ ouvrir les deux UI : sections, libellés et écrans provisoires ; ⑥ **L3** : compiler Workforce après les corrections, puis vérifier en S1 le préflight `getCapabilities()`, la génération, l'import, les runs persistés et les écrans F1/F2 ; ⑦ **L11** : vérifier en S2 les quatre KPI, les liens d'alertes, les cinq étapes de checklist, le Gantt (filtres, blocages et indisponibilités), les grilles, le graphe et l'export CSV ; ⑧ **L13** : télécharger chacun des gabarits, tester aperçu puis application et relance idempotente des projets, chaînes (y compris dépendances), commandes, matières et livraisons, et confirmer le refus des codes Workforce inconnus/inactifs ; ⑨ **L12** : compiler Workforce, générer S2 sur 8 semaines (11 fenêtres), vérifier la progression, les deux jours verrouillés à chaque jonction, l'absence de doublons et les stocks/cibles cumulés.

**Ordre de chargement de la démonstration** (profil `demo` sur les deux services) : ① `POST /api/v1/private/workforce-demo/seed?scenario=S1|S2` (Workforce) ; ② `POST /api/v1/private/production-demo/seed?scenario=S1|S2` (APS) ; ③ vérifier `GET /api/v1/private/production-model?siteId=<id>` (APS).

**Décision du 2026-12-21 :** Plan Core (L0) est **validé par le PO** ; les mesures g15/g16 et le banc S2 n'ont pas été remises, la condition du palier 1 est considérée comme levée et L3 a démarré. Rappel : si le banc S2 est trop lent, L12 (fenêtres glissantes) redevient prérequis du palier 2.

**L3 — état et limites connues :** (1) la quantité de chaque run est la quantité **garantie** (cadence × vitesse minimale × rendement) ; (2) l'import et la validation indépendante recontrôlent les dépendances, la capacité machine et l'effectif complet d'un run ; les compétences de chaîne restent garanties par le constructeur des tâches ; (3) le préflight contrôle désormais les capacités annoncées par `getCapabilities()` et bloque si elles sont absentes ou insuffisantes ; (4) CP-SAT est requis pour la production et l'UI signale les autres moteurs ; (5) l'onglet Production construit les cases sans run à partir des shifts présents dans les runs persistés, sans inventer des shifts non observés ; (6) les affectations machine peuvent être déplacées manuellement uniquement vers une date qui satisfait la même exigence ; les findings de couverture donnent l'affecté/le requis et empêchent d'aggraver silencieusement un déficit ; (7) H06/H09 hebdomadaires et l'overtime ne s'appliquent qu'aux semaines civiles complètes, de façon cohérente entre solveur, vérificateur et métrique ; (8) le code reste à compiler et à valider manuellement avec S1.

**Prochaine étape d'implémentation recommandée :** terminer G1 avec les autres dépendances et un rejeu de faisabilité indépendant ; poursuivre G2 avec charge du personnel par compétence, attribution causale des pertes et chemin critique ; puis compléter la sélection ciblée et le rapport de stabilité G9 avant le what-if G8. G9-S2 verrouille les affectations futures par défaut et refuse maintenant une demande utilisateur couvrant ces affectations sans confirmation ; les replanifications déclenchées par événement conservent le verrouillage sans être rejetées. Les validations humaines de L12 sur S2 et des incréments précédents restent en attente séparément ; aucune compilation ni aucun test n'a été exécuté pour les changements G récents, conformément à la consigne de l'utilisateur.

---

## 1. Contexte et décisions

Workforce planifie aujourd'hui du **personnel par machine et par shift** : la demande est fixe (`MachineShiftRequirement`, tâches obligatoires à horaires fixes dans `PlanningRequestBuilder`). Le scénario industriel demande au moteur de décider **quoi produire, quand, sur quelles machines, avec quel personnel**, sous contraintes de dépendances, de stocks, de commandes, de maintenance et de compétences, puis de **replanifier partiellement** après un événement.

| # | Décision |
|---|---|
| D1 | Activation d'une chaîne **par (jour, shift)** (pas de début libre). Un délai « 2 h » devient un décalage en **shifts entiers** (arrondi au-dessus). |
| D2 | Objectif de production = **cadence par shift + cible par jour ou par semaine**. |
| D3 | ~~Domaine production dans Workforce~~ **remplacée (v5)** : le domaine production vit dans **APS** (`04-plan/03-aps`), conformément à la feuille de route (`Analyse-PLAN.md` §16). |
| D4 | Plan Core reçoit trois contraintes **génériques** (sans champ spécifique Workforce) : `same_presence`, `cumulative_target`, `stock_balance`. |
| D5 | Si le banc de charge est trop lent : résolution par **fenêtres glissantes** (L12). |
| D6 | **Compatibilité** : un planning sans « Inclure la production » (ou un site sans chaîne active dans APS) se planifie exactement comme aujourd'hui ; une machine qui appartient à une chaîne active passe en « mode chaîne » (plus de tâches obligatoires classiques pour elle). |
| D7 | Aucune dépendance Maven nouvelle sans confirmation. Le graphe de dépendances est dessiné en SVG/HTML Vaadin. |
| D8 | Horizon maximal d'un planning en mode chaîne : **28 jours** (au-delà : fenêtres glissantes). |
| D9 | Les alternatives d'un besoin machine ont **le même profil d'opérateurs** ; sinon on crée des besoins séparés. |
| D10 | Une même équipe n'est pas imposée à une chaîne entière ; la **cohésion** est un objectif souple (§3.8). |
| D11 | **Workforce orchestre le calcul global** (requête Plan Core, import, vérification, publication) ; **APS possède les données et écrans de production** et les expose à Workforce (instantané en lecture, §4.5). |
| D12 | Références entre services par **identifiant + libellé de capture**, validées à l'enregistrement et re-validées au préflight (§4.2). Une donnée = un seul propriétaire. |
| D13 | **Pas de dépendance Maven croisée** entre APS et Workforce (décision technique, 2026-12-21, validée dans son principe par l'utilisateur) : les deux modules `*-shared` dupliquent 5 classes de même nom complet (`AnnexServiceApi`, `AnnexDto`, `ApiPermissionDto`, `StatusTone`, `CodedManagedException`), ce qui provoquerait des collisions de classpath. Chaque service dialogue avec l'autre par une **couche anti-corruption** : interface Feign locale (`@GetMapping` explicites sur les routes `…/id/{id}` etc.) + DTO minimaux locaux annotés `@JsonIgnoreProperties(ignoreUnknown = true)`, dans son package `remote/<autre-service>`. Le contrat (instantané, §4.5) est dupliqué côté Workforce ; sa compatibilité est portée par le champ `version`. |

---

## 2. Faits techniques vérifiés et hypothèses restantes

### 2.1 Faits vérifiés dans le code
| Fait | Source | Conséquence pour le plan |
|---|---|---|
| Tick Workforce = **60 s** ; horizon passé à Plan Core `new Horizon(start, end, 60)` | `PlanningRequestBuilder` l.92 | 28 jours = 40 320 ticks : acceptable. |
| La ressource **machine** a aujourd'hui `capacity = max(operatorCount)` des besoins ; chaque tâche opérateur consomme 1 ; des paires interdites empêchent deux besoins différents de se chevaucher sur la même machine | `PlanningRequestBuilder` l.133-148, l.290+ | Le mode classique ne change pas ; le mode chaîne a sa propre construction (§3.3). |
| La ressource **équipe** est par (équipe, jour), `capacity` = somme des opérateurs requis, et les paires employé/équipe non membres sont interdites | idem l.150-153, l.260-275 | Réutilisée telle quelle pour les tâches opérateur de chaîne. |
| La réponse Plan Core `Assignment` contient `taskId`, début/fin, `resources[{resourceId, role, amount}]` — **pas d'attributs** | `02-plan-shared/.../response/Assignment.java` | L'import retrouve le sens d'une tâche **par son id** (regex, comme `MACHINE_TASK_ID`). |
| Contraintes Plan Core = `ConstraintFamily` (`@Component`) + record de paramètres + contributeur CP-SAT + vérificateur ; portées `all/task/taskType/resource/resourceType/tag` | `solver/family/MaxTasksPerPeriodFamily`, `index/ScopeResolver` | Patron à suivre pour les 3 nouvelles familles. |
| Timefold : liste exacte de fonctions supportées (pas de précédences, multi-ressources, relaxation…) ; ce qui n'est pas listé est rejeté | `TimefoldCapabilities` | Les plannings en mode chaîne exigent CP-SAT. |
| `GET /capabilities` existe et `PlanJobFeignService extends PlanJobServiceApi` | `PlanJobServiceApi.java:235`, `PlanJobFeignService` | Workforce peut contrôler la présence des nouvelles contraintes avant d'envoyer (L3-B8). |
| Objectifs Plan Core disponibles : `maximize_selected_value`, `maximize_task_priority`, `minimize_idle`, `minimize_makespan`, `minimize_max_load`, `minimize_max_normalized_load`, `minimize_max_tardiness`, `minimize_total_tardiness`, `minimize_plan_changes`, `minimize_preference_penalty`, `minimize_resource_cost`, `minimize_setup`, `minimize_slot_cost` | `solver/**` | Mapping des profils (L9) limité à cette liste. |
| Feign UI : `MachineFeignService` dans `04-workforce-starter-ui/src/main/java/eu/isygoit/plan/feign/workforce/` | arborescence | Un client Feign par nouvelle entité (L1-F0). |
| APS (`04-plan/03-aps`) est un **squelette issu d'une copie renommée du modèle EDYRA** (`Student*`, `Annex`, `ApiPermission`, `AppNextCode`) ; son UI possède déjà les composants communs `Aps*` (`ApsFieldHelp`, `ApsDialogLayout`, `ApsDialogTabs`, `ApsEnumTag`, `ApsUploads`…), `ApsMainLayout`, `ApsNavRegistry`, `ApsSection` | `04-plan/03-aps/**` | Assainissement en L1A-B0 ; conventions UI identiques à Workforce avec le préfixe `Aps`. |
| Workforce appelle déjà un autre service par Feign (`remote/plan/PlanJobFeignService`) | `03-workforce-starter-parent` | Même patron pour `ApsProductionFeignService` (interface Feign locale, sans dépendance Maven vers `aps-shared`, D13). |
| `WorkforceFieldHelp.of(champ, texte)` = « ? » popover au clic ; `WorkforceUploads` existe | `views/common/` | Aides et import CSV réutilisent ces composants. |

### 2.2 Hypothèses à lever **avant** le lot concerné
| # | Hypothèse | Levée par |
|---|---|---|
| H4 | Le mécanisme existant de réoptimisation/publication de `ScheduleService` peut servir de base à la replanification d'événements. | **Levée (L10-B0)** : `reoptimize` construit/valide/soumet la requête ; `importResult` vérifie les tâches verrouillées et ne remplace que les affectations admissibles ; `createScenario`/`compareScenarios` pilotent les jobs de scénarios ; `SchedulePublicationService.publish` valide, versionne un snapshot, calcule le diff et notifie. L10-B3 étendra les verrous aux shifts commencés et aux éléments validés ; L10-B4 appliquera le job retenu via import, validation et publication. |
| H5 | Le temps de résolution du scénario S2 est acceptable. | L0-B4 : banc de charge ; sinon L12. |
| H6 | ~~Nom de service Feign~~ confirmé (`aps-service`) ; port et configuration réseau de l'environnement restent à confirmer (découverte de service supposée comme pour `workforce-service`). | L1W-B1. |
| H7 | Un mécanisme de liens entre applications (modules) existe dans le shell WAMS (`common.nav.module.*`). | L2A-F0. |

---

## 3. Modèle de planification (référence technique)

### 3.1 Vue d'ensemble
Pour chaque **créneau de chaîne** (chaîne, jour, shift) autorisé : un **run** (tâche optionnelle) + ses **tâches opérateur** (optionnelles). Le solveur choisit les runs ; tout-ou-rien relie un run à ses opérateurs. Tous les projets sont dans une seule `Schedule` : l'arbitrage des employés partagés vient du `NoOverlap` employé existant.

### 3.2 Tâches et identifiants (classe `ProductionTaskIds`)
| Tâche | Id | Ressources demandées | Tags |
|---|---|---|---|
| Run | `run-<lineId>-<yyyy-MM-dd>-<shiftId>` | rôle `machine` : sélecteur = machines candidates du besoin, `count = machineCount` (un rôle `machine-<needId>` par besoin) | `line-<lineId>`, `project-<projectId>`, `run-<lineId>-<date>-<shiftId>` |
| Opérateur | `lineop-<lineId>-<needId>-<yyyy-MM-dd>-<shiftId>-<ordinal>` | rôles `employee` (éligibles) + `team` (équipes valides) comme `addMachineTask` ; pas de rôle machine | **uniquement** `run-<lineId>-<date>-<shiftId>` (pour `same_presence`) ; jamais `line-*` ni `project-*`, afin que `cumulative_target` et les précédences `SEQUENTIAL` (portée `tag line-*`) ne comptent que les runs |

- Fenêtre des deux tâches = fenêtre du shift (début/fin fixes), `required=false`.
- Le run a `prize = quantité garantie × poids(priorité projet)` ; les opérateurs ont `prize = 0` et conservent préférences, pauses (`taskBreaks`) et disponibilités comme aujourd'hui.
- **Une seule classe** construit **et** décode ces ids (jamais de regex dispersée). Raison : la réponse Plan Core ne porte pas d'attributs (§2.1).
- À l'import, la machine d'un opérateur = machine du run : les machines choisies (rôle `machine-<needId>`) sont triées par id ; l'opérateur d'ordinal `i` est affecté à la machine d'indice `i ÷ operatorCount`.

### 3.3 Machines : deux régimes
- **Mode classique** (machine sans chaîne active) : inchangé, tâches obligatoires, capacité = max des opérateurs requis.
- **Mode chaîne** (machine présente dans au moins une chaîne active) : plus de tâches classiques pour elle ; sa ressource Plan Core a `capacity = Machine.capacity` (nombre de **runs simultanés**, défaut 1 ; laboratoire = 2) ; chaque run consomme 1. Le partage entre chaînes est donc arbitré par la capacité, sans paires interdites.
- **Alternatives** (D9) : un besoin liste N machines et un `machineCount` ; le run choisit via son sélecteur. Les opérateurs requis sont lus dans les `MachineShiftRequirement` des machines candidates, **identiques** pour toutes (sinon finding bloquant `ALTERNATIVE_MACHINES_PROFILE_MISMATCH`).
- **Créneau opérable** : un run n'est généré que si, pour **chaque besoin**, au moins `machineCount` machines candidates ont un `MachineShiftRequirement` actif ce jour-là et sur ce shift ; sinon avertissement `LINE_SHIFT_NOT_OPERABLE` (le run n'existe pas ce jour).
- **Indisponibilité machine** (L6) : une fenêtre qui chevauche même partiellement le shift rend la machine inutilisable pour le run de ce shift (granularité shift, assumée).

### 3.4 Dépendances (définitions exactes)
Notations : « créneau » = élément de la suite ordonnée de tous les (jour, shift) du site ; « décalage de k créneaux » = k positions plus tôt dans cette suite.

| Type | Sens pour la chaîne aval B vis-à-vis de l'amont A | Paramètres | Traduction |
|---|---|---|---|
| `SIMULTANEOUS` | B tourne au créneau t **seulement si** A tourne au même créneau t | — | précédence `START_START` lag 0, `Presence.IMPLIES`, run B(t) → run A(t) |
| `TEMPORAL` | B tourne au créneau t seulement si A tournait au créneau t−k | `shiftOffset` k ≥ 1 | `START_START` lag = k créneaux, `IMPLIES`, run B(t) → run A(t−k) ; si t−k hors horizon : B(t) interdit |
| `SEQUENTIAL` | **campagne** : toute la production de A est terminée avant que B démarre | `shiftOffset` (≥0, délai en créneaux) | contrainte `precedence` `FINISH_START`, `ALL_PAIRS`, portée `tag line-A` → `tag line-B`, `minLag` |
| `QUANTITY` | B ne tourne qu'une fois **Q unités** produites cumulées par A | `quantityThreshold` | `stock_balance` (mouvement `REQUIRE_LEVEL`) — **palier 3** |
| `CONDITIONAL` | B est **bloquée** tant que la condition est fausse | `conditionLabel`, `conditionSatisfied` | runs B non générés si faux |
| Conjonctive | plusieurs dépendances sur B = **ET** | — | une traduction par amont |

Le « OU » entre amonts est hors périmètre. Aide « ? » : *« Séquentielle = fabrication par campagne ; pour un flux continu, utilisez Simultanée, Décalée ou Quantité. »*

### 3.5 Quantités
- Quantité **garantie** d'un run (vue du solveur) = `ratePerShift × (vitesse minimale des machines candidates ÷ 100) × (rendement ÷ 100)`, arrondie à l'entier inférieur. Les vitesses sont portées par la liaison besoin–machine (`speedPercent`, défaut 100).
- Quantité **planifiée** (affichée) = recalculée à l'import avec la ou les machines réellement choisies (≥ garantie), puis diminuée de la perte de changement de série si L6.
- Le solveur n'est jamais optimiste : une cible atteinte par le solveur l'est aussi dans l'affichage.

### 3.6 Objectifs de production et commandes : `cumulative_target`
Contrainte générique (Plan Core, L0-B2) : sur les tâches de la portée, avec une quantité constante par tâche, `Σ q × présence(tâche débutée ≥ windowStart et terminée ≤ deadline)` doit atteindre `target` et ne pas dépasser `cap` (au moins l'un des deux). La force est celle de la contrainte : pour une **cible relaxable** et un **plafond dur**, Workforce déclare **deux contraintes** `cumulative_target` (l'une avec `target` en `RELAXABLE_WITH_AUTHORIZATION`, l'autre avec `cap` en `STRICTLY_REQUIRED`). L'écart en unités est la mesure de violation.
- **Commande** : une contrainte par commande de la chaîne, `target` = quantités cumulées des commandes dont l'échéance ≤ la sienne (ordre échéance puis priorité), `deadline` = fin du jour d'échéance dans le fuseau du site, relaxation `priority` = priorité de la commande (critique = dernière à être relâchée).
- **Objectif périodique** (cible/jour ou /semaine) : une contrainte par période de la chaîne (semaine = lundi-dimanche ; période partielle aux bords de l'horizon : cible proratisée à l'entier supérieur).
- **Plafond** `cap` : `Σ cibles de périodes + Σ commandes ouvertes de la chaîne` sur l'horizon → **évite la surproduction** de façon exacte (remplace tout `max_tasks_per_period`).
- Les dates de fin et retards **affichés** par commande sont calculés après résolution par une répartition échéance puis priorité (affichage uniquement ; le solveur a déjà protégé les échéances).

### 3.7 Objectifs de l'optimisation (ordre de priorité, jamais inversé par un profil)
1. Contraintes dures (compétences, repos, contrats, machines, cap de production, stocks max).
2. Tier −2 (relaxations) : échéances de commandes, par priorité de commande.
3. Tier −1 : objectifs périodiques de production (relaxables).
4. Tier 0 : `maximize_selected_value` (runs utiles, pondérés par la priorité du projet) — **plafonné par `cap`**.
5. Tiers suivants : équité, charge, heures supplémentaires, préférences, coûts selon le profil (L9).

### 3.8 Équipes
Chaque opérateur choisit une équipe (comportement actuel). Pour la production, un objectif souple supplémentaire pénalise qu'un même run soit servi par plusieurs équipes (poids du profil « préférences/équipes »). Aucune contrainte dure de chaîne entière.

### 3.9 Stocks (palier 3)
`stock_balance` par matière : stock initial, livraisons (événements fixes), mouvements `PRODUCE` (fin de run, net rendement et perte), `CONSUME` (début de run), `REQUIRE_LEVEL` (lecture sans consommation), bornes `min` (dur) et `max` (dur). Le stock de produits finis d'une chaîne = matière implicite `OUT-<lineId>`.

---

## 4. Domaine production et répartition APS / Workforce

### 4.1 Qui possède quoi
| Service | Données | Écrans |
|---|---|---|
| **APS** (`04-plan/03-aps`) | `Project`, `ProductionLine` (avec besoins machines, machines des besoins, dépendances, shifts autorisés), `ProductionOrder`, `Material`, `MaterialDelivery`, `LineMaterialFlow`, `SetupMatrixEntry`, `ProductionActual` | Démarrage (checklist), Projets, Chaînes, Commandes, Matières & stocks, Changements de série, Import CSV |
| **Workforce** (`04-plan/01-workforce`) | `Machine` (+ capacité), `MachineUnavailability`, `Team` (+ projet d'origine), `OptimizationProfile`, `ProductionEvent`, `ScheduleLineRun`, `ScheduleOrderAllocation`, `Schedule` (+ production, + stratégie) ; tout le personnel existant | Planning (onglets Production/Machines/Dépendances/Stocks), Événements & scénarios, Stratégies, Tableau de bord production, Équipements |
| **Plan Core** | contraintes génériques `same_presence`, `cumulative_target`, `stock_balance` | — |

Règle : **une donnée a un seul propriétaire**. Workforce ne recopie jamais les chaînes/commandes/matières : il lit un **instantané** d'APS à chaque génération (§4.4) et ne stocke dans ses résultats que des identifiants et des libellés de capture.

### 4.2 Références entre services (D12)
- APS référence des objets Workforce par **identifiant** (`siteId`, `machineId`, `skillId`, `shiftTemplateId`) avec des **libellés de capture** (`siteCode`, `machineCode`, `machineName`, `skillName`, `shiftName`) rafraîchis à chaque enregistrement. Pas de clé étrangère entre bases.
- À l'enregistrement, APS **valide** chaque référence auprès de Workforce (existence, tenant, actif, même site) via `WorkforceReferenceFeignService` (clients des API existantes `SiteServiceApi`, `MachineServiceApi`, `SkillServiceApi`, `ShiftTemplateServiceApi`).
- Workforce référence des objets APS par identifiant + libellé de capture (`lineId`/`lineCode`, `orderId`/`orderReference`, `projectId`/`projectName`).
- **Re-validation à la génération** : le préflight de Workforce contrôle l'instantané (machine supprimée, shift désactivé, site différent…) → finding bloquant `PRODUCTION_REFERENCE_BROKEN` avec l'objet fautif.
- Désactivation d'une machine côté Workforce : si une chaîne active l'utilise (endpoint APS d'usage, L1A-B5), l'utilisateur est averti avant confirmation.

### 4.3 Entités APS
Toutes : `AuditableEntity<Long>`, `ITenantAssignable`, séquence dédiée, `active` (suppression **logique**), code généré (`CodeAssignableTenantService`), calquées sur `Machine.java` de Workforce. **Pas de migration** : le projet n'est pas en production, le schéma est libre.

| Entité | Code | Champs (* obligatoire) | Règles |
|---|---|---|---|
| `Project` | `PRJ` | siteId* (+ siteCode, siteName), name*, description, `priority`* (`ProductionPriority` : CRITICAL, HIGH, NORMAL, LOW), dueDate, color (`#RRGGBB`), active | nom unique par (tenant, site) |
| `ProductionLine` | `LIN` | project*, siteId* (+ libellés), name*, outputLabel, unit (déf. « pièce »), `ratePerShift`* (>0), `targetQuantity`, `targetPeriod` (`TargetPeriod` : DAY/WEEK), `yieldPercent` (1-100, déf. 100), `setupClass`, `supervisorSkillId` (+ libellé) + `supervisorMinLevel` (1-5), `allowedShiftIds` (vide = tous), active | site = site du projet ; `targetQuantity` et `targetPeriod` vont ensemble ; shifts du même site |
| besoin machine (collection de `ProductionLine`) | — | `label`*, `machineCount`* (≥1) ; ses machines : `needLabel`*, `machineId`* (+ code, nom), `speedPercent` (1-200, déf. 100) | libellé unique par chaîne ; `machineCount ≤` nombre de machines du besoin ; D9 ; une machine peut servir plusieurs chaînes. Stockage à plat (deux collections reliées par le libellé), cohérent avec les collections existantes (`skillNeeds`) |
| dépendance (collection de `ProductionLine`) | — | `upstreamLineId`* (+ code, nom), `type`* (`LineDependencyType`), `shiftOffset`, `quantityThreshold`, `conditionLabel`, `conditionSatisfied` | même site ; pas d'auto-dépendance ; **pas de cycle** ; unique (amont, type) ; paramètres selon §3.4 |
| `ProductionOrder` | `ORD` | reference*, project*, line*, quantity* (>0), dueDate*, priority* (déf. projet), splitAllowed (déf. oui), minLotSize, status (PLANNED, IN_PROGRESS, DONE, CANCELLED) | `minLotSize ≤ quantity` ; chaîne du projet |
| `Material` | `MAT` | siteId*, name*, `kind`* (RAW, COMPONENT, CONSUMABLE), unit*, initialStock*, minStock, maxStock, lossPercent (0-100), active | `min ≤ initial ≤ max` |
| `MaterialDelivery` | — | reference* (import idempotent), material*, deliveryDate*, shiftTemplateId, quantity*, status (EXPECTED, DELAYED, RECEIVED), delayHours | date ≥ début d'horizon pour compter |
| `LineMaterialFlow` | — | line*, material*, `direction`* (INPUT/OUTPUT), quantityPerRun* | un composant n'a qu'une chaîne OUTPUT |
| `SetupMatrixEntry` | — | siteId*, fromClass*, toClass*, setupMinutes* | unique (site, de, vers) |
| `ProductionActual` | — | line*, workDate*, shiftTemplateId*, producedQuantity*, scrapQuantity, comment | unique (chaîne, jour, shift) |

### 4.4 Entités et champs Workforce
| Élément | Champs | Règles |
|---|---|---|
| `Machine` (existant) | + `capacity` (≥1, déf. 1) | nombre de productions simultanées (mode chaîne, §3.3) |
| `MachineUnavailability` | machine*, startDateTime*, endDateTime*, `kind`* (MAINTENANCE_PLANNED, BREAKDOWN, OTHER), comment, active | fin > début |
| `Team` (existant) | + `homeProjectId` (nullable, id APS) | repère les prêts entre projets |
| `OptimizationProfile` (`PRF`) | name*, **9 poids 0-10** : deadlines, targets, machineUse, skillUse, workloadBalance, overtime, setups, preferences, cost ; isDefault | un seul défaut par tenant |
| `ProductionEvent` (`EVT`) | schedule*, `type`*, occurredAt*, références (employé/machine/livraison/commande/équipe/chaîne), durationHours, quantity, comment, status (DRAFT, APPLIED) | selon type (L10) |
| `Schedule` (existant) | + `includeProduction` (booléen, déf. faux), + `optimizationProfile` (nullable) | `includeProduction` est choisi à la création (§L3-F1) |
| `ScheduleLineRun` | schedule*, lineId*, lineCode, projectId, workDate*, shiftTemplate*, guaranteedQuantity, plannedQuantity, `origin` (SOLVER/LOCKED/FORCED), blockedReason | produit à l'import |
| `ScheduleOrderAllocation` | schedule*, orderId*, orderReference, lineRun*, quantity, plannedCompletion, lateDays | calculé après résolution |

### 4.5 Contrat de lecture APS → Workforce (instantané)
`GET /api/v1/private/production-model?siteId=<id>` (APS) renvoie `ProductionModelDto` : `{ version, generatedAt, siteId, projects[], lines[] (avec besoins, machines des besoins, dépendances, shifts autorisés, responsable), orders[] (ouvertes), materials[], deliveries[], flows[], setupMatrix[], actuals[] }`, **entièrement dénormalisé et cohérent** (une seule transaction de lecture). `GET /api/v1/private/production-model/summary?siteId=` renvoie les compteurs (`activeLines`, `openOrders`, `version`) pour l'écran de création d'un planning. Le DTO et l'interface d'API de l'instantané vivent dans `02-aps-shared` (côté APS) ; Workforce en garde une **copie locale minimale** (D13, aucune dépendance Maven) et la consomme par son client Feign. Workforce garde l'instantané utilisé dans le planning (pour reproductibilité) sous forme de métadonnées légères : `version` et `generatedAt` stockés sur le `Schedule`.

---

## 5. Conventions

### 5.1 Backend
- **Couches APS** (`04-plan/03-aps`) : `01-aps-jpa` (`model`, `repository`, `schema/Schema*ConstantName`), `02-aps-shared` (`dto/data`, `api/*ServiceApi`, `enums`), `03-aps-starter-parent` (`service`, `mapper`, `controller`, `remote`). **Couches Workforce** : inchangées (`01-workforce-jpa`, `02-workforce-shared`, `03-workforce-starter-parent`).
- **Patron** : `MachineService` de Workforce (`CodeAssignableTenantService`, `@InjectCodeGen`, `@InjectRepository`, `prepareReferences`, `initCodeGenerator`, `delete` = désactivation, `deleteBatch`) et `MachineController` (`MappedCrudTenantController`, `@InjectMapperAndService`, `/api/v1/private/<entité>`), recopiés dans APS après assainissement du squelette. Collections imbriquées : `@ElementCollection` + `@Embeddable` (patron `MachineShiftRequirement.skillNeeds` / `CoverageSkillNeed`, mappé par MapStruct) ; objets liés de façon légère par un DTO « min » + mapper dédié (patron `EmployeeMinDto` / `EmployeeMinMapper`).
- **Endpoints APS** : `/project`, `/production-line`, `/production-order`, `/material`, `/setup-matrix-entry`, `/production-actual`, `/production-model` (lecture, §4.5). **Endpoints Workforce** : `/machine-unavailability`, `/optimization-profile`, `/production-event` ; vues de lecture de planning dans `ScheduleServiceApi`.
- **Appels entre services** (Feign, `FeignConfig` existante, couche anti-corruption D13) : Workforce → APS : `remote/aps/ApsProductionFeignService` + DTO d'instantané locaux ; APS → Workforce : `remote/workforce/Workforce<Objet>FeignService` + `Workforce<Objet>Ref` (site : fait en L1A-B1 ; machines, compétences, shifts : L1A-B2) regroupés dans `WorkforceReferenceService` (validation + libellés). Noms de service Feign `aps-service` et `workforce-service` (H6).
- **Robustesse** : délai d'attente court et erreur typée `ApsUnavailableException` côté Workforce (→ finding `APS_UNAVAILABLE`) ; côté APS, si Workforce est injoignable à l'enregistrement : refus clair (« Impossible de valider le site/la machine… »), jamais d'enregistrement non validé.
- **Messages d'erreur** : `BadRequestException` clair et actionnable (ex. « The dependency would create a cycle: A4 → A2 → A4. »).
- **Critères** : `@Criteria` sur les champs filtrables.
- **Découpage du code neuf côté Workforce (anti-classe monolithique)** — appelées depuis `PlanningRequestBuilder` / `ScheduleService` / `ScheduleVerifier`, qui ne reçoivent que des appels : `ProductionModelClient` (lecture/cache de l'instantané pour une génération), `ProductionTaskIds`, `ProductionRequestBuilder`, `LineDependencyMapper`, `ProductionResultImporter`, `ProductionMetricsCalculator`, `ProductionVerifier`, `ProductionPreflight`.
- **Compatibilité Plan Core** : avant d'envoyer un planning avec production, appeler `planJobs.getCapabilities()` et vérifier la présence des types de contrainte utilisés ; sinon finding **bloquant** `PLAN_CORE_TOO_OLD` (livraison ordonnée : Plan Core, puis APS, puis Workforce).

### 5.2 Interface (à respecter pour tout écran, dans APS comme dans Workforce)
Les écrans neufs **imitent** `views/machines/*`, `views/coverage/*`, `views/teams/*` de Workforce ; dans APS, mêmes noms avec le préfixe `Aps` (`ApsFieldHelp`, `ApsDialogLayout`, `ApsDialogTabs`, `ApsEnumTag`, `ApsCardIcons`…) et routes `aps/<slug>`.

| Élément | Règle |
|---|---|
| Liste | `XxxView extends AbstractPaginatedView<XxxDto>` ; `@SpringComponent @RouteScope @Route(value="workforce/<slug>", layout=WorkforceMainLayout.class) @PermitAll` ; `fetchPage`, `fetchFilteredPage`, `fetchCriteriaMetadata` (`WorkforceCriteriaSupport`). |
| Client Feign | un `XxxFeignService` par entité dans `04-workforce-starter-ui/.../plan/feign/workforce/` (patron `MachineFeignService`). |
| Carte | `XxxCard extends BaseCard`, classe `workforce-entity-card` ; titre = nom ; `WorkforceCardContent.detail` ; statut `WorkforceEnumTag` ; action « modifier » `WorkforceCardActions.icon(VaadinIcon.EDIT, "workforce.card.action.edit.tooltip", …)` — **tooltip sur toute icône-bouton**. |
| Dialogue | `XxxFormDialog extends AbstractEditionDialog` ; `WorkforceDialogLayout.size(this, WIDTH_M)` (≤ 6 champs) ou `WIDTH_L` (onglets via `WorkforceDialogTabs`) ; `responsiveForm()` ; code en lecture seule ; « Actif » en dernier. |
| Aide « ? » | `WorkforceFieldHelp.of(champ, I18n.t("<entité>.help.<champ>"))` sur **tout champ métier non trivial**. |
| Validation | champs `*` ; `<entité>.error.required` ; erreurs serveur via `append(...)` ; notifications `AppNotifications`. |
| Libellés | `<entité>.field.*`, `<entité>.dialog.create|update|save`, `<entité>.help.*`, `<entité>.error.*`, `plan.workforce.nav.*` dans les **7 bundles** `resources/i18n/workforce/messages*.properties` (défaut + ar_SA, de_DE, en_US, es_ES, fr_FR, it_IT). |
| États vides | explication + bouton d'action (jamais une page blanche). |
| Ordre des champs | identité → paramètres métier → avancé → « Actif ». |
| Sélecteurs | libellé « CODE — Nom » ; chargement des références avec repli d'erreur (`loadSites` de `MachineFormDialog`). |
| Vocabulaire | « Chaîne », « Production du shift » (= run), « Commande », « Stratégie », « Besoin machine ». Glossaire dans l'aide du tableau de bord. |

### 5.3 Menus de navigation (revus)
**Workforce** — actuel : *Dashboard*, *Mon planning*, sections Planning / Personnel / **Configuration (10 entrées mélangées)**. Les **routes existantes ne changent pas** ; seuls regroupement et libellés évoluent (`WorkforceNavRegistry`, `WorkforceSection`, clés `plan.workforce.section.*`). **Une entrée dont l'écran n'est pas encore livré affiche un écran provisoire** (`WorkforcePlaceholderView` côté Workforce, `ApsPlaceholderView` côté APS : une seule classe par application, un alias de route et une ligne de table par écran à retirer quand l'écran réel arrive) ; aucun lien mort.

```
Workforce
  Dashboard / Mon planning            (inchangés, plats)
  ▾ Planning      Plannings · Archives · Événements & scénarios (L10) · Tableau de bord production (L11)
                  · Stratégies d'optimisation (L9)
  ▾ Personnel     (inchangé) Employés · Équipes · Contrats · Disponibilités
  ▾ Équipements   (VaadinIcon.COG) Machines · Opérateurs par machine (ex-« Besoins machine par shift »)
                  · Maintenance & pannes (L6)
  ▾ Configuration (allégée) Sites · Postes · Compétences · Qualifications · Shifts
                  · Besoins par poste (mode classique) · Jeux de règles
APS  (nouvelle application, son propre registre de navigation `ApsNavRegistry`, clé de module « aps »)
  Démarrage (plat)                    checklist ① Projets ② Chaînes ③ Dépendances ④ Commandes ⑤ Matières
  ▾ Production    (VaadinIcon.FACTORY) Projets (L2) · Chaînes (L2) · Commandes (L4) · Matières & stocks (L5)
  ▾ Configuration Changements de série (L6) · Import (L13) · Profil
```
- L'accordéon existant (`CollapsibleNavSection`, ouverture selon la page) est conservé dans les deux applications.
- Les entrées APS sont toujours visibles ; « Démarrage » affiche la checklist tant que la configuration est incomplète.
- Navigation entre applications : liens explicites (ex. depuis une chaîne vers « Opérateurs par machine » de Workforce ; depuis un planning vers la chaîne dans APS), via le mécanisme de modules de la plateforme (`common.nav.module.*`, à confirmer en L2A-F0).

---

## 6. Paliers et ordre d'exécution

| Palier | Lots | Condition de passage (go/no-go) |
|---|---|---|
| **1 — Preuve** | L0 → L1 (A et W) → L2 (A et W) → L3 | S1 correct ; temps de résolution S1 acceptable ; banc S2 mesuré (si trop lent : L12 devient prérequis du palier 2) |
| **2 — Pilotage** | L4 → L10 → L9 → L11 → L13 | commandes protégées sur S2 ; stress test « lundi matin » : 3 scénarios comparables ; données saisissables par import |
| **3 — Réalisme** | L5 → L6 → L7 → L8 (+ L12 si requis) | stocks et dépendances `QUANTITY` ; pannes ; changements de série (si spike L6-B0 favorable) |

---

## 7. Lots

**Répartition par service (D11)** — sauf mention contraire, un lot s'exécute ainsi : **APS** = entités, API, écrans et import de production (projets, chaînes, dépendances, commandes, matières/livraisons/flux, matrice de série, réalisations) ; **Workforce** = construction de la requête, import des résultats, vérification, préflight, métriques, vues de planning, événements, stratégies, indisponibilités machine, capacité, équipe d'origine ; **Plan Core** = contraintes génériques. Chaque story APS (modèle, écran) a sa contrepartie Workforce « consommer l'instantané » (builder, préflight). Les écrans APS sont décrits avec leur route `aps/...`, les écrans Workforce avec `workforce/...`.

### L0 — Contraintes Plan Core et banc de charge (P0) — **implémenté, à exécuter**
*Aucun frontend. Dépôt : `02-wams-core/08-plan-core`. Statut : code et jeux d'essai écrits ; **rien n'a été compilé ni exécuté** (consigne `AGENTS.md`). Les valeurs attendues des exemples sont déduites par raisonnement et restent à confirmer à la première exécution.*

- **L0-B1 (X) — `same_presence` (fait).** Les contributeurs sont des beans Spring découverts automatiquement (registres construits à partir des collections de beans) : aucun enregistrement manuel. Params `{ groupByTagPrefix }` (même convention que `same_resource`) ; groupes = tâches partageant la même valeur de tag parmi celles commençant par le préfixe ; tout-ou-rien. Fichiers : `02-plan-shared/.../request/params/SamePresenceParams.java` ; `03-plan-starter-parent/.../solver/family/SamePresenceFamily.java` (HARD et RELAXABLE, vérificateur indépendant) ; `.../solver/cpsat/contrib/SamePresenceContributor.java` ; clé `plan.constraint.same_presence.description` dans les 7 bundles `04-plan-starter-ui/.../i18n/plan/messages*.properties`. Timefold : aucun contributeur → rejet par la matrice dérivée (à vérifier au premier essai : code `ENGINE_UNSUPPORTED_*`).
- **L0-B2 (X) — `cumulative_target` (fait).** Params `{ quantityPerTask, target?, cap?, windowStart?, deadline? }` ; HARD, SOFT et RELAXABLE ; mesure = unités manquantes (cible) ou en excès (plafond) ; tâches « dans la fenêtre » : constantes si leur domaine est entièrement dedans, ignorées si elles ne peuvent jamais l'être, sinon réifiées. Fichiers : `CumulativeTargetParams.java`, `CumulativeTargetFamily.java` (codes `CUMULATIVE_TARGET_NOT_MET` / `CUMULATIVE_CAP_EXCEEDED`), `CumulativeTargetContributor.java`, clé de description dans les 7 bundles.
- **L0-B3 (X) — Exemples (fait).** `examples/g15-line-runs.json` (runs + opérateurs, `same_presence`, dépendance simultanée C←A,B ; attendu : 7 runs et 7 opérateurs, valeur totale 160) et `examples/g16-order-targets.json` (deux lignes sur une machine bloquée un shift, cibles relaxables de priorités 5 et 0, plafond dur de 200 sur X ; attendu : X 2 runs, Y 1 run, relaxations `target-X` = 100 et `target-Y` = 200). Lignes G15/G16 ajoutées à `examples/README.md` ; scénarios ajoutés à `smoke-test.ps1` et `smoke-test.sh` (rejet Timefold inclus).
- **L0-B4 (O) — Banc de charge (générateur fait, mesures à faire).** `examples/bench/generate-factory.js` (options `--days --lines --machines --employees --tick --seed --time --out`) ; sortie par défaut vérifiée : **1 260 runs + 3 780 tâches opérateur = 5 040 tâches, 165 ressources, 61 contraintes, ≈ 113 000 candidats employé**. La première estimation du plan (≈ 11 000 tâches) était trop haute. Procédure, seuils, tableau de résultats et arbre de décision : `docs/operations/factory-benchmark.md`. **Seuils** : première solution ≤ 60 s, solution acceptable ≤ 5 min (à confirmer par le métier) ; le banc ne modélise ni équipes, ni pauses, ni repos : marge ×2.
- **À faire pour clore le lot (par l'humain)** : compiler Plan Core, lancer `./smoke-test.ps1 -Scenario g15` puis `g16` et `./smoke-test.ps1 -Engine timefold` (rejets), exécuter le banc, remplir le tableau de `factory-benchmark.md`, consigner la décision go/no-go palier 1.
- **Livrable vérifiable :** g15 et g16 conformes ; mesures du banc consignées ; décision go/no-go signée.

---

### L1 — Fondations : APS (domaine production) et ponts Workforce (P1)

#### L1A — APS, backend
- **L1A-B0 (X) — Assainir le squelette APS (fait, non compilé).** `03-aps` est une copie renommée du modèle EDYRA (`Student*`). Supprimer : entités `Student`, `StudentFile`, `StudentLinkedFile`, repositories, DTO, mappers, services (`StudentService`, `StudentFileService`, `StudentImageService`, `StudentMultiFileService`), contrôleurs, constantes de schéma propres à `Student`, propriété `plan.aps.enrollment.capacity.warning-threshold-percent`, et côté UI `StudentFeignService` et le package `views/academic/student`. **Conserver** `Annex`, `ApiPermission`, `AppNextCode`, `config`, `async`, `quartz`, `security`, `exception`, `ApiExtractorService`, `NextCodeService`, les composants communs `Aps*` de l'UI. Lever H6 : nom de service Feign (`aps-service`), port, `application.properties`. *Critère :* plus aucune référence à `Student` dans le code. **Résultat (2026-12-21)** : 39 fichiers Java `Student*` supprimés (jpa 5, shared 10, starter 15, UI 9) ; `ApsMainView` (raccourci étudiants retiré), `ApsMainLayout` (cas particulier fiche étudiant retiré) et `ApsNavRegistry` (entrée étudiants retirée) corrigés ; dépendance `itextpdf` (PDF fiche étudiant, AGPL) retirée du pom de l'UI APS ; propriété `plan.aps.enrollment...` retirée. **Laissés volontairement** (inertes, hors périmètre) : constantes `Schema*ConstantName` héritées d'EDYRA, styles SCSS `student-*`, clés i18n EDYRA (≈ 5 700 lignes par langue) et le reste du menu scolaire de `ApsNavRegistry`, qui sera réécrit en L2A-F0. **Nom de service Feign confirmé : `aps-service`** (déjà utilisé par `AnnexFeignService`).
- **L1A-B1 (X) — Projets (fait, non compilé).** `Project` + CRUD (patron `Machine*`). Validation : `siteId` valide chez Workforce (existence, actif) via `WorkforceReferenceService` / `WorkforceSiteFeignService` (`GET /api/v1/private/site/id/{id}`) avec libellés de capture ; nom unique par (tenant, site) ; couleur `#RRGGBB` ; désactivation refusée si des commandes ouvertes existent (L4). *Critère :* création/modification/désactivation via Swagger.
- **L1A-B2 (X) — Chaînes et besoins machines (fait, non compilé).** `ProductionLine` avec besoins, machines des besoins (`speedPercent`), shifts autorisés, responsable (§4.3). Validation : projet actif du même site ; machines, compétence et shifts valides chez Workforce et du même site ; `machineCount ≤` nombre de machines du besoin ; libellés de besoin uniques ; cadence > 0 ; rendement 1-100 ; `targetQuantity`/`targetPeriod` ensemble. Sauvegarde atomique du DTO imbriqué. *Critère :* une chaîne avec 2 besoins dont un à 2 machines alternatives ; une machine dans 2 chaînes. **Réalisation** : le site de la chaîne est toujours celui de son projet ; un besoin doit lister au moins `machineCount` machines (une chaîne sans aucun besoin reste enregistrable, le préflight la signale) ; unité par défaut « pièce » ; nom de chaîne unique par site ; les besoins sont stockés à plat (`machineNeeds[]` + `needMachines[]` reliés par le libellé du besoin, `shifts` : `allowedShifts[]`) ; clients Workforce locaux pour machine, compétence et shift (`WorkforceReferenceService`).
- **L1A-B3 (X) — Dépendances (fait, non compilé).** Collection de dépendances de la chaîne aval. Validation : pas d'auto-dépendance, **détection de cycle avec chemin dans le message**, unicité (amont, type), paramètres exigés selon le type (§3.4). *Critère :* C←{A,B} accepté ; boucle refusée avec chemin. **Réalisation** : dépendances stockées dans la chaîne aval (identifiant de l'amont + libellés de capture, rafraîchis quand l'amont est renommé) ; amont actif et du même site ; paramètres propres à chaque type, les autres sont effacés ; détection de cycle par `LineDependencyGraph` (logique pure, message « A → B → A ») ; **une chaîne ne peut pas être désactivée tant que des chaînes actives dépendent d'elle** (message listant ces chaînes).
- **L1A-B4 (X) — Instantané de lecture (fait, non compilé).** `ProductionModelDto`, `ApsProductionModelApi` (dans `02-aps-shared`), contrôleur `/production-model` et `/production-model/summary` (§4.5) ; lecture cohérente en une transaction ; exclut les chaînes/projets inactifs. *Critère :* après saisie de S1, l'instantané contient les 5 chaînes, leurs besoins et dépendances. **Réalisation** : `ProductionModelDto` (`contractVersion` 1, `generatedAt`, `dataVersion` = dernière modification + effectifs du site, projets et chaînes actifs), `summary` (compteurs), contrôleur `ProductionModelController` ; les listes de commandes, matières, etc. s'ajoutent avec leurs lots.
- **L1A-B5 (X) — Usage d'une machine (fait, non compilé).** `GET /api/v1/private/production-model/machine-usage?machineId=` (même contrôleur de lecture que l'instantané ; l'ancienne route `/production-line/usage` est abandonnée) : liste des chaînes actives qui l'utilisent (consommé par Workforce à la désactivation d'une machine).
- **L1A-B6 (X) — Jeu de démonstration APS (fait, non compilé).** Données de démonstration (profil `demo`) créées par un appel authentifié `POST /api/v1/private/production-demo/seed?scenario=S1|S2` (et non au démarrage, pour que les références Workforce soient validées comme toute sauvegarde) ; idempotent (un projet ou une chaîne du même nom est conservé). **S1** : 3 projets, 5 chaînes (C ← A et B simultanées, E ← C décalée d'un shift). **S2** : 8 projets, **19 chaînes** (les 15 de P1 à P4 + une par projet P5 à P8), 2 machines propres + 1 partagée par chaîne, dépendances décalées (la dépendance « quantité » du scénario est approchée par une dépendance temporelle tant que le modèle de stocks n'existe pas ; D2 attend le séchage de C3 : 2 shifts). Les objets Workforce sont retrouvés **par leur nom** (leurs codes sont générés) : site « Usine Démo », shifts « Matin », « Après-midi », « Nuit », machines « S1-A » à « S1-E » (S1) ou « S2-01 » à « S2-45 » (S2) ; si l'un manque, l'appel échoue en les listant. *Dépend de L1W-B5.*
- *Livrable vérifiable :* squelette assaini ; CRUD Swagger des projets et chaînes ; instantané lisible.

#### L1W — Workforce, backend
- **L1W-B1 (X) — Client APS (fait, non compilé).** Couche anti-corruption (D13, aucune dépendance Maven) : `remote/aps/ApsProductionFeignService` (routes `production-model` explicites), DTO d'instantané locaux et `ProductionModelClient` (délai d'attente, erreur typée `ApsUnavailableException`, instantané immuable pour une génération). *Critère :* appel de `summary` réussi depuis Workforce ; panne d'APS simulée → erreur typée.
- **L1W-B2 (X) — `Machine.capacity` (fait, non compilé).** Entité/DTO/mapper ; défaut 1 ; validation ≥ 1.
- **L1W-B3 (X) — `Team.homeProjectId` (fait, non compilé).** Entité/DTO/mapper (identifiant APS, nullable, sans clé étrangère).
- **L1W-B4 (X) — `Schedule.includeProduction` (fait, non compilé).** Booléen (défaut faux), DTO de création/lecture (`ScheduleCreateRequest`, `ScheduleDto`), conservé à la réoptimisation.
- **L1W-B5 (X) — Jeu de démonstration Workforce (fait, non compilé).** Seed idempotent (profil `demo`, appel authentifié) : **doit créer les noms attendus par le seed APS** — site « Usine Démo » ; shifts « Matin » 06-14, « Après-midi » 14-22, « Nuit » 22-06 ; machines « S1-A » à « S1-E » et « S2-01 » à « S2-45 » avec leurs `MachineShiftRequirement` (opérateurs et compétences) sur les trois shifts ; compétences, équipes et employés (S1 : une dizaine ; S2 : 120 employés, 10 équipes).
- **L1W-B6 (X) — Refus de désactivation d'une machine utilisée (fait, non compilé).** `MachineService.delete` consulte l'usage APS (L1A-B5) : si des chaînes actives l'utilisent, refus avec la liste (ou avertissement selon la décision à prendre avec le métier) ; si APS est injoignable, désactivation autorisée avec journal d'avertissement.
- *Livrable vérifiable :* Workforce lit le résumé d'APS ; capacité machine et projet d'origine enregistrables ; S1 Workforce chargé.

#### L1 — Frontend (clients uniquement ; écrans en L2)
- **L1A-F0 (X) — Clients Feign de l'UI APS (fait, non compilé)** (`04-aps-starter-ui/.../plan/feign/aps/`) : `ProjectFeignService`, `ProductionLineFeignService` (patron `MachineFeignService`) et clients de **lecture Workforce** (`.../plan/feign/workforce/` : sites, machines, compétences, shifts) ; clients et DTO minimaux locaux (D13, aucune dépendance Maven vers `workforce-shared`).
- **L1W-F0 (X) — Client Feign de l'UI Workforce (fait, non compilé)** vers APS (`.../plan/feign/aps/ProjectFeignService`) pour afficher le libellé du projet d'origine d'une équipe (L7).

---

### L2 — Interfaces de saisie et menus revus (P1)
Dépend de L1. Aides « ? » (`ApsFieldHelp` / `WorkforceFieldHelp`) sur tous les champs marqués ⓘ ; bundles i18n de chaque application (Workforce : 7 fichiers ; APS : fichiers présents `messages_*` + vérifier le fichier par défaut).

#### L2A — Application APS
- **L2A-F0 (X) — Mise en place de la navigation APS (fait, non compilé).** `ApsSection` : `PRODUCTION`, `CONFIGURATION` ; `ApsNavRegistry` (§5.3) ; retirer l'entrée « étudiants » ; page d'accueil « Démarrage » (checklist ① Projets ② Chaînes ③ Dépendances ④ Commandes ⑤ Matières, chaque pas avec coche, « Aller à » et « ? ») ; confirmer le mécanisme de liens entre applications. *Critère :* menu APS conforme ; aucune route orpheline.
- **L2A-F1 (X) — Écran « Projets » (fait, non compilé)** (`aps/projects` ; `ProjectView/Card/FormDialog`).
  - Carte : pastille de couleur + nom ; code ; priorité (`ApsEnumTag`) ; « Échéance 15/01/2026 » (rouge si dépassée) ; « 3 chaînes » ; actif/inactif ; action modifier (tooltip). Filtres : nom, priorité, actif.
  - Dialogue `WIDTH_M` : Site* · Code (ro) · Nom* · Priorité* ⓘ (« Détermine quel projet est servi en premier quand les ressources manquent ») · Échéance ⓘ (« Date limite globale ; chaque commande a la sienne ») · Couleur ⓘ (« Reconnaître le projet dans les plannings ») · Description · Actif. Le sélecteur de site lit Workforce (client L1A-F0).
  - Vide : « Aucun projet. Un projet regroupe des chaînes et porte leur priorité. » + « Créer un projet ».
- **L2A-F2 (X) — Écran « Chaînes » (fait, non compilé)** (`aps/production-lines`).
  - Carte : pastille projet + nom ; « 120 pièces / shift » ; « Cible : 2 000 / semaine » ; « 3 machines · 2 dépendances » ; « ← A2, A3 » ; état. Filtres : projet, nom, actif.
  - Dialogue `WIDTH_L`, **4 onglets** :
    1. *Général* : Site*, Projet*, Code (ro), Nom*, Produit/Unité ⓘ, Cadence par shift* ⓘ (« Quantité fabriquée quand la chaîne tourne un shift complet »), Cible + Période ⓘ, Rendement % ⓘ (« Part de bonnes pièces »), Actif.
    2. *Machines* : tableau de besoins (Libellé · Machines compatibles avec vitesse % · Nombre à mobiliser) ⓘ (« Plusieurs machines = alternatives ; elles doivent demander les mêmes opérateurs ; le moteur choisit la machine libre »). Rappel avec lien vers *Workforce › Opérateurs par machine*.
    3. *Dépendances* : tableau (Chaîne amont · Type ⓘ · Paramètre dynamique : décalage / seuil / condition + case « satisfaite »). Aide du type : les 5 types avec un exemple chacun (§3.4, dont « séquentielle = campagne »). Erreur de cycle en rouge sous le tableau. Rappel : « Plusieurs dépendances = toutes requises (ET) ».
    4. *Avancé* : Shifts autorisés ⓘ (vide = tous) · Classe de série ⓘ · Responsable requis (compétence + niveau) ⓘ.
  - « Enregistrer » inactif tant que les obligatoires manquent. Le séchage (peinture) se saisit comme dépendance `SEQUENTIAL` ou `TEMPORAL` avec décalage — exemple dans l'aide. Les listes de sites, machines, compétences et shifts viennent de Workforce ; en cas d'échec de chargement : message de repli et « Enregistrer » désactivé.

#### L2W — Application Workforce
- **L2W-F1 (X) — Menu Workforce revu (fait, non compilé)** (§5.3) : section `EQUIPMENT` dans `WorkforceSection` (+ clé `plan.workforce.section.equipment`) ; déplacement des machines et de « Opérateurs par machine » ; renommages « Opérateurs par machine » et « Besoins par poste (mode classique) » avec « ? » d'en-tête expliquant la différence. *Critère :* toutes les routes existantes fonctionnent ; la section active s'ouvre selon la page.
- **L2W-F2 (X) — Fiche machine** : champ « Capacité » ⓘ (« Nombre de productions simultanées ; 2 pour un laboratoire qui accepte deux essais à la fois ») et étiquette « Capacité N » sur la carte si > 1.
- *Livrable vérifiable :* S1 saisi **entièrement par les interfaces** (Workforce pour les machines/équipes, APS pour projets/chaînes/dépendances) ; menus éclatés ; chaque « ? » ouvre une explication ; libellés dans toutes les langues.

---

### L3 — Génération multi-chaînes (P1, cœur) — **backend et UI écrits, non compilés**
Dépend de L0, L1A, L1W. Workforce lit l'instantané APS (§4.5) ; aucune donnée de production n'est recopiée.

**Backend**
- **L3-B1 (X) — Runs et opérateurs.** `ProductionRequestBuilder` (appelé par `PlanningRequestBuilder.build` **uniquement** si `Schedule.includeProduction` est vrai ; instantané lu via `ProductionModelClient`, version et date conservées sur le `Schedule`) : créneaux opérables (§3.3), run et tâches opérateur (§3.2), ids via `ProductionTaskIds`, calendrier de fermetures, éligibilité employés/équipes **réutilisant** les méthodes existantes (`qualifies`, `eligibleForShift`, `teamHasEligibleMember`). *Critère :* mêmes entrées → mêmes ids.
- **L3-B2 (X) — Ressources.** Machines en mode chaîne avec `capacity = Machine.capacity` (§3.3) ; machines de chaîne **exclues** de la génération classique ; ressources équipe/employés inchangées (capacité équipe étendue aux opérateurs de chaîne).
- **L3-B3 (X) — Liens et dépendances.** Contrainte `same_presence` (préfixe `run-`) ; `LineDependencyMapper` traduit `SIMULTANEOUS`, `TEMPORAL`, `SEQUENTIAL`, `CONDITIONAL` (§3.4). `QUANTITY` accepté à la saisie, **refusé au préflight** tant que L5 n'est pas livré (finding bloquant explicite).
- **L3-B4 (X) — Objectifs.** Contraintes `cumulative_target` (objectif périodique + `cap`, §3.6) ; `maximize_selected_value` ; échéance de projet → `time_window` relaxable. Ordre des tiers §3.7.
- **L3-B5 (X) — Import.** `ProductionResultImporter` (appelé depuis la zone d'import de `ScheduleService`) : décodage via `ProductionTaskIds` ; persistance de `ScheduleLineRun` (quantité garantie et planifiée, §3.5) ; persistance des affectations opérateur avec machine déduite du run (§3.2) et équipe ; refus si une tâche opérateur est sélectionnée sans run.
- **L3-B6 (X) — Vérification indépendante (code écrit, non compilé).** `ProductionVerifier` appelé par `ScheduleVerifier` à l'import et à la validation : dépendances (`LINE_DEPENDENCY_VIOLATED`), capacité machine ≤ `Machine.capacity`, opérateurs d'un run complets (`RUN_UNDERSTAFFED`). Les machines de chaîne restent exclues de la vérification de couverture classique.
- **L3-B7 (X) — Préflight** (`ProductionPreflight`, catalogue §8) : findings bloquants et avertissements par chaîne ; références APS/Workforce, profils opérateurs, dépendances inactives/`QUANTITY`, shift non opérable, cible théorique, horizon > 28 jours. `APS_UNAVAILABLE` et `ENGINE_NOT_SUPPORTED` restent intégrés au préflight de `ScheduleService`. Code écrit, non compilé.
- **L3-B8 (X) — Compatibilité Plan Core.** Contrôle `getCapabilities()` : solver disponible, enforcement des contraintes et objectifs actifs supportés ; finding bloquant si l'endpoint est absent, inaccessible ou insuffisant. CP-SAT est exigé en mode chaîne ; Timefold et Auto sont bloqués avec un finding explicite.
- *Livrable vérifiable :* S1 généré : C jamais sans A et B au même shift ; E jamais sans C ; aucun employé en double ; capacités machines respectées ; un site sans chaîne produit **exactement** le planning actuel.

**Frontend**
- **L3-F1 (X) — Création/Options** : `ScheduleCreateDialog` interroge APS (`production-model/summary`) ; s'il existe des chaînes actives pour le site, affiche la case **« Inclure la production »** (cochée par défaut), le résumé des chaînes/commandes et l'aide « ? » ; si APS est injoignable, la case est désactivée avec un message. `ScheduleOptionsDialog` signale que CP-SAT est requis si Timefold ou Auto est sélectionné. Aucun autre champ de saisie.
- **L3-F2 (X) — Résultat minimal** : onglet **« Production »** dans `ScheduleView` : tableau Chaîne × Jour × Shift avec les runs actifs, les cases sans run et les findings bloquants ; le motif d'un blocage apparaît en tooltip. Les findings restent aussi visibles dans la liste de préflight.
- *Livrable vérifiable :* planning S1 créé et lu depuis l'interface.

---

### L4 — Commandes et retards (P2, palier 2)
Dépend de L3.

**Backend**
- **L4-B1 (X) — Commandes.** `ProductionOrder` + CRUD ; validation §4 ; échéance ≥ aujourd'hui à la création ; clôture logique.
- **L4-B2 (X) — Intégration au modèle.** Une contrainte `cumulative_target` par commande due dans l'horizon (§3.6), cible cumulée triée par échéance puis priorité ; les relaxations de commande (priorité 100 + rang de priorité) passent avant les cibles périodiques (priorité 0 à 5), avec les commandes critiques relâchées en dernier. Les commandes déjà échues sont optimisées jusqu'à la fin de l'horizon ; les commandes futures hors horizon n'augmentent pas le `cap`.
- **L4-B3 (X) — Répartition d'affichage.** Après résolution : quantité planifiée recalculée selon les machines choisies, puis répartie par échéance et priorité en respectant `splitAllowed`/`minLotSize` ; `ScheduleOrderAllocation` conserve les quantités, la fin prévue et le retard. Import refusé si l'instantané APS a changé depuis la génération.
- **L4-B4 (X) — Métriques et findings.** `ScheduleMetricsDto` : quantité planifiée/objectif par chaîne, retard par commande, surproduction. Les objectifs APS de l'instantané généré sont persistés par planning. Findings : `ORDER_LATE` (bloquant si CRITICAL, avertissement sinon), `TARGET_NOT_MET`, `OVERPRODUCTION` ; objets libellés via `FindingObjectLabeler`.
- *Livrable vérifiable :* en pénurie volontaire d'opérateurs qualifiés, seule la commande de plus faible priorité est en retard et un finding l'explique.

**Frontend**
- **L4-F1 (X) — Écran « Commandes »** (`aps/production-orders`). Carte : référence + pastille projet ; « 2 000 pièces · échéance 15/01 » ; priorité ; statut. Filtres : projet, statut, priorité, échéance. Dialogue `WIDTH_M` : Référence* · Projet* · Chaîne finale* (filtrée par projet) · Quantité* · Échéance* · Priorité ⓘ · Fractionnement autorisé ⓘ · Lot minimum ⓘ (visible si fractionnement) · Statut.
- **L4-F2 (X) — Onglet Production (enrichi)** : sous-vues *Chaînes · Commandes*. *Commandes* : Référence · Demandé · Planifié · Fin prévue · Retard (étiquette verte/orange/rouge). *Chaînes* : Cible · Planifié · Écart (barre), en conservant le détail des lancements par équipe. Bandeau de synthèse : commandes à l'heure, en retard et chaînes en surproduction.
- *Livrable vérifiable :* CMD-001…005 saisies ; retard prévisible lisible dans le planning.

---

### L10 — Événements, réalisations, replanification partielle, stress test (P1 en valeur ; palier 2)
Dépend de L3 (L6/L5 pour leurs types d'événements).

**Backend**
- **L10-B0 (X) — Lecture préalable (H4).** Points d'extension consignés : `reoptimize` prépare et soumet une requête depuis le planning courant ; `importResult` conserve/verifie les tâches verrouillées et limite les suppressions à la fenêtre ; les scénarios sont des jobs Plan Core associés au planning ; la publication valide et archive un snapshot versionné avec diff et notifications. Extension prévue : verrous sur les shifts commencés/validés et application d'un scénario par import puis publication.
- **L10-B1 (X) — Réalisations.** APS : `ProductionActual` + CRUD ; **règle** : un shift dont des réalisations existent ou qui a **commencé** à l'instant de l'événement est **verrouillé en entier** ; la quantité réalisée remplace la quantité planifiée dans les restes. Workforce conserve un instantané des réalisations à l'import, répartit les quantités réalisées entre commandes ouvertes par échéance puis priorité, et les inclut dans les objectifs et métriques.
- **L10-B2 (X) — Événements.** `ProductionEvent` + CRUD ; types : `EMPLOYEE_ABSENCE`, `MACHINE_BREAKDOWN`, `UNEXPECTED_MAINTENANCE`, `SUPPLIER_DELAY` (palier 3), `URGENT_ORDER`, `QUALITY_DEFECT`, `TARGET_MISSED`, `TEAM_UNAVAILABLE`. Validation par type, y compris la ligne APS et le site du planning.
- **L10-B3 (X) — Application.** Absence/équipe → blocs de disponibilité ; panne/maintenance → slots machine exclus ; retard fournisseur → slots de chaîne exclus ; commande urgente/défaut qualité → commande APS CRITICAL ; objectif non atteint → demande de rattrapage. L'application est idempotente et déclenche une réoptimisation partielle. Les shifts commencés, avec réalisations ou explicitement verrouillés sont conservés à l'import ; hors fenêtre, les affectations restent fixes ; `minimize_plan_changes` favorise la stabilité des autres affectations.
- **L10-B4 (X) — Scénarios comparés.** Les profils soumettent plusieurs jobs via les scénarios existants ; endpoint d'application limité aux jobs du planning et import d'un résultat faisable ; comparaison détaillée du coût estimé (contrats horaires actifs requis), des commandes en retard, du retard cumulé, des objectifs atteints et des changements d'affectation. La validation et la publication restent séparées afin de conserver l'audit de publication.
- **L10-B5 (X) — Jeu « lundi matin ».** Seed Workforce idempotent `POST /workforce-demo/seed/monday?scheduleId=…` (après S2) : CNC S2-01 arrêté 12 h, deux absences, commande critique à 48 h et équipe engagée ; la commande utilise une chaîne active dépendant du laboratoire partagé S2-45 (capacité 2), qui reste le goulot. Le retard fournisseur reste au palier 3.
- *Livrable vérifiable :* stress test : 3 scénarios comparables, aucun conflit de ressource, rapport d'impact par projet.

**Frontend**
- **L10-F1 (X) — Clients Feign** `ProductionEventFeignService` (UI Workforce) ; `ProductionActualFeignService` (UI APS, saisie dans l'écran Chaînes).
- **L10-F2 (X) — Écran « Événements & scénarios »** (`workforce/events`) : planning concerné (sélecteur) ; événements en cartes avec type, heure, résumé, statut et action de réoptimisation ; zone de résultats affichant l’état du job, le coût estimé, le nombre de commandes en retard et le retard cumulé.
- **L10-F3 (X) — Dialogue « Déclarer un événement »** `WIDTH_M` : Type* (icône et phrase d'exemple par type) ; champs dynamiques (machine + durée ; employé + période ; commande + quantité ; équipe + période…) ; sélecteurs d'employés, machines, équipes et chaînes filtrés sur le site ; date/heure ; commentaire. Les aides sont traduites dans les sept bundles Workforce.
- **L10-F4 (X) — « Replanifier »** (carte d'événement) → confirmation : les affectations antérieures, les shifts commencés et les affectations validées sont annoncés comme conservés ; l'utilisateur peut demander plusieurs scénarios et fixer leur temps maximal. Après la fin réussie de la replanification, l'UI ouvre le choix des profils avec le temps demandé prérempli ; le sélecteur de planning reste verrouillé pendant cette attente.
- **L10-F5 (X) — Comparaison** : tableau alimenté par l'API détaillée : scénario, coût estimé, commandes en retard, retard cumulé, objectifs atteints et changements d'affectation ; meilleures valeurs en gras ; application avec confirmation et import du résultat. Le flux de validation/publication audité reste séparé.
- **L10-F6 (X) — Saisie des réalisations** : dans l'écran Chaînes, action « Déclarer la production » (date, shift autorisé, quantité, rebut) ; les 20 réalisations récentes de la période sont affichées en direct dans l'onglet Production du planning, avec repli journalisé sur l'instantané Workforce si APS est indisponible.
- *Livrable vérifiable :* déclarer une panne, lancer 3 scénarios, appliquer le meilleur.

---

### L9 — Stratégies d'optimisation (P2, palier 2) — en cours
Dépend de L3.

**Backend**
- **L9-B1 (X) — Profils.** `OptimizationProfile` + CRUD ; 9 poids 0-10 ; un seul défaut ; trois profils prédéfinis (`BALANCED`, `DEADLINES_FIRST`, `COSTS_FIRST`). Le backend crée les presets à la demande ; les poids sont configurables.
- **L9-B2 (X) — Application.** Correspondance poids → objectifs **existants uniquement** : deadlines → `minimize_total_tardiness` pondéré par priorité ; targets → poids des relaxations périodiques ; machineUse → `minimize_idle` (ressources de capacité 1) ; setups → `minimize_setup` si une matrice est disponible ; cost → `minimize_resource_cost`. `overtime` pondère la contrainte souple dédiée qui pénalise les heures au-delà du minimum contractuel hebdomadaire, uniquement sur les semaines civiles complètes ; le maximum contractuel reste une contrainte stricte. Sans minimum hebdomadaire configuré, ce poids n'a pas d'effet. `skillUse` ne modifie pas un objectif distinct, `workloadBalance` reste au tier fixe 2 et `preferences` au tier fixe 1 ; leurs poids sont conservés sans effet profilé, conformément à la décision de garder les tiers 1-3 fixes. Les contraintes dures et les tiers 1-3 (§3.7) restent indépendants du profil. Aucun objectif de réduction des stocks. La compilation et la validation manuelle restent à faire.
- **L9-B3 (X) — Choix par planning.** `Schedule.optimizationProfile` (défaut du tenant), sélectionné à la création et modifiable en brouillon.
- *Livrable vérifiable :* changer de profil modifie visiblement l'arbitrage sans toucher aux obligations.

**Frontend**
- **L9-F1 (X) — Écran « Stratégies d'optimisation »** (`workforce/optimization-profiles`). Carte paginée/grille, étiquette « Par défaut », trois poids dominants ; dialogue `WIDTH_L` avec presets et neuf curseurs 0-10 en trois blocs. Les aides traduites indiquent explicitement que les poids `skillUse`, `workloadBalance` et `preferences` n'ont pas d'effet distinct à ce stade ; les règles obligatoires restent inchangées.
- **L9-F2 (X) — Choix** dans `ScheduleCreateDialog` et `ScheduleOptionsDialog` (ComboBox « Stratégie » + aide) ; le profil courant est affiché dans les métadonnées du planning.
- *Livrable vérifiable :* profil « Délais d'abord » créé et appliqué.

---

### L11 — Vues de pilotage (P2, palier 2)
Dépend de L3, L4.

**Backend**
- **L11-B1 (X) — Lectures agrégées** (`ScheduleServiceApi`) : `…/production/global`, `…/machines`, `…/employees`, `…/dependency-graph`, `…/dashboard`, calculées depuis `ScheduleLineRun`, affectations, allocations et métriques (`ProductionMetricsCalculator`). Code écrit ; compilation et validation manuelle en attente.
- **L11-B2 (X) — Coûts.** Coût estimé = heures normales + heures supplémentaires ; ventilé par projet. Les changements de série restent hors périmètre L6 ; les heures supplémentaires sont tarifées au taux de base faute de taux majoré disponible. Code écrit, non compilé.
- **L11-B3 (X) — Export.** Étendre l'export CSV de rapport existant (runs, commandes), avec coûts agrégés par projet. Code écrit, non compilé.
- *Livrable vérifiable :* chaque lecture est cohérente avec le planning S2.

**Frontend**
- **L11-F1 (X) — « Tableau de bord production »** (`workforce/production-dashboard`) : sélecteur de planning ; 4 cartes (Objectifs atteints %, Commandes en retard, Utilisation machines %, Coût estimé) ; tableau Projets (priorité, avancement, retard) ; liste d'alertes (findings triés, clic → objet) ; **checklist de démarrage** (① Projets ② Chaînes ③ Dépendances ④ Commandes ⑤ Matières, chaque pas avec coche, « Aller à » et « ? »). Le code est écrit ; tests manuels S2 en attente.
- **L11-F2 (X) — Onglets de `ScheduleView`** : conserver *Aperçu · Gantt · Tableaux · Affectations* ; ajouter **Production** (*Chaînes · Commandes · Stocks*), **Machines**, **Dépendances**.
  - *Gantt global* : ligne par chaîne groupée par projet (couleur), blocs = runs ; zones grisées = indisponibilités ; ⛔ = bloqué ; tooltip = quantité, machines, équipe (`ScheduleGanttModel/Chart`, `WorkforceUiPalette`).
  - *Machines* : grille machine × jour/shift colorée (libre / projet / maintenance / panne) + barre d'utilisation.
  - *Dépendances* : graphe en couches (profondeur topologique), nœud = chaîne (couleur projet, ✓/⛔), arête = dépendance (type en libellé, rouge si violée) ; clic nœud → runs dans le Gantt ; légende + « ? ». Implémenté en composants Vaadin avec liste des arêtes, pas en SVG.
- **L11-F3 (X) — Filtres communs** (projet, chaîne, machine, période) mémorisés avec `GanttPreferences`. Code écrit, non compilé.
- *Livrable vérifiable :* les 5 vues lisibles sur S2 sans export.

---

### L13 — Import CSV (P2, palier 2)
Dépend de L1, L4.

**État — implémentation terminée :** le code des trois stories est écrit après revue statique ; APS n'a pas été compilé et les validations manuelles restent à faire. L'import comprend les endpoints d'aperçu/application et de gabarits, le parseur CSV, l'écran `aps/production-import` et le socle minimal Matières/Livraisons. Décision confirmée par l'utilisateur : L5 pourra étendre ces modèles avec les flux et contraintes de stock. Les machines, compétences et shifts restent des références Workforce résolues par code, sans création ni modification côté import.

**Backend**
- **L13-B1 (X)** — (APS) `POST /<entité>/import` (projets, chaînes avec besoins et dépendances, commandes, matières, livraisons ; les machines, compétences et shifts sont **référencés par code** et validés chez Workforce) : fichier CSV UTF-8, séparateur `;`, en-têtes documentés ; **mode simulation** (validation sans enregistrement) puis **mode application** ; rapport par ligne (créé / modifié / refusé + motif) ; idempotent par code ou référence. Implémentation écrite, non compilée.
- **L13-B2 (X)** — Gabarits téléchargeables (une ligne d'exemple par fichier). Les cinq gabarits sont implémentés ; vérification manuelle en attente.
**Frontend**
- **L13-F1 (X) — Écran « Import »** (`aps/production-import`) : choix du type → téléchargement du gabarit ⓘ → dépôt du fichier (`ApsUploads`) → **aperçu de validation** (tableau coloré, compteurs) → bouton « Appliquer » (inactif tant qu'il reste des erreurs bloquantes). Écran et traductions implémentés, non compilés ; vérification Vaadin/Feign en attente.
- *Livrable vérifiable :* S2 importé depuis des CSV ; relance sans doublon.

**Priorités restantes**
1. **P0 — Compiler APS (par l'humain)** : `mvn -q -DskipTests compile` depuis `04-plan/03-aps`, puis corriger les erreurs remontées avant les essais fonctionnels.
2. **P1 — Valider l'import de bout en bout** : S1 puis S2 ; vérifier les cinq gabarits, l'absence d'écriture en aperçu, le refus atomique des fichiers avec erreurs, la création/mise à jour idempotente et les références/dépendances invalides.
3. **Suite de la feuille de route** : après validation de L13, fermer les validations du palier 2 et mesurer le banc S2 de L0-B4 pour trancher le déclencheur L12 ; si le palier 3 est engagé, suivre L5 → L6 (faire L6-B0 avant L6-B2) → L7 → L8. L12 devient prioritaire si le seuil de performance est dépassé.

---

### L5 — Matières, stocks, fournisseurs (P2, palier 3)
Dépend de L3 ; ajoute la contrainte Plan Core `stock_balance`.

**Backend**
- **L5-B0 (X) — Plan Core : `stock_balance`.** Params `{ stockId, initial, min?, max?, movements:[{taskScope, quantity, timing: START|END, kind: PRODUCE|CONSUME|REQUIRE_LEVEL}], supplies:[{at, quantity}] }`. À chaque instant d'événement : `initial + Σ supplies + Σ mouvements des tâches sélectionnées survenus` ∈ [min, max] ; `REQUIRE_LEVEL` lit sans consommer. Contributeur CP-SAT, vérificateur indépendant et exemple `g17-stock-balance.json` écrits ; compilation et exécution de l'exemple à faire.
- **L5-B1 (X) — Matières, livraisons, flux.** Entités, CRUD, validations APS et UI APS implémentés, compilés et validés.
- **L5-B2 (X) — Modèle.** DTOs distants et génération de `stock_balance` par matière : livraisons = `supplies` ; OUTPUT net du rendement et de la perte ; INPUT = `CONSUME` ; dépendance `QUANTITY` = `REQUIRE_LEVEL`. Réservations datées par planning, projet et matière persistées, saisissables dans la sous-vue Stocks et intégrées aux contraintes ; compilation et vérification métier confirmées.
- **L5-B3 (X) — Findings.** `STOCK_AT_MIN`, `RUN_WAITING_MATERIAL` (aucun run sur le shift, machine compatible disponible et stock au début du shift inférieur au besoin d'un run) et courbe de stock par shift. Findings dérivés persistés à l'ouverture du dashboard ; compilation et validation métier confirmées.
- *Livrable vérifiable :* retard de livraison de 24 h → runs consommateurs décalés ; stock dans [min, max].

**Frontend**
- **L5-F1 (X) — Clients Feign (UI APS)** `MaterialFeignService`, `MaterialDeliveryFeignService` compilés et validés.
- **L5-F2 (X) — Écran « Matières & stocks »** (`aps/materials`) : cartes/grille, stock initial avec mini-jauge, prochaine livraison, dialogue WIDTH_L (général, livraisons, utilisation en lecture seule) et CRUD des livraisons par actions à tooltip ; compilé et validé.
- **L5-F3 (X) — Dialogue de chaîne** : onglet **Matières** ajouté (Matière · Consomme/Produit · Quantité par run avec aide), compilé et validé.
- **L5-F4 (X) — Planning : sous-vue « Stocks »** : courbe par matière (SVG) avec bandes min/max, marqueurs de livraison et édition des réservations ; compilée et validée.
- *Livrable vérifiable :* saisie acier et composants électroniques, retard fournisseur simulé, courbe lue.

---

### L6 — Machines : maintenance, pannes, changements de série (P2, palier 3)
Dépend de L3 (la partie minimale « indisponibilités » est livrée avec L10).

**Backend**
- **L6-B0 (X) — Spike changements de série.** Décision utilisateur : conserver le modèle intégré CP-SAT, cohérent avec le `SetupCircuitModule` déjà disponible dans Plan Core. Workforce transmet `setupClass`/`SetupMatrix` et construit les runs avec `duration = shift − setup max`, début libre dans la fenêtre ; la quantité est proratisée au temps de production restant. Mini-exemple, performance et coût validés.
- **L6-B1 (X) — Indisponibilités.** `MachineUnavailability` avec CRUD REST tenant-scoped, client Feign et écran listant les périodes avec filtres machine/type/période. Événements appliqués et indisponibilités persistées alimentent `Resource.unavailable` ; compilation et replanification validées.
- **L6-B2 (X) — Changements de série.** `SetupMatrixEntry` + CRUD APS, matrice De × Vers et classes issues des chaînes ; le snapshot expose les transitions, consommées par le circuit CP-SAT. Compilation et solveur validés.
- **L6-B3 (X) — Préférence de machine principale** et ressources auxiliaires (capacité > 1). Les ressources de chaînes utilisent `Machine.capacity`; une préférence légère favorise la machine à la meilleure vitesse déclarée parmi les candidates disponibles (décision confirmée par l'utilisateur). Les tâches Workforce classiques gardent leurs créneaux opérateur ; validation confirmée.
- **L6-B4 (X) — Findings.** `MACHINE_BOTTLENECK` (> 90 % d'utilisation) et `RUN_REASSIGNED_AFTER_UNAVAILABILITY` (info) sont dérivés des créneaux, événements et périodes persistées, puis enregistrés à l'ouverture du dashboard ; compilation et validation confirmées.
- *Livrable vérifiable :* panne de 12 h → production réaffectée à la machine compatible ; laboratoire (capacité 2) jamais surchargé.

**Frontend**
- **L6-F1 (X) — Clients Feign** `MachineUnavailabilityFeignService` (UI Workforce), `SetupMatrixEntryFeignService` (UI APS), compilés et validés.
- **L6-F2 (X) — Machine** : `MachineFormDialog` en `WIDTH_L` à onglets *Général* et *Indisponibilités* ; action rapide « Déclarer une panne » = maintenant → +12 h modifiable. Carte : étiquette « Capacité N » si > 1. UI validée.
- **L6-F3 (X) — « Maintenance & pannes »** (`workforce/machine-unavailability`) : liste filtrable par machine, type et période ; maintenance bleue, panne rouge. UI validée.
- **L6-F4 (X) — « Changements de série »** (`aps/setup-matrix`) : matrice **De × Vers** en minutes, classes issues des chaînes, case vide = 0 et aide « ? » ; CRUD par la grille de transitions. UI validée.
- *Livrable vérifiable :* panne déclarée depuis l'écran machine et visible au calcul suivant.

---

### L7 — Personnel avancé (P2, palier 3)
Dépend de L3.

**Backend**
- **L7-B1 (X) — Responsable obligatoire.** Pour une chaîne avec `supervisorSkill` : une tâche opérateur supplémentaire par run, avec candidats filtrés par compétence, niveau, contrat et disponibilité ; le bundle `same_presence` rend le superviseur obligatoire dès que le run est sélectionné. L'import persiste l'affectation et contrôle le staffing ; `ProductionVerifier` revalide compétence, niveau et validité sur tout le shift. Compilation et validation confirmées par l'utilisateur.
- **L7-B2 (X) — Transferts.** Le dashboard compare le projet d'origine (`Team.homeProjectId`) de l'équipe affectée au projet du run de chaîne et persiste un finding INFO `EMPLOYEE_TRANSFERRED` par employé/date/shift, avec les projets d'origine et de destination. Les compétences minimales du projet d'origine sont garanties par construction : ses runs sélectionnés doivent être entièrement staffés. Compilation et validation confirmées par l'utilisateur.
- **L7-B3 (X) — Remplacements.** Aucun nouveau modèle ; finding INFO `EMPLOYEE_REPLACED` quand un remplaçant qualifié prend un poste laissé par un absent.
- **L7-B4 (X) — Machines interdites par employé.** Liste sur la fiche employé, appliquée par `forbidden_pair` à toute tâche qui chevauche.
- *Livrable vérifiable :* « 2 opérateurs de P1 transférés vers P4 pour une commande urgente » visible, P1 reste couvert.

**Frontend**
- **L7-F1 (X)** — Fiche équipe : « Projet d'origine » ⓘ. **L7-F2 (X)** — Fiche employé : « Machines interdites » ⓘ. **L7-F3 (X)** — Planning : pastille « Transféré » (tooltip de → vers) ; findings INFO filtrables.

---

### L8 — Qualité et coûts avancés (P3, palier 3)
**Backend** — **L8-B1 (X)** : marqueur de chaîne de contrôle qualité ; l'enregistrement d'un actual ouvre les dépendances `CONDITIONAL` aval. Les événements `QUALITY_DEFECT` de L10 restent le mécanisme de reprise. **L8-B2 (X)** : coûts détaillés (coût horaire employé/machine, coût de série calculé depuis les transitions de setup et prix matière optionnel).
**Frontend** — **L8-F1 (X)** : champs « Coût » avec aide sur machine et matière ; le tableau « Coût par projet » ventile main-d’œuvre, machine, réglage et matière. **L8-F2 (X)** : bascule manuelle de la condition depuis l'arête du graphe, avec confirmation.

---

### L12 — Fenêtres glissantes (conditionnel, selon L0-B4)
**Déclencheur :** le banc S2 dépasse le seuil. Si déclenché avant le palier 2, il devient prérequis de L4.
**Backend**
- **L12-B1 (X) — Découpage.** Fenêtres de 7 jours avec un pas de 5 jours (2 jours de recouvrement), résolues dans l'ordre ; chaque fenêtre est une soumission Plan Core distincte. Un horizon de 8 semaines produit 11 fenêtres.
- **L12-B2 (X) — Continuité.** Les affectations des deux jours communs sont renvoyées comme verrous ; les runs déjà présents dans le recouvrement doivent rester identiques. L'ouverture de chaque fenêtre reprend le stock APS initial, les livraisons reçues avant son début et les mouvements de matière des runs antérieurs ; les runs planifiés antérieurs sont aussi ajoutés aux réalisations de calcul pour déduire les cibles cumulatives. Les réservations antérieures au début d'une fenêtre ne sont pas réémises.
- **L12-B3 (X) — Agrégation.** Affectations et runs sont conservés sans doublons ; allocations, snapshots et résultats de production sont recalculés sur l'ensemble disponible. La vérification indépendante couvre les dates déjà planifiées jusqu'à la fin de la fenêtre courante.
**Frontend** — **L12-F1 (X)** : avancement « Fenêtre X/Y » sur la vue de génération ; option « Calcul par fenêtres » ⓘ dans `ScheduleOptionsDialog` (activée automatiquement au-delà de 28 jours).
- *Livrable vérifiable :* code implémenté ; validation par compilation et démonstration S2 sur 8 semaines sans conflit aux jonctions encore en attente.

---

## 7bis. Lots G — user stories issues de l'analyse concurrentielle

Source et justification (Ortems, Opcenter APS, Asprova ; points « non documenté » inclus) : `docs/plans/aps-competitive-gap.md`. Mêmes conventions que les lots L : (O) pas fait. Principe : Plan Core reste générique ; l'interprétation industrielle (explication, charge, chemin critique) est calculée **dans Workforce après résolution**. Sans option activée, comportement inchangé (D6). Ordre : G1 → G2 → G9 → G8 → G4 → G3 → G5/G6/G7/G10 (palier 2 pour G1, G2, G8, G9 ; palier 3 pour le reste).

### G1 — Explication des décisions et pegging (P1, palier 2)
Dépend de L3, L4, L10.
- **G1-S1 (en cours, compilation/tests des incréments précédents confirmés par validation humaine ; critères fonctionnels incomplets) — Expliquer un créneau sans run.** Le premier incrément ajoute « Pourquoi ? » dans les cases vides du Gantt de production, `GET …/{id}/explain/line` et un panneau alimenté par les findings de ligne, les pénuries matière recalculées et la disponibilité/capacité des machines candidates. Les lignes APS du snapshot sont affichées même sans run, avec leurs machines candidates et shifts autorisés. Les findings de besoin opérateur et de supervision sont associés à une date et un shift, y compris les warnings de supervision historiques ; les dépendances `CONDITIONAL` non satisfaites, `SIMULTANEOUS` sans run amont au même créneau et `TEMPORAL` sans aucun run amont dans le planning sont maintenant explicitées. Le plafond strict de demande est aussi recalculé à partir des cibles, commandes, actuals et événements `TARGET_MISSED` ; `CAP_REACHED` n'est présenté que si le cumul planifié a atteint ce plafond avant le créneau demandé. En l’absence de cause vérifiée, le panneau indique désormais explicitement que la faisabilité et la raison de non-sélection ne sont pas établies ; il ne prétend pas qu’un run était faisable. Le rejeu de faisabilité indépendant, les cas « possible mais non retenu » prouvés et les autres types de dépendance restent à couvrir.
  - Le panneau liste au moins une cause typée (`DEPENDENCY_NOT_MET`, `MACHINE_UNAVAILABLE`, `MACHINE_CAPACITY_FULL`, `NO_QUALIFIED_STAFF`, `STAFF_ABSENT`, `MATERIAL_SHORTAGE` après L5, `CAP_REACHED`, `LOWER_PRIORITY_PREFERRED`, `CONSTRAINT_RELAXED`) avec l'objet concerné.
  - Plusieurs causes : toutes listées, triées par impact.
  - Aucune cause de faisabilité : message « possible mais non retenu » avec la raison (prix inférieur, plafond atteint).
  - *Backend* : `ProductionExplainer` (Workforce), tests de faisabilité unitaires rejoués sur le modèle APS ; endpoints `…/explain/run|order|line`. *Frontend* : bouton « Pourquoi ? » + panneau latéral, tooltip sur l'icône.
- **G1-S2 (partiel ; compilation/tests précédents confirmés par validation humaine, incréments récents à valider) — Expliquer un retard de commande.** `GET …/{id}/explain/order` répartit les quantités planifiées entre commandes selon l'ordre d'allocation existant et affiche les runs, machines, équipes et une quote-part estimée des matières consommées/produites. Si une commande en retard reste partiellement couverte après qu'une commande de priorité inférieure mais d'échéance antérieure a reçu une allocation, le panneau ajoute `LOWER_PRIORITY_PREFERRED` et précise que la capacité a été répartie selon l'ordre d'échéance/priorité actuel. Pour les créneaux libres avant l'échéance, les blocages machine, matière, personnel enregistrés dans les findings, ainsi que les dépendances `CONDITIONAL` et `SIMULTANEOUS`, sont collectés. Cette cause d'allocation ne prouve pas qu'une autre solution était faisable ; la preuve causale, les autres types de dépendance et les causes absentes des findings restent incomplètes. Ne pas considérer la story comme terminée.
  - Chaîne de pegging commande → runs → machines → équipes (→ matières après L5) affichée.
  - Cause racine nommée ; l'action suggérée ne contredit aucune contrainte dure.
- **G1-S3 (O) — Explications vérifiables.** Lever la cause annoncée rend le run faisable (contrôle par le vérificateur indépendant) ; sinon l'explication est un défaut.
- *Livrable vérifiable :* S2 : chaque commande en retard et chaque créneau sans run a au moins une cause typée.

### G2 — Charge vs capacité, goulots, chemin critique (P1, palier 2) — en cours
Dépend de L3 ; complète L11 (ne remplace pas L6-B4).
- **G2-S1 (en cours) — Voir le goulot.** Premier incrément non encore validé : endpoint `…/production/machine-capacity-weeks` et onglet « Charge » affichent la charge/capacité machine agrégée par semaine et signalent la machine au taux d'utilisation maximal de chaque semaine. Cela ne démontre pas encore les pertes attribuables au goulot.
  - Charge et capacité par ressource et par semaine, **personnel par compétence inclus**.
  - Goulot désigné avec le nombre de runs ou d'unités perdus qu'il explique.
  - Bascule « capacité infinie » : même demande sans contraintes de ressources, écart de retard affiché par rapport au mode fini.
  - *Backend* : `BottleneckAnalyzer`. *Frontend* : onglet « Charge » du planning (histogramme, goulot surligné).
- **G2-S2 (O) — Chemin critique.**
  - Pour une commande : suite de runs dont un glissement d'un shift retarde la livraison, surlignée dans le graphe de dépendances (L11-F2).
  - Marge en shifts par chaîne ; marge 0 = critique.
  - *Backend* : `CriticalPathCalculator`.
- *Livrable vérifiable :* S2 : le laboratoire partagé (capacité 2) ressort comme goulot ; chemin critique de la commande « lundi matin » affiché.

### G3 — Direction de planification (P2, palier 3) — non livrable sans extension Plan Core
Dépend de L3.
- **G3-S0 (terminé — infaisable avec les objectifs actuels).** Plan Core expose notamment `minimize_makespan` (minimise le dernier achèvement), mais aucun objectif de minimisation d'avance / de dates de début. Un déplacement post-résolution des runs ne peut pas garantir les mêmes contraintes de personnel, ressources et présences ; il est donc écarté. Décision : ne pas exposer `AU_PLUS_TARD` ni `MIXTE` jusqu'à l'ajout d'un objectif générique vérifiable dans Plan Core.
- **G3-S1 (O) — Choisir la direction.** Option par planning `AU_PLUS_TOT` (défaut = comportement actuel) · `AU_PLUS_TARD` · `MIXTE` (goulot au plus tôt, amont en arrière, aval en avant).
  - Aucune régression avec la valeur par défaut.
  - En « au plus tard », aucun run non critique n'est avancé inutilement et toutes les échéances restent tenues.
  - *Frontend* : liste « Direction » avec « ? » — non implémentée, aucun choix non pris en charge n'est exposé.

### G4 — Ressources auxiliaires et option matières (P2, palier 3)
Dépend de L3 ; la partie matières dépend de L5 (amende L5 et L6-B3).
- **G4-S1 (O) — Outillage partagé.** Besoin « auxiliaire » par chaîne (libellé, nombre, candidats, finie ou optionnelle).
  - Deux chaînes demandant le même moule ne l'utilisent jamais sur le même shift.
  - Moule indisponible : run bloqué avec la cause `AUXILIARY_UNAVAILABLE` (visible via G1).
  - Propriétaires : besoin = APS ; capacité et indisponibilité = Workforce (type d'entité à trancher avant le lot).
- **G4-S2 (O) — Pénurie matière réglable.** Option par planning : `CONTRAINTE_DURE` · `SOUPLE` (le run passe, finding) · `IGNOREE` ; changer l'option change le résultat de façon lisible.

### G5 — Réglages avancés (P3, palier 3)
Dépend de **L6-B0** ; si le spike échoue, G5 se limite au repli post-résolution.
- **G5-S1 (O) — Matrice multi-attributs.** Réglage = f(attributs) avec agrégation `MAX` ou `SOMME` pondérée, en plus de la matrice classe × classe.
- **G5-S2 (O) — Changements cycliques forcés** (nettoyage tous les N runs ou X heures), exprimés par une contrainte générique existante ou étendue, sans logique de solveur dédiée.

### G6 — Clés de priorité explicites (P3, palier 3) — à valider par le PO
Dépend de L9.
- **G6-S1 (O) — Clés ordonnées.** Priorité de commande, échéance, priorité de projet alimentent le prix des runs et l'ordre de relaxation ; les tiers 1–3 (§3.7) restent fixes ; remplace l'opacité des poids sans effet de L9-B2. Valeur vs complexité à confirmer avant tout développement.

### G7 — Délais maximaux entre chaînes (P3, palier 3)
Dépend de L1A-B3.
- **G7-S1 (O) — `maxShiftOffset`.** Sur `TEMPORAL` et `SEQUENTIAL` : l'aval démarre au plus tard k créneaux après l'amont (séchage, péremption).
  - Violation signalée par le vérificateur indépendant et par le préflight si la configuration est impossible.
  - APS : champ + écran dépendances ; Workforce : traduction (`maxLag` Plan Core à vérifier, sinon contrainte générique à ajouter).

### G8 — What-if libre et scénarios persistants (P2, palier 2)
Dépend de L10-B4 et G1.
- **G8-S1 (O) — Simulation sans effet de bord.** *En tant que planificateur, je crée un scénario « +20 % de demande ».*
  - Ni APS ni le planning publié ne changent (`dataVersion` inchangée).
  - Modifications typées : demande, machine ajoutée/retirée, shift supplémentaire, heures supplémentaires, absences massives.
  - Appliquées sur une **copie** de la requête Plan Core.
- **G8-S2 (O) — Comparaison.** Par scénario : commandes en retard, retard cumulé, coût, goulot (G2), engagements déplacés, cause de l'écart (G1) ; réutilise L10-F5.
- *Frontend* : écran « Simulations », assistant « Que se passe-t-il si… ? ».

### G9 — Replanification pilotée et horizon gelé (P2, palier 2) — partiel
Dépend de L10-B3.
- **G9-S1 (partiel ; incrément récent à valider) — Replanifier un sous-ensemble.** La fenêtre de dates et les filtres projet, chaîne, machine, employé et commande sont proposés dans le dialogue ; les affectations hors sélection sont verrouillées avant la soumission. Le scope est transmis aux builds de validation et de soumission : les nouveaux runs de production sont filtrés par fenêtre et dimensions applicables, et les tâches existantes sont préservées pour que les verrous restent représentables. Le filtre commande cible les runs actuellement peggés à cette commande. L'isolation exacte des affectations Workforce et l'absence de changement hors sélection restent à vérifier sur S2 et à confronter à la métrique de stabilité G9-S3.
  - Aucune affectation hors sélection ne change (comparaison avant/après vide).
- **G9-S2 (partiel ; incrément récent à valider) — Horizon gelé de 48 h.** Les affectations qui commencent dans les 48 prochaines heures sont conservées verrouillées pendant une replanification ; une case de confirmation explicite permet de les inclure dans les changements futurs. L'API refuse désormais une demande utilisateur qui couvre des affectations déverrouillées dans cette fenêtre sans confirmation, avec un message localisé. Les replanifications automatiques déclenchées par un événement gardent l'horizon verrouillé sans être rejetées. Les affectations déjà commencées ou portant des actuals restent toujours verrouillées. La métrique et le rapport de stabilité G9-S3 restent à faire.
- **G9-S3 (O) — Stabilité.** Métrique « engagements déplacés » (avec `minimize_plan_changes`) et rapport avant/après avec la raison de chaque déplacement (G1).

### G10 — Vue consolidée multi-usines (P3, palier 3)
- **G10-S1 (O) — Lecture seule.** Agrégation de plusieurs plannings (charge, retards, prêts inter-sites) ; **aucune** optimisation inter-sites tant que le besoin n'est pas confirmé par le PO.

**Codes complémentaires (préflight et explications)** : `AUXILIARY_UNAVAILABLE`, `MAX_LAG_UNREACHABLE` (G7), `FROZEN_HORIZON_VIOLATION` (G9) ; à ajouter au catalogue §8 au moment du lot concerné.

**Décisions produit (prises en l'absence du PO)** : G3 garde `AU_PLUS_TOT` par défaut et n'expose `AU_PLUS_TARD`/`MIXTE` que si le spike démontre une implémentation générique vérifiable ; G4 utilise les machines Workforce de catégorie `AUXILIARY`, avec pénurie matière dure par défaut ; G5 agrège par `MAX` par défaut et n'autorise `SOMME` qu'avec poids explicites ; G6 conserve les tiers de relaxation et départage à l'intérieur d'un tier par priorité de commande, échéance, puis priorité de projet ; G8 simule sur une copie sans modifier le planning publié ; G9 gèle les 48 prochaines heures par défaut ; G10 reste une consolidation strictement en lecture seule. Détails et limites dans `aps-competitive-gap.md` §9.

---

## 8. Catalogue du préflight (mode chaîne)
| Code | Gravité | Condition |
|---|---|---|
| `LINE_WITHOUT_MACHINE_NEED` | bloquant | chaîne active sans besoin machine |
| `MACHINE_WITHOUT_OPERATOR_PROFILE` | bloquant | machine d'un besoin sans `MachineShiftRequirement` actif |
| `ALTERNATIVE_MACHINES_PROFILE_MISMATCH` | bloquant | alternatives d'un besoin à profils d'opérateurs différents (D9) |
| `DEPENDENCY_ON_INACTIVE_LINE` | bloquant | amont inactif |
| `QUANTITY_DEPENDENCY_MATERIAL_MISSING` | bloquant | dépendance `QUANTITY` sans sortie de matière amont identifiable |
| `PLAN_CORE_TOO_OLD` | bloquant | contrainte absente de `getCapabilities()` |
| `APS_UNAVAILABLE` | bloquant | `includeProduction` vrai et APS injoignable |
| `PRODUCTION_REFERENCE_BROKEN` | bloquant | l'instantané référence une machine, un shift, une compétence, une matière ou un site absent, inactif ou d'un autre site (objet fautif nommé) |
| `ENGINE_NOT_SUPPORTED` | bloquant | Timefold choisi en mode chaîne |
| `LINE_SHIFT_NOT_OPERABLE` | avertissement | créneau sans machines opérables |
| `TARGET_UNREACHABLE` | avertissement | cible > capacité maximale théorique de la période |
| `HORIZON_TOO_LONG` | bloquant | > 28 jours sans fenêtres glissantes (D8) |
| `SHARED_MATERIAL_WITHOUT_RESERVATION` | avertissement | matière consommée par plusieurs projets sans réservation par planning |

---

## 9. Définition de terminé (par lot) et vérification de bout en bout

**Définition de terminé d'un lot**
1. Tous les critères *Livrable vérifiable* du lot sont démontrés manuellement.
2. Backend : entités, DTO, mapper, service, contrôleur conformes au patron `Machine*` ; erreurs claires. Permissions et habilitations : **hors périmètre** (gérées par KMS) ; les écrans gardent seulement `@PermitAll` comme les écrans existants.
3. Frontend : écrans conformes à §5.2 ; **tooltip sur chaque icône-bouton** ; « ? » sur chaque champ non trivial ; 7 langues complètes, aucune clé orpheline.
4. Menu : routes existantes intactes ; aucune entrée sans écran.
5. Régression : un site sans chaîne se planifie comme avant.
6. L'étape se termine par la liste des fichiers modifiés et la commande de test que l'humain doit lancer (règle `AGENTS.md`).

**Vérification de bout en bout (palier 1, puis élargie à chaque palier)**
1. Charger S1 (seeds L1W-B5 puis L1A-B6) ou le saisir par les interfaces (L2A et L2W).
2. Créer un planning, lancer préflight puis génération (CP-SAT).
3. Contrôler : dépendances respectées, aucun conflit employé/machine, capacités machine respectées, quantités vs objectifs, runs bloqués expliqués.
4. Palier 2 : S2 importé (L13) ; commandes CMD-001…005 protégées par priorité ; stress test « lundi matin » → 3 scénarios comparés, meilleur appliqué, affectations passées inchangées.
5. Palier 3 : retard fournisseur décale les consommateurs ; stock dans [min, max] ; panne réaffectée ; transferts visibles.

## 10. Risques résiduels
- **Performance S2** : mesurée en L0-B4 ; mesures et repli L12 prévus.
- **Comportement du solveur sur `cumulative_target` relaxable** : validé par g16 avant toute dépendance du lot L4.
- **Granularité shift** : un décalage de « 2 h » devient 1 créneau ; une panne de 2 h neutralise la machine sur tout le shift ; documenté dans les « ? ».
- **Changements de série** : dépend du spike L6-B0, repli défini.
- **Pannes imprévues** : replanification, jamais prédiction.
- **Alternatives à profils différents** : refusées (D9) ; contournement = besoins séparés.
