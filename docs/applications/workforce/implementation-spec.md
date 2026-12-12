# PLAN Workforce — Spécification d'implémentation

**Version :** 0.1 (brouillon pour validation)
**Date :** 10 décembre 2026
**Référence :** `Analyse-PLAN.md` §14 (P6), §18 (modèle générique), §19 (APIs), §20 (sécurité), §21 (tests)
**Module :** `04-plan/01-workforce` (`jpa`, `shared`, `starter-parent`, `starter-ui`) — test : `04-plan/10-starter-test/01-workforce`

> Statut des affirmations : « **Existe** » = vérifié dans le dépôt ; « **À faire** » = décision de conception non
> implémentée ; « **À confirmer** » = hypothèse à valider avant le sprint concerné.

---

## 1. Objectif et périmètre

### 1.1 Objectif

Permettre à un responsable d'équipe de **produire, valider et publier le planning du personnel** (shifts) d'un site sur
une période, en respectant les règles légales et conventionnelles, la couverture minimale des postes, les
disponibilités et préférences des employés, avec une génération automatique par ISYGO Plan Core et un contrôle humain.

### 1.2 Dans le périmètre (v1)

Référentiels (sites, postes, compétences, qualifications, équipes), employés et contrats, disponibilités / congés /
préférences, jeux de règles légales paramétrables, modèles de shifts et besoins de couverture, génération de planning
via le Core, explication des échecs, édition manuelle avec verrouillage, comparaison de scénarios, publication,
consultation par l'employé, indicateurs d'équité et de couverture, import/export CSV/Excel.

### 1.3 Hors périmètre (v1)

Paie, pointage / temps réel, gestion des absences au-delà de la planification, échanges de shifts entre employés
(étudié en v1.1), application mobile native, intégration SIRH bidirectionnelle (import fichier uniquement en v1).
Workforce **n'est pas** un SIRH ni un outil de paie (`Analyse-PLAN.md` §17 : rester centré sur la planification).

### 1.4 Secteur et règles légales

`Analyse-PLAN.md` §14.4 exige un premier secteur clairement choisi. **Décision proposée :** modèle **neutre** et règles
**paramétrables par tenant** (jeu de règles), livré avec un jeu de règles par défaut documenté. Le choix du secteur
pilote (santé, retail, industrie…) conditionne seulement les jeux de règles de démonstration et les benchmarks — il ne
change ni le modèle ni le code. **À confirmer** avec le sponsor avant le jalon M2. Les règles légales livrées par défaut
sont **indicatives** et doivent être validées par pays et par secteur (§14.2).

---

## 2. Personas

| Persona                    | Rôle dans l'application                                                    | Besoins clés                                              |
|----------------------------|----------------------------------------------------------------------------|-----------------------------------------------------------|
| **Planificateur** (Paul)   | Responsable d'équipe/site ; crée, génère, corrige et publie les plannings. | Rapidité, couverture garantie, comprendre les échecs.     |
| **Employé** (Emma)         | Consulte son planning, déclare disponibilités, congés, préférences.        | Visibilité, équité, respect de ses contraintes.           |
| **Responsable RH** (Rita)  | Gère contrats, qualifications, jeux de règles, valide les congés.          | Conformité, traçabilité, indicateurs d'équité.            |
| **Administrateur tenant**  | Configure sites, postes, annexes, utilisateurs et droits.                  | Paramétrage sans développement, isolation des données.    |
| **Direction**              | Consulte les indicateurs (couverture, heures sup., coûts).                 | Vue synthétique, comparaison de scénarios.                |

---

## 3. Fonctionnalités

Légende priorité : **M** = Must (v1), **S** = Should (v1 si capacité), **C** = Could (v1.1+).

| ID    | Fonctionnalité                                                                                  | Prio |
|-------|-------------------------------------------------------------------------------------------------|------|
| F-01  | Référentiels : sites, postes, compétences, qualifications (avec expiration), équipes            | M    |
| F-02  | Employés : fiche, statut, rattachements site/équipe, photo et pièces jointes (gabarit existant) | M    |
| F-03  | Contrats : type, ETP, plafonds/planchers d'heures, période de validité, jeu de règles applicable | M    |
| F-04  | Disponibilités : récurrentes (semaine type) et ponctuelles ; obligatoires vs préférées          | M    |
| F-05  | Congés et absences : demande, approbation, impact sur la disponibilité                          | M    |
| F-06  | Préférences : jours/plages préférés ou à éviter, collègues, shifts préférés                      | S    |
| F-07  | Jeux de règles légales/conventionnelles paramétrables par tenant et par contrat                 | M    |
| F-08  | Modèles de shifts (horaires, pause, passage minuit, catégorie jour/nuit)                        | M    |
| F-09  | Besoins de couverture : par site, poste, type de jour, tranche, effectif min/max, compétences   | M    |
| F-10  | Calendrier des jours fériés et fermetures par site                                              | M    |
| F-11  | Planning (cycle de vie) : brouillon → génération → généré → validé → publié → archivé          | M    |
| F-12  | Contrôles préalables à la génération (cohérence des données, faisabilité rapide)                | M    |
| F-13  | Génération via ISYGO Plan Core : soumission, suivi du job, annulation, import du résultat       | M    |
| F-14  | Explication : couverture non satisfaite, violations, contraintes assouplies, cœur d'infaisabilité | M    |
| F-15  | Grille de planning (vue employés × jours et vue postes × jours) avec édition manuelle          | M    |
| F-16  | Verrouillage d'affectations ; réoptimisation locale respectant les verrous                      | M    |
| F-17  | Scénarios : variantes de poids/règles, comparaison côte à côte                                  | S    |
| F-18  | Validation des règles sur un planning modifié à la main (vérificateur indépendant du solveur)   | M    |
| F-19  | Publication, historique des publications, notification des employés                             | M    |
| F-20  | Vue employé : mon planning, mes heures, export iCal/PDF                                         | M    |
| F-21  | Indicateurs : couverture, heures par employé, heures sup., équité, nuits/week-ends, changements | S    |
| F-22  | Import/export CSV/Excel (employés, disponibilités, besoins, planning)                           | S    |
| F-23  | Échange de shifts entre employés avec approbation                                               | C    |
| F-24  | Audit : qui a changé quoi (affectations, règles, publication)                                   | M    |

### 3.1 Règles métier — catalogue des contraintes

Chaque règle est une **donnée** (jeu de règles) traduite en contrainte du Core au moment de la génération. Le mapping vers
les types de contraintes du Core est donné à titre de conception : les identifiants exacts de `Constraint.type` sont **à
confirmer** contre le catalogue exposé par le Core (`CapabilitiesDto`, jalon M2).

**Contraintes dures (obligatoires)**

| Code  | Règle                                                             | Traduction Core (paramètres)                        |
|-------|-------------------------------------------------------------------|-----------------------------------------------------|
| H-01  | Un employé n'est affecté qu'à un shift à la fois                   | `NoOverlapParams` par ressource                     |
| H-02  | L'employé possède les compétences/qualifications requises (non expirées pendant le shift) | `TaskEligibilityParams` / `ResourceRequirement` (skills) |
| H-03  | Indisponibilités obligatoires, congés approuvés, fermetures        | `ResourceAvailabilityParams` (`unavailable`)        |
| H-04  | Effectif minimal de couverture par poste et tranche                | `MultiResourceRequirementParams` (`count`) ou N tâches par besoin |
| H-05  | Repos minimal entre deux shifts (ex. 11 h)                         | `MinRestParams`                                     |
| H-06  | Durée maximale quotidienne et hebdomadaire                         | `MaxLoadPerPeriodParams` (`LoadMetric`)             |
| H-07  | Nombre maximal de jours consécutifs travaillés                     | `MaxConsecutiveParams`                              |
| H-08  | Repos hebdomadaire minimal (jours/heures)                          | `MaxWorkedPeriodsParams` / `MinRestParams` sur période |
| H-09  | Plafond d'heures du contrat (min et max sur la période)            | `MaxLoadPerPeriodParams` + `LoadObjectiveParams` (plancher) |
| H-10  | Affectations verrouillées / déjà publiées conservées               | `FixedAssignmentParams`, `PlanChangeParams`         |
| H-11  | Paires interdites (ex. deux juniors ensemble) — optionnel          | `ForbiddenPairParams`                               |

**Objectifs et contraintes souples (pondérés, par palier)**

| Code  | Objectif                                                  | Traduction Core                          |
|-------|-----------------------------------------------------------|------------------------------------------|
| S-01  | Respecter les préférences (plages, jours, shifts)         | `Preference` / `PreferredWindowsParams`  |
| S-02  | Répartir équitablement heures, nuits, week-ends           | `LoadObjectiveParams` (équilibrage)      |
| S-03  | Limiter les heures supplémentaires                        | `LoadObjectiveParams` / `TardinessParams` (dépassement) |
| S-04  | Limiter les changements par rapport au planning précédent | `PlanChangeParams`                       |
| S-05  | Continuité d'équipe (mêmes personnes ensemble)            | `GroupingParams`                         |
| S-06  | Minimiser le coût (taux horaires, majorations)            | `Resource.costPerTick`                   |
| S-07  | Couverture au-dessus du minimum jusqu'à l'effectif cible  | tâches optionnelles avec `prize`         |

Les poids sont groupés en **paliers** (ex. palier 0 : couverture ; palier 1 : équité ; palier 2 : préférences) pour
éviter qu'une optimisation de confort sacrifie un besoin de couverture. Le changement de poids est un **scénario**.

---

## 4. Conception

### 4.1 Architecture

```text
 starter-ui (Vaadin)          starter-parent (Spring Boot)                  ISYGO Plan Core
 ┌───────────────────┐  REST  ┌──────────────────────────────────────┐ Feign ┌───────────────┐
 │ Planning grid,    │───────▶│ controllers (try/catch + getBack…)   │──────▶│ PlanJobService │
 │ dialogs, calendar │        │ services: domain, validator,         │◀──────│ (submit,status,│
 └───────────────────┘        │   PlanningRequestBuilder,            │ Kafka │  result, stop) │
                              │   ResultImporter, JobFollower        │ jobs  └───────────────┘
                              │ jpa: entities + repositories         │ events
                              └───────────────┬──────────────────────┘
                                              │ PostgreSQL (schéma plan-workforce, discriminant tenant)
```

- **Modules (existants, à conserver)** : `workforce-jpa` (entités, repositories), `workforce-shared` (DTO, enums, API
  `*ServiceApi`), `workforce-starter-parent` (controllers, services, mappers, Feign, sécurité, Quartz/Kafka),
  `workforce-starter-ui` (vues Vaadin). Applications de test : `workforce-service` (40418), `workforce-ui` (40618).
- **Conventions du gabarit à respecter** : entités `AuditableEntity` avec `ITenantAssignable` / `ICodeAssignable` /
  `IStatusAssignable`, contrôleurs enveloppant chaque endpoint dans try/catch + `getBackExceptionResponse`, constantes de
  schéma (`SchemaTableConstantName`, `…ColumnConstantName`, index, FK, UC), codes générés par `AppNextCode`, annexes
  (tables de codes) pour les listes ouvertes, pièces jointes via `IMultiFileEntity`.
- **Séparation des responsabilités** : le Core ne reçoit que des concepts génériques (ressource, tâche, contrainte) ;
  tout vocabulaire RH reste dans Workforce (`Analyse-PLAN.md` §3.3–3.4).

### 4.2 Modèle de domaine

Toutes les entités sont rattachées à un **tenant** et portent un **code** fonctionnel unique par tenant.

| Entité               | Champs principaux                                                                                         | Remarques |
|----------------------|-----------------------------------------------------------------------------------------------------------|-----------|
| `Site`               | code, nom, fuseau horaire, adresse, statut                                                                | Fuseau = `PlanningMeta.timezone` |
| `Position` (poste)   | code, nom, site, couleur, compétences requises, statut                                                    | |
| `Skill`              | code, nom, catégorie (annexe)                                                                             | |
| `Qualification`      | code, nom, réglementée (bool), durée de validité                                                          | |
| `Team`               | code, nom, site, responsable ; `TeamMember` (employé, début/fin)                                          | |
| `Employee`           | code, civilité, nom, prénom, e-mail, téléphone, statut, date d'entrée/sortie, site principal, photo, pièces | Remplace `Student` |
| `EmployeeSkill`      | employé, compétence, niveau (1–5), valide du/au                                                           | |
| `EmployeeQualification` | employé, qualification, obtenue le, expire le, justificatif                                            | Expiration contrôlée à la génération (H-02) |
| `EmploymentContract` | employé, type (CDI/CDD/temps partiel/intérim…), ETP, heures min/max hebdo, début/fin, `LaborRuleSet`, taux horaire | |
| `LaborRuleSet`       | code, nom, pays, secteur, version ; `LaborRule` (type, paramètres JSON validés, dure/souple, poids)        | Données de H-05…H-09 |
| `ShiftTemplate`      | code, nom, début, fin, pause (min), passe minuit, catégorie (JOUR/SOIR/NUIT), majoration                  | |
| `CoverageRequirement`| site, poste, shift, type de jour ou plage de dates, effectif min / cible / max, compétences requises      | Source de la demande (H-04) |
| `Availability`       | employé, type (INDISPONIBLE_OBLIGATOIRE / PREFERE_INDISPONIBLE / PREFERE_DISPONIBLE / SEULEMENT), récurrence (jour de semaine + plage) ou dates | |
| `LeaveType` / `LeaveRequest` | type (payé, maladie…), employé, du/au, statut (DEMANDE → APPROUVE / REFUSE / ANNULE), décideur         | |
| `Preference`         | employé, type, cible (jour/shift/collègue), poids                                                         | |
| `HolidayCalendar`    | site ou pays, date, libellé, fermeture (bool)                                                             | |
| `Schedule`           | code, site/équipes, période, statut, jeu de règles, `planJobId`, `scenarioId`, graine, métriques          | Cycle de vie §4.3 |
| `ShiftAssignment`    | schedule, employé, date, shift, poste, origine (SOLVEUR/MANUEL), verrouillé, statut (PROPOSE/VALIDE/PUBLIE) | Résultat importé |
| `ScheduleFinding`    | schedule, type (COUVERTURE / RÈGLE / SOUPLE), sévérité, code, employé/date/poste, message, paramètres     | Explications (F-14, F-18) |
| `SchedulePublication`| schedule, version, publié par/le, commentaire, instantané des affectations                               | F-19 |
| `ScheduleKpi`        | schedule, couverture %, heures totales, heures sup., écart-type des heures, nuits/week-ends par employé   | F-21 |

Entités réutilisées du gabarit : `Annex`, `ApiPermission`, `AppNextCode`, fichiers liés. L'entité `Student` et ses DTO,
mappers, services, contrôleurs et vues sont **supprimés** après la création d'`Employee` (voir E0).

### 4.3 Machines à états

**Schedule** : `DRAFT` → `GENERATING` → `GENERATED` → `VALIDATED` → `PUBLISHED` → `ARCHIVED`.
Transitions complémentaires : `GENERATING` → `FAILED` / `CANCELLED` (retour possible vers `DRAFT`) ; `GENERATED` /
`VALIDATED` → `DRAFT` (modification des données ou régénération) ; `PUBLISHED` → nouvelle version `DRAFT` (republication
avec comparaison). Un seul `Schedule` `GENERATING` par site et période (verrou applicatif + contrainte d'unicité).

**LeaveRequest** : `REQUESTED` → `APPROVED` | `REJECTED` | `CANCELLED` ; une demande approuvée modifie la disponibilité
des plannings `DRAFT`/`GENERATED` de la période et signale ceux qui sont `PUBLISHED`.

### 4.4 Traduction vers `PlanningRequest`

| Concept Workforce                    | Concept Core                                                                              |
|--------------------------------------|-------------------------------------------------------------------------------------------|
| Période du planning, fuseau du site  | `Horizon(start, end, tickSeconds)` + `PlanningMeta.timezone` ; **tick = 30 min** par défaut (divise 86 400) |
| Employé                              | `Resource` : `skills`, `unavailable` (congés/indispo), `maxLoadTicks`, `costPerTick`, `calendarId` |
| Semaine type, fermetures             | `Calendar` / `TimeWindow` récurrents                                                      |
| Besoin de couverture (min *n*)       | *n* `Task` par (jour, shift, poste), `duration` = durée du shift, `required = true`, `requirements` = compétences |
| Besoin au-dessus du minimum          | `Task` optionnelles (`required = false`, `prize`) jusqu'à l'effectif cible                |
| Shift                                | `Slot` / fenêtre `release`–`deadline` de la tâche (démarrage unique = pas de glissement)  |
| Affectations verrouillées/publiées   | `Pin` sur la tâche, `InitialSolution`, `FixedAssignmentParams`                            |
| Règles H-0x / S-0x                   | `Constraint(type, enforcement, params, weight, tier)` et `Objective`                       |
| Résultat                             | `Assignment` → `ShiftAssignment` ; `Metrics`, `Diagnostics`, `InfeasibilityCore` → `ScheduleFinding` |

Principes : (1) ne transmettre que les candidats possibles (employés actifs, sous contrat, qualifiés) pour réduire
variables et contraintes (`Analyse-PLAN.md` §10.2) ; (2) identifiants de tâche **déterministes**
(`<site>|<date>|<shift>|<poste>|<n>`) pour permettre la réimportation, la réoptimisation locale et la comparaison ;
(3) l'ordre d'affectation du solveur n'a pas de sens métier : l'application ré-attribue les numéros d'occurrence.

### 4.5 Intégration avec le Core et exécution asynchrone

1. `ScheduleService.generate(scheduleId)` : contrôles préalables (F-12) → `PlanningRequestBuilder` → `submit` (ou
   `createScenario` + `submitScenario`) via `PlanJobFeignService` → `Schedule.planJobId`, statut `GENERATING`.
2. `JobFollower` : écoute les événements du Core (topic `isygo.plan.jobs.events`, paramétrable, déjà utilisé par EDYRA
   Pilot) avec **repli par interrogation** (`app.plan.following.fallback-poll-ms`) ; idempotent par `jobId` + statut.
3. À la fin : `getResult` → `ResultImporter` (transaction unique, remplacement des affectations non verrouillées) →
   `ScheduleFinding` + `ScheduleKpi` → statut `GENERATED`. En cas d'échec/infaisabilité : statut `FAILED` + findings.
4. Aucun appel Core ne bloque un thread HTTP long : timeouts Feign explicites (connexion 5 s, lecture 120 s pour la
   soumission), soumission et suivi hors transaction base.
5. Annulation : `stop(jobId)` puis retour à `DRAFT`. Reprise après redémarrage : tâche Quartz qui réconcilie les
   `Schedule` en `GENERATING` avec l'état du job.

### 4.6 Explicabilité (exigence `Analyse-PLAN.md` §8.3)

- **Couverture non satisfaite** : « Il manque 1 infirmier qualifié « Soins » le 14/03 de 22 h à 06 h sur le site Nord ».
- **Cœur d'infaisabilité** (`InfeasibilityCore`) → phrase métier par type de règle : « Repos de 11 h non respectable pour
  Dupont : shifts imposés le 03/03 (verrouillé) et le 04/03 ».
- **Contraintes souples dégradées** : liste des préférences non satisfaites par employé, avec compteur d'équité.
- Chaque `ScheduleFinding` porte un **code stable** (i18n) et des paramètres ; l'interface propose une action
  (« voir le jour », « assouplir la règle H-07 », « ajouter un employé qualifié »).

### 4.7 Vérificateur de règles indépendant du solveur (F-18)

Service pur (sans Core) qui évalue H-01…H-10 sur un planning donné : utilisé après toute édition manuelle, à
l'import de résultat (double contrôle) et dans les tests de non-régression. Il garantit qu'un résultat techniquement
valide pour le solveur est aussi valide pour les règles Workforce.

### 4.8 API REST (Workforce)

Préfixe `/api/v1/private/workforce/…` ; ressources CRUD standard du gabarit (pagination, filtre par critères,
`getAnnotatedCriteria`) pour : `sites`, `positions`, `skills`, `qualifications`, `teams`, `employees`, `contracts`,
`rule-sets`, `shift-templates`, `coverage-requirements`, `availabilities`, `leave-requests`, `preferences`,
`holidays`. Ressources spécifiques :

| Méthode et chemin                                     | Rôle                                                       |
|-------------------------------------------------------|------------------------------------------------------------|
| `POST /schedules`                                     | Créer un planning (site, période, jeu de règles)           |
| `POST /schedules/{id}/precheck`                       | Contrôles préalables (retourne les findings)               |
| `POST /schedules/{id}/generate`                       | Soumettre au Core ; retourne `planJobId`                   |
| `GET /schedules/{id}/status`                          | Statut et avancement du job                                |
| `POST /schedules/{id}/cancel`                         | Annuler la génération                                      |
| `GET /schedules/{id}/assignments`                     | Affectations (filtres employé/poste/période)               |
| `PUT /schedules/{id}/assignments/{aid}` · `POST …/lock` | Édition manuelle, verrouillage                           |
| `POST /schedules/{id}/validate`                       | Vérificateur de règles ; retourne les findings             |
| `POST /schedules/{id}/reoptimize`                     | Réoptimisation locale (fenêtre + verrous)                  |
| `POST /schedules/{id}/scenarios` · `GET …/compare`    | Créer / comparer des variantes                             |
| `POST /schedules/{id}/publish`                        | Publier (version, notification)                            |
| `GET /me/schedule` · `GET /me/schedule.ics`           | Planning de l'employé connecté                             |

### 4.9 Sécurité et multi-tenance

- Rôles : `WORKFORCE_ADMIN`, `WORKFORCE_PLANNER`, `WORKFORCE_HR`, `WORKFORCE_EMPLOYEE`, `WORKFORCE_VIEWER` ; permissions
  enregistrées via `ApiPermission` (mécanisme existant). Un employé ne lit que **son** planning et ses demandes.
- Tenant résolu dans chaque requête et **propagé** dans les événements, jobs Quartz et appels Core ; toute requête
  repository filtre sur le tenant ; test d'intégration d'isolation obligatoire (E11).
- Aucune donnée personnelle (nom, e-mail, santé) dans les logs ni dans les messages d'erreur du Core ; le
  `PlanningRequest` n'utilise que des identifiants techniques opaques (jamais de nom d'employé).
- Données personnelles : durée de conservation configurable, export et suppression par employé (RGPD).

### 4.10 Interface utilisateur (Vaadin, `workforce-starter-ui`)

Navigation (remplace `WorkforceNavRegistry`) : Tableau de bord · Planning (grille) · Employés · Équipes · Sites & postes ·
Compétences · Contrats & règles · Besoins de couverture · Disponibilités & congés · Scénarios · Publications · Mon
planning. Composants : grille employés × jours (virtualisée, glisser-déposer, code couleur par shift, indicateurs de
violation), panneau « Problèmes » (findings filtrables), assistant de génération (période → règles → options → lancer),
comparaison de scénarios côte à côte. i18n : fr, en, de, es, it, ar (RTL) selon les bundles existants.

### 4.11 Exigences non fonctionnelles

| Domaine        | Exigence (à mesurer, valeurs initiales)                                                                |
|----------------|--------------------------------------------------------------------------------------------------------|
| Performance    | 100 employés × 28 jours × 3 shifts : requête construite < 5 s ; génération < 2 min sur le profil « moyen » ; 500 employés mesuré et documenté (benchmarks §6) |
| Fiabilité      | Aucun job perdu ni dupliqué (idempotence sur `jobId`) ; reprise après redémarrage                      |
| Observabilité  | Métriques : jobs par statut, durées (préparation, construction, résolution, import), couverture obtenue, taux d'infaisabilité ; journal corrélé par `scheduleId`/`jobId` |
| Utilisabilité  | Grille fluide à 500 lignes ; actions principales à ≤ 3 clics                                           |
| Accessibilité  | Contrastes AA, navigation clavier dans la grille                                                       |
| Documentation  | ADR pour chaque décision structurante ; guide d'exploitation et de dépannage                          |

---

## 5. Décisions et questions ouvertes

| ID    | Sujet                                              | Proposition                                              | Statut        |
|-------|----------------------------------------------------|----------------------------------------------------------|---------------|
| D-01  | Secteur pilote                                     | Modèle neutre ; jeu de règles de démonstration à choisir | **À confirmer** |
| D-02  | Pas de temps (tick)                                | 30 min par défaut, 15 min en option                      | À valider par benchmark |
| D-03  | Besoin de couverture : N tâches vs exigence multi-ressource | N tâches (simple, verrouillage fin) ; évaluer `MultiResourceRequirementParams` si le modèle devient trop gros | ADR-W01 |
| D-04  | Moteur                                             | CP-SAT ; comparer Timefold sur le jeu « fortement contraint » | Benchmark M5 |
| D-05  | Règles légales                                     | Paramétrables ; aucun jeu présenté comme conforme sans validation juridique | Acté |
| D-06  | Remplacement de `Student`                          | Suppression complète après `Employee` (aucune donnée de production) | Acté (§5.4 du plan) |
| D-07  | Catalogue de contraintes du Core                   | Confirmer les identifiants `Constraint.type` et les paramètres par un test de contrat | **À confirmer (M2)** |
| D-08  | Échange de shifts, pointage                        | Hors v1                                                  | Acté          |

---

## 6. Plan de réalisation

### 6.1 Jalons

| Jalon | Contenu                                                            | Stories                               | Critère de sortie |
|-------|--------------------------------------------------------------------|---------------------------------------|-------------------|
| **M0** | Fondations : gabarit converti, build vert, CI, i18n de base       | E0                                    | `Student` supprimé, `Employee` CRUD de bout en bout |
| **M1** | Référentiels, employés, contrats, disponibilités, règles, besoins  | E1–E5                                 | Jeu de données de démonstration saisissable et importable |
| **M2** | **Génération MVP** : requête → Core → import → grille lecture seule | E6, début E7                         | Planning généré pour 50 employés, findings de couverture |
| **M3** | Explicabilité, édition, verrous, vérificateur, réoptimisation      | E7, E8                                | Planning corrigé à la main et re-validé |
| **M4** | Scénarios, publication, vue employé, indicateurs                   | E8 (scénarios), E9, E10               | Cycle complet démontré à un utilisateur métier |
| **M5** | Durcissement : isolation, sécurité, benchmarks, documentation      | E11                                   | Critères d'acceptation §14.4 du plan atteints |

Prérequis Core (hors Workforce) : P1 (contrats stabilisés, catalogue des contraintes documenté) avant M2 ; P3
(exécution asynchrone fiable, annulation) avant M3. Si le Core n'est pas prêt, le sprint M2 se limite au constructeur
de requête et à un Core simulé (stub) derrière `PlanJobServiceApi`.

### 6.2 Définition de terminé (par story)

Code + tests unitaires ; tests d'intégration si accès base/Core ; contrôleur conforme au modèle try/catch ; i18n fr/en au
minimum ; permissions déclarées ; isolation tenant vérifiée ; logs sans données personnelles ; documentation et ADR mis
à jour ; `mvn test-compile` vert depuis `04-plan`.

### 6.3 Estimation

Taille relative : **S** ≈ 1–2 jours, **M** ≈ 3–5 jours, **L** ≈ 1–2 semaines (un développeur). Estimation initiale à
raffiner en planification de sprint ; l'incertitude principale porte sur E6/E7 (dépend de la maturité du Core).

---

## 7. Backlog — User stories

Format : *En tant que … je veux … afin de …* — critères d'acceptation en **Étant donné / Quand / Alors** (EQA).
Les dépendances sont indiquées par `←`.

### E0 — Fondations (M0)

**W-001 · Convertir le gabarit Student en Employee** (L, Must)
En tant que développeur, je veux remplacer l'entité `Student` par `Employee` sur toute la pile afin de partir d'un
socle sans vocabulaire scolaire.
- EQA : *Étant donné* le gabarit actuel, *quand* la conversion est faite, *alors* aucune classe, clé i18n, route ni table
  ne contient « student » ; le CRUD Employee (liste, détails, création, édition, suppression, photo, pièces) fonctionne
  dans `workforce-ui` ; `mvn test-compile` est vert.
- Notes : conserver les mécanismes (annexes, fichiers liés, critères filtrables) ; nettoyer SCSS/i18n orphelins.

**W-002 · Schéma de base et migrations** (M, Must) ← W-001
En tant que développeur, je veux des scripts Flyway par environnement (`01-dev`, `02-qa`, `03-prod`) afin de versionner
le schéma `plan-workforce`.
- EQA : base vide → migration complète sans erreur ; contraintes d'unicité `(tenant, code)` et index tenant présents.

**W-003 · Socle de tests et intégration continue** (M, Must) ← W-001
En tant que développeur, je veux des tests unitaires et d'intégration (Testcontainers PostgreSQL) exécutés au build
afin de sécuriser chaque story.
- EQA : un test d'intégration repository + un test de contrôleur passent en CI ; le profil « sans Docker » exécute les
  tests unitaires seuls.

**W-004 · Navigation, bundles i18n et rôles de base** (S, Must) ← W-001
En tant qu'administrateur, je veux un menu Workforce et des rôles déclarés afin de contrôler l'accès aux écrans.
- EQA : chaque route appartient à un rôle ; un `WORKFORCE_EMPLOYEE` n'accède pas aux écrans de planification.

**W-005 · Jeu de données de démonstration** (S, Should) ← W-002
En tant que développeur, je veux des scripts SQL de démonstration (site, postes, 30 employés, contrats, besoins)
afin de tester et de démontrer sans saisie manuelle (équivalent des `scripts/` d'EDYRA Pilot).

### E1 — Référentiels (M1)

**W-101 · Gérer les sites** (S, Must) ← W-001
En tant qu'administrateur, je veux créer et modifier des sites avec leur fuseau horaire afin de planifier en heure locale.
- EQA : fuseau obligatoire et valide ; un site utilisé par un planning ne peut pas être supprimé (désactivé).

**W-102 · Gérer les postes** (S, Must) ← W-101
En tant qu'administrateur, je veux définir les postes d'un site avec leurs compétences requises afin de décrire les besoins.

**W-103 · Gérer compétences et qualifications** (M, Must)
En tant que responsable RH, je veux gérer des compétences et des qualifications (réglementées, durée de validité) afin
de ne planifier que des personnes qualifiées.
- EQA : une qualification réglementée exige une date d'expiration sur l'attribution ; alerte d'expiration à 30 jours.

**W-104 · Gérer les équipes** (S, Should) ← W-101
En tant que planificateur, je veux composer des équipes (membres, période) afin de planifier par équipe et favoriser la continuité.

### E2 — Employés et contrats (M1)

**W-201 · Fiche employé complète** (M, Must) ← W-001, W-103
En tant que responsable RH, je veux associer à un employé son site, ses équipes, ses compétences (niveau, validité) et
qualifications afin d'alimenter la planification.
- EQA : employé inactif ou sorti exclu de toute génération ; historique des changements consultable.

**W-202 · Gérer les contrats** (M, Must) ← W-201, W-401
En tant que responsable RH, je veux saisir ETP, plafonds/planchers d'heures, période et jeu de règles par contrat afin
que le planning respecte l'engagement de chacun.
- EQA : un seul contrat actif par employé et par date ; chevauchement refusé avec message explicite.

**W-203 · Import des employés (CSV/Excel)** (M, Should) ← W-201
En tant que responsable RH, je veux importer des employés en masse avec rapport d'erreurs ligne par ligne afin de
démarrer vite. EQA : import idempotent (clé = code) ; aucune ligne partiellement importée en cas d'erreur de format.

### E3 — Disponibilités, congés, préférences (M1)

**W-301 · Déclarer des disponibilités** (M, Must) ← W-201
En tant qu'employé, je veux déclarer une semaine type et des indisponibilités ponctuelles afin que mon planning en tienne compte.
- EQA : l'indisponibilité obligatoire devient une contrainte dure (H-03) ; la disponibilité préférée est souple (S-01).

**W-302 · Demander et approuver un congé** (M, Must) ← W-301
En tant qu'employé, je veux demander un congé ; en tant que RH, je veux l'approuver ou le refuser afin d'intégrer les absences.
- EQA : un congé approuvé bloque l'employé sur la période dans les plannings non publiés ; signalement des plannings
  publiés impactés ; transitions `REQUESTED → APPROVED/REJECTED/CANCELLED` auditées.

**W-303 · Exprimer des préférences** (S, Should) ← W-201
En tant qu'employé, je veux indiquer des jours/shifts préférés ou à éviter, avec un poids borné, afin d'améliorer mon planning.
- EQA : le total de poids par employé est plafonné pour éviter qu'un employé « sature » les préférences (équité).

**W-304 · Calendrier des jours fériés et fermetures** (S, Must) ← W-101
En tant qu'administrateur, je veux saisir ou importer jours fériés et fermetures par site afin de les exclure ou de
majorer les besoins.

### E4 — Règles légales (M1)

**W-401 · Gérer les jeux de règles** (L, Must) ← W-001
En tant que responsable RH, je veux composer un jeu de règles (repos minimal, durées max, jours consécutifs, repos
hebdomadaire, nuits) avec paramètres validés afin d'adapter le planning à la convention applicable.
- EQA : chaque règle a des paramètres typés et bornés ; un jeu de règles versionné est figé dès qu'un planning
  publié l'utilise ; deux jeux de règles de démonstration fournis, marqués « indicatifs, à valider ».

**W-402 · Prévisualiser l'effet d'une règle** (S, Could) ← W-401
En tant que responsable RH, je veux voir le nombre d'employés/plannings concernés par un changement de règle afin
d'en mesurer l'impact avant de l'activer.

### E5 — Demande de couverture (M1)

**W-501 · Modèles de shifts** (S, Must) ← W-101
En tant que planificateur, je veux définir des shifts (horaires, pause, passage minuit, catégorie) afin de décrire l'activité.
- EQA : un shift de nuit chevauchant minuit est rattaché au jour de début ; durée nette calculée (pause déduite).

**W-502 · Besoins de couverture** (M, Must) ← W-102, W-501
En tant que planificateur, je veux définir, par poste et shift, l'effectif minimal / cible / maximal selon le type de jour
ou une plage de dates, avec compétences requises, afin que la couverture soit garantie.
- EQA : `min ≤ cible ≤ max` ; un besoin impossible (aucun employé qualifié actif) est signalé dès la saisie.

**W-503 · Dupliquer / dériver des besoins** (S, Should) ← W-502
En tant que planificateur, je veux copier une semaine type sur une période afin de gagner du temps.

### E6 — Cycle de planification (M2)

**W-601 · Créer un planning** (M, Must) ← E1–E5
En tant que planificateur, je veux créer un planning (site, période, jeu de règles) afin de démarrer un cycle.
- EQA : période ≤ 12 semaines (paramétrable) ; un planning par site et période en état actif ; statut `DRAFT`.

**W-602 · Contrôles préalables** (M, Must) ← W-601
En tant que planificateur, je veux un diagnostic avant génération (besoins sans personnel qualifié, contrats absents,
congés incohérents, capacité totale insuffisante) afin de corriger avant de lancer un calcul long.
- EQA : chaque anomalie est un `ScheduleFinding` avec code, sévérité et lien vers l'objet fautif ; la génération est
  bloquée par les anomalies bloquantes et autorisée avec avertissements.

**W-603 · Constructeur de `PlanningRequest`** (L, Must) ← W-602, D-07
En tant que développeur, je veux transformer les données Workforce en `PlanningRequest` déterministe afin de soumettre le
problème au Core.
- EQA : mêmes données → même requête (ordre, identifiants) ; aucune donnée personnelle dans la requête ; seuls les
  candidats éligibles sont transmis ; tests unitaires sur les 11 contraintes dures et sur l'horizon multi-fuseau/passage
  d'heure d'été ; test de contrat avec le catalogue du Core.

**W-604 · Lancer, suivre et annuler une génération** (L, Must) ← W-603
En tant que planificateur, je veux lancer la génération, voir son avancement et l'annuler afin de garder la main.
- EQA : l'HTTP ne bloque pas ; le statut est mis à jour par événement avec repli par interrogation ; l'annulation appelle
  `stop` et rétablit `DRAFT` ; un redémarrage de l'application ne perd aucun job (réconciliation Quartz).

**W-605 · Importer le résultat** (L, Must) ← W-604
En tant que planificateur, je veux que le résultat devienne des affectations consultables afin de travailler dessus.
- EQA : import transactionnel ; réimport idempotent (même `jobId` n'ajoute pas de doublons) ; affectations verrouillées
  préservées ; double contrôle par le vérificateur (W-801) — toute divergence est journalisée en erreur.

**W-606 · Grille de planning en lecture** (L, Must) ← W-605
En tant que planificateur, je veux visualiser le planning en grille (employés × jours) et (postes × jours) afin de
l'évaluer. EQA : 100 employés × 28 jours s'affichent en < 2 s ; couleurs par shift ; totaux d'heures par employé.

**W-607 · Paramètres de génération et graine** (S, Should) ← W-604
En tant que planificateur, je veux choisir limite de temps et graine aléatoire afin de reproduire ou d'explorer des
solutions. EQA : mêmes données + même graine → résultat équivalent (documenter les limites de déterminisme multi-threads).

### E7 — Explicabilité (M2–M3)

**W-701 · Couverture non satisfaite** (M, Must) ← W-605
En tant que planificateur, je veux la liste des besoins non couverts, avec jour, poste et raison probable, afin d'agir.

**W-702 · Expliquer une génération infaisable** (L, Must) ← W-604
En tant que planificateur, je veux que l'infaisabilité soit traduite en phrases métier avec action suggérée afin de la
résoudre sans connaître le solveur.
- EQA : chaque `InfeasibilityCore` est converti en au moins un message ; les types de règles sont couverts par des
  gabarits i18n testés ; message générique de repli si le type est inconnu.

**W-703 · Préférences non satisfaites et équité** (M, Should) ← W-605
En tant que planificateur, je veux voir qui a obtenu / non obtenu ses préférences et l'écart d'heures afin de justifier
et d'ajuster.

### E8 — Édition, verrous, scénarios (M3–M4)

**W-801 · Vérificateur de règles indépendant** (L, Must) ← W-401
En tant que planificateur, je veux que chaque modification manuelle soit validée contre les règles dures afin de ne pas
publier un planning illégal.
- EQA : H-01…H-10 évaluées sans le Core ; résultat en < 1 s sur un planning de 100 employés ; erreurs bloquantes pour
  la validation/publication, avertissements pour les règles souples.

**W-802 · Éditer une affectation** (M, Must) ← W-606, W-801
En tant que planificateur, je veux déplacer, échanger ou supprimer une affectation en glisser-déposer avec contrôle
immédiat afin de corriger le planning.
- EQA : modification tracée (audit, origine `MANUEL`) ; violation affichée avant confirmation.

**W-803 · Verrouiller des affectations** (S, Must) ← W-802
En tant que planificateur, je veux verrouiller des affectations afin qu'elles survivent à toute régénération.

**W-804 · Réoptimisation locale** (L, Must) ← W-803, W-604
En tant que planificateur, je veux régénérer une fenêtre (ex. une semaine ou un employé indisponible) en conservant le
reste afin de limiter les changements.
- EQA : seules les affectations non verrouillées de la fenêtre changent ; le nombre de changements hors fenêtre est 0 ;
  objectif S-04 (stabilité) activé.

**W-805 · Scénarios et comparaison** (L, Should) ← W-604
En tant que planificateur, je veux créer des variantes (poids, règles assouplies) et les comparer (couverture, heures
sup., équité, changements) afin de choisir. EQA : comparaison issue de `compare` du Core + KPI Workforce.

**W-806 · Valider un planning** (S, Must) ← W-801
En tant que planificateur, je veux marquer un planning `VALIDATED` uniquement s'il n'a aucune violation bloquante.

### E9 — Publication et vue employé (M4)

**W-901 · Publier un planning** (M, Must) ← W-806
En tant que planificateur, je veux publier une version figée avec commentaire afin de la diffuser.
- EQA : instantané immuable ; une republication affiche le différentiel par employé ; notification générée.

**W-902 · Notifier les employés** (M, Should) ← W-901
En tant qu'employé, je veux être prévenu (e-mail et message interne via le service de messagerie) quand mon planning est
publié ou modifié. EQA : un message par employé concerné ; aucune donnée d'autres employés dans le message.

**W-903 · Mon planning** (M, Must) ← W-901
En tant qu'employé, je veux consulter mon planning, mes heures et mes congés, et l'exporter (iCal/PDF) afin de
m'organiser. EQA : accès limité à ses propres données ; flux iCal protégé par jeton révocable.

**W-904 · Historique des publications** (S, Should) ← W-901
En tant que responsable RH, je veux retrouver toutes les versions publiées et comparer deux versions.

### E10 — Indicateurs (M4)

**W-1001 · Tableau de bord planificateur** (M, Should) ← W-605
En tant que planificateur, je veux voir couverture %, heures par employé, heures sup., nuits et week-ends, et alertes
(qualifications expirantes, besoins à risque) afin de piloter.

**W-1002 · Indicateurs d'équité et de coût** (M, Could) ← W-1001
En tant que responsable RH / direction, je veux comparer équité (écart-type des heures, nuits) et coût entre plannings
afin d'objectiver les choix.

**W-1003 · Export CSV/Excel du planning** (S, Should) ← W-605
En tant que planificateur, je veux exporter les affectations et les KPI afin de les partager hors application.

### E11 — Durcissement (M5)

**W-1101 · Isolation des tenants prouvée** (M, Must)
En tant qu'architecte, je veux des tests d'intégration qui prouvent qu'un tenant ne lit, ne modifie ni ne génère rien
pour un autre (API, jobs, événements, caches, exports).
- EQA : suite automatisée sur chaque ressource ; échec de build en cas de fuite.

**W-1102 · Sécurité et conformité des données** (M, Must)
En tant que responsable RH, je veux export, anonymisation et suppression d'un employé, et des logs sans donnée
personnelle afin de respecter le RGPD. EQA : revue des logs automatisée (motifs de données sensibles).

**W-1103 · Benchmarks reproductibles** (L, Must) ← W-605
En tant qu'ingénieur performance, je veux des jeux de données (petit/moyen/grand, fortement contraint, disponibilités
complexes, objectifs multiples) et un rapport comparant temps total, construction, presolve, résolution, mémoire et
qualité afin d'optimiser sur preuves (`Analyse-PLAN.md` §10.7). EQA : rapport versionné dans `docs/optimization/`.

**W-1104 · Observabilité** (M, Should)
En tant qu'exploitant, je veux métriques et traces par planning/job afin de diagnostiquer. EQA : tableau de bord avec
les métriques du §4.11 ; corrélation `scheduleId`/`jobId` dans les logs.

**W-1105 · Documentation et ADR** (M, Must)
En tant que membre de l'équipe, je veux la documentation (architecture, modèle de données, règles, exploitation,
dépannage) et les ADR (D-03, D-04, D-07) à jour afin d'assurer la maintenance.

---

## 8. Traçabilité et risques

| Risque                                                              | Impact | Mitigation |
|---------------------------------------------------------------------|--------|------------|
| Catalogue de contraintes du Core différent des hypothèses (D-07)    | M2     | Test de contrat dès W-603 ; ajustement du mapping ; stub du Core |
| Modèle trop gros (tâches × ressources) pour de grands sites         | M2–M5  | Pré-filtrage des candidats, tick 30 min, fenêtres de réoptimisation, benchmarks tôt (W-1103 partiel dès M2) |
| Règles légales mal interprétées                                     | Légal  | Jeux de règles paramétrables, marqués indicatifs, validation par un expert du secteur avant tout usage réel |
| Résultats du solveur perçus comme « injustes »                      | Adoption | Objectifs d'équité explicites, indicateurs W-703/W-1002, scénarios comparables |
| Template UI hérité (gabarit Student) alourdit le démarrage          | M0     | W-001 priorisée, suppression complète plutôt que contournement |

**Couverture du plan (§14)** : périmètre fonctionnel (employés, compétences, qualifications, disponibilités, congés,
équipes, sites, postes, horaires, shifts, couverture, préférences, affectations) → E1–E6 ; contraintes dures →
§3.1 / W-603 / W-801 ; objectifs souples → §3.1 / W-603 / W-805 ; critères d'acceptation (secteur choisi D-01,
contraintes documentées §3.1, validation métier W-806/W-901, isolation tenant W-1101, Core réutilisé sans duplication
§4.4–4.5).
