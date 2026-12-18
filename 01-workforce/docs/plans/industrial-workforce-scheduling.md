# Plan d’implémentation — planification du personnel d’usine

## Objectif

Faire évoluer Workforce pour produire un planning par **machine physique**, shift, jour et équipe, avec les opérateurs individuellement affectés, les besoins non couverts et les conflits explicites. Les machines physiques sont retenues plutôt que des capacités agrégées. Une Team est un groupe cohérent : les opérateurs d’un shift doivent appartenir aux Teams sélectionnées pour ce shift. Plusieurs Teams peuvent être sélectionnées si la couverture l’exige.

Le fonctionnement actuel par `Position` doit rester disponible pour ne pas invalider les plannings existants.

**Avancement :** le CRUD des machines et besoins par shift, leurs écrans Vaadin et leur navigation localisée, la génération/import des tâches multi-rôles, la persistance machine/Team et les contrôles indépendants de couverture/qualification/adhésion sont présents. Les tâches d’un shift peuvent sélectionner des Teams différentes. Les disponibilités positives obligatoires filtrent les candidats et les disponibilités souples génèrent des préférences. Plan Core fournit aussi l’équité normalisée par FTE, un plafond souple d’heures contractuelles, la limite de shifts de nuit par semaine et `min_weekly_rest` pour les semaines complètes et tâches à horaires fixes. Le rapport affiche la couverture machine ; le planning regroupe les opérations par jour, shift et machine, et les findings exposent le type et l’identifiant de l’objet concerné. Les heures supplémentaires sont définies au-delà du minimum contractuel hebdomadaire, conformément à la décision métier, et la métrique reprend maintenant ce même seuil que le solveur. Les vues de détail des affectations et l’export CSV exposent machine et Team. **Aucun test/build n’a été exécuté** ; l’intégration de bout en bout et l’audit des modifications manuelles/réoptimisations restent à vérifier.

## État actuel et limites

- `CoverageRequirement` exprime un besoin par site, poste, shift, période/jours et volumes min/cible/max (`01-workforce-jpa/.../CoverageRequirement.java:37-74`). Le constructeur de requête crée des tâches d’un opérateur par tâche, liées à un poste et un shift (`03-workforce-starter-parent/.../PlanningRequestBuilder.java:72-119,153-182`).
- `ScheduleAssignment` porte désormais l’employé, le poste (nullable pour une tâche machine), le shift, la machine et la Team (`01-workforce-jpa/.../ScheduleAssignment.java`).
- Le catalogue de machines physiques existe avec site, code, nom, catégorie, activation, dépôt et API CRUD (`01-workforce-jpa/.../Machine.java`; `03-workforce-starter-parent/.../MachineService.java`).
- `MachineShiftRequirement` définit la machine, le shift, les jours/périodes, le nombre exact d’opérateurs, les compétences/niveaux et les qualifications requises (`01-workforce-jpa/.../MachineShiftRequirement.java`; `03-workforce-starter-parent/.../MachineShiftRequirementService.java`).
- Les compétences/niveaux et qualifications machine sont filtrés sur l’intervalle complet du shift, y compris les shifts traversant minuit. Les exigences de compétences des postes sont également validées sur toutes les dates touchées par le shift.
- Les indisponibilités obligatoires, blocs et congés approuvés sont transmis au solveur. Les fenêtres positives obligatoires filtrent les candidats et sont recontrôlées indépendamment ; les fenêtres souples et préférences employé produisent des coûts d’affectation.
- Les règles de repos hebdomadaire et de maximum de nuits sont maintenant mappées au solveur. `min_weekly_rest` s’applique aux semaines civiles complètes et suppose des tâches à horaires fixes. L’équité est normalisée par FTE. La décision métier retient le minimum contractuel hebdomadaire comme référence des heures supplémentaires ; solveur et métrique utilisent ce seuil.
- La soumission et l’import des résultats passent par le service séparé `plan-service` (`ScheduleService.java:169-179,280-365`). Workforce utilise le contrat générique multi-rôles de Plan Core ; les règles de repos et de charge filtrée sont implémentées dans Plan Core, dont les tests d’intégration restent à exécuter avec Workforce.

## Modèle cible proposé

1. **Machine** : équipement physique appartenant à un site, identifié par code, nom, type/catégorie et état actif. Ses exigences de compétences (avec niveau minimal) et de qualifications requises sont configurables. Les qualifications doivent être valides pendant tout le shift.
2. **MachineShiftRequirement** : associe une machine à un shift et à un jour type ou une période datée, et définit le nombre d’opérateurs requis. Cela permet de planifier une machine seulement sur les shifts où elle fonctionne et de faire varier sa couverture dans le temps.
3. **Affectation de Team** : enregistre les Teams sélectionnées pour chaque occurrence jour/shift du planning. Chaque opérateur affecté doit être membre valide d’une Team sélectionnée ce jour-là. Le moteur peut sélectionner plusieurs Teams pour un shift si nécessaire.
4. **ScheduleAssignment** : conserve une ligne par opérateur affecté et ajoute les références de machine et de Team. Le constructeur actuel crée une tâche distincte par opérateur requis, chaque tâche demandant les rôles employé, machine et Team.
5. **Compatibilité** : les besoins historiques par poste continuent d’utiliser le parcours existant. Les nouvelles règles machine sont activées par les nouveaux besoins machine ; migration de données sans conversion automatique hasardeuse.

## Étapes

### 1. Ajouter le domaine machine et ses besoins de couverture

- **Déjà implémenté :** entité, dépôt, DTO, mapper, API, service et contrôleur CRUD de `Machine`, avec validation tenant/site et désactivation logique.
- **Déjà implémenté :** entité, dépôt, DTO, mapper, API, service et contrôleur CRUD de `MachineShiftRequirement`, avec validation des références tenant/site, des jours/périodes, du nombre d’opérateurs, des compétences et des qualifications.
- Valider l’appartenance au tenant/site, les références actives, les compétences/qualifications uniques, les niveaux, les dates, les shifts et les nombres d’opérateurs.
- Ajouter les associations de machine et Team aux entités et DTOs de planning. Prévoir les contraintes d’unicité/index, les séquences et la migration de schéma compatibles avec les données existantes.
- Tests unitaires de validation et tests de persistance/API pour création, modification, références invalides et accès tenant.

**Validation à lancer après implémentation :** `mvn -pl 03-workforce-starter-parent -am test`

### 2. Réutiliser les capacités Plan Core et borner les moteurs

- Le contrat Plan Core existant sait déjà représenter plusieurs rôles de ressources par tâche, une demande de plusieurs ressources employés et les ressources affectées par rôle dans le résultat (`02-wams-core/08-plan-core/02-plan-shared/.../Task.java`, `ResourceRequirement.java`, `response/Assignment.java`). Ne pas ajouter de champs spécifiques Workforce au contrat générique.
- **Déjà implémenté :** tâches par opérateur avec les rôles employé, machine et Team, identifiants déterministes, capacité machine et interdiction des chevauchements d’opérations sur la même machine.
- Utiliser les ressources Team comme rôle distinct et `forbidden_pair` pour exclure les paires employé/Team non membres. Une Team est sélectionnée par tâche opérateur ; plusieurs Teams peuvent donc couvrir des machines différentes au même shift, sans objet d’équipe consolidé par occurrence.
- Le moteur Timefold déclare ne pas supporter les tâches multi-ressources (`TimefoldCapabilities`). Les plannings avec machines doivent donc utiliser CP-SAT ; `auto` est acceptable uniquement si la sélection confirme CP-SAT. Un choix explicite de Timefold doit être rejeté avec une explication visible en préflight/options, jamais ignoré silencieusement.
- **Déjà implémenté :** Plan Core ajoute `AVOID_RESOURCE`, son calcul CP-SAT et un `taskScope` optionnel à `max_load_per_period` ; le contrat générique ne reçoit pas de champ spécifique à Workforce.

**Dépendance :** conserver la compatibilité avec le contrat Plan Core actuellement publié et vérifier les capacités CP-SAT/auto à l’intégration ; ne faire évoluer le service Plan Core que si les tests démontrent qu’une contrainte générique existante ne couvre pas le besoin.

### 3. Construire, importer et vérifier les plannings machine

- Étendre `PlanningRequestBuilder` pour générer les tâches par machine/shift/date, construire les ressources machine et employés et relier les équipes et exigences au résultat de façon déterministe.
- **Déjà implémenté :** disponibilité positive obligatoire comme fenêtre autorisée, à partir des calendriers récurrents et des blocs datés ; la règle est partagée par le générateur et le vérificateur indépendant et gère les shifts passant minuit.
- **Déjà implémenté :** disponibilité positive non obligatoire comme préférence souple, en complément des indisponibilités obligatoires, blocs et congés approuvés.
- **Partiellement implémenté :** repos hebdomadaire et limite de nuits sont envoyés à CP-SAT et recontrôlés. Les semaines incomplètes sont exclues du repos hebdomadaire ; l’harmonisation des autres règles avec les shifts transfrontaliers et les heures contractuelles doit encore être auditée.
- **Déjà implémenté :** l’import interprète les ressources par rôle et persiste l’employé, la machine et la Team après contrôle des références, des contrats et de l’adhésion ; le vérificateur indépendant recontrôle couverture machine, machine/shift, qualifications, adhésion, cohérence de Team et chevauchements.
- **Déjà implémenté :** les métriques calculent la couverture des opérateurs machine ; le rapport et l’export de rapport l’exposent. Les findings de couverture et de conflit indiquent l’objet concerné, et la vue planning regroupe les affectations machine par jour/shift.
- **Reste à compléter :** tests d’intégration de l’import et vérification des besoins non couverts, ainsi que l’audit de tous les chemins manuels et de réoptimisation.
- Transformer toute donnée qui rendrait le résultat non sûr en finding bloquant de préflight ; garder les écarts informatifs comme avertissements.

**Validation à lancer après implémentation :** `mvn -pl 03-workforce-starter-parent -am test`

### 4. Optimiser les objectifs préférentiels

- Conserver comme contraintes strictes : opérateurs requis, compétences/qualifications valides, disponibilité obligatoire, absence de chevauchements, repos minimal, limites contractuelles configurées et cohérence des Teams.
- **Partiellement implémenté :** le solveur reçoit les préférences positives/négatives, un objectif de charge maximale des employés et la stabilité des affectations lorsqu’une solution de référence existe.
- Ajouter un objectif pondéré de réduction des heures supplémentaires, normaliser l’équité par les heures contractuelles/FTE et stabiliser aussi les Teams en réoptimisation.
- Distinguer les contraintes strictes des préférences dans le modèle et dans les scénarios de réoptimisation. Exposer les poids modifiables selon les mécanismes de scénarios déjà disponibles.
- Ajouter des tests de comparaison de solutions pour vérifier que modifier un poids change effectivement le score/la solution, sans relâcher une contrainte stricte.

**Validation :** tests unitaires des politiques de poids et tests solveur déterministes avec seed fixe ; vérifier les invariants stricts, la baisse d’heures supplémentaires quand une solution équivalente existe et l’équité sur des effectifs comparables.

### 5. Compléter l’interface et le résultat opérationnel

- **Implémenté :** écrans de gestion des machines et de leurs besoins par shift/période/opérateurs, y compris les compétences et qualifications, intégrés à la navigation et aux sept bundles i18n.
- **Implémenté :** vue planning regroupant jour → shift → machine → opérateurs/Teams avec plages horaires, métrique globale de couverture machine, findings bloquants/avertissements et identifiant de l’objet concerné. Les vues par employé et par poste restent disponibles.
- **Implémenté :** machine, Team et couverture machine sont exposées dans les vues et exports de rapport.
- **Reste à vérifier :** tests ciblés des services/UI pour affichage, filtres et exports ; cohérence des messages dans tous les bundles i18n.

**Validation à lancer après implémentation :** `mvn -pl 04-workforce-starter-ui -am test`

### 6. Vérification de bout en bout et compatibilité

- Tester un scénario usine multi-jours avec plusieurs shifts, machines simultanées, opérateurs multiples par machine, équipes, qualifications expirantes, disponibilité variable, congés et besoins impossibles à couvrir.
- Vérifier le cycle complet : préflight → génération asynchrone → import → validation → modification manuelle/réoptimisation → rapport/export.
- Vérifier qu’un planning historique par poste demeure lisible, modifiable et générable après migration.

**Validation finale à lancer :** `mvn verify` depuis la racine `01-workforce`, puis tests d’intégration avec Plan Core.

## Critères d’acceptation

- Chaque affectation identifie jour, shift, machine physique, Team et opérateur(s), et le nombre d’opérateurs correspond au besoin machine.
- Aucun opérateur n’est affecté sans compétence ou qualification valide, hors disponibilité autorisée, à des shifts qui se chevauchent, ou à une Team dont il n’est pas membre à cette date.
- Les règles obligatoires configurées sont appliquées par le solveur et recontrôlées indépendamment avant validation du planning.
- Les besoins non couverts et les conflits sont persistés et visibles ; aucune solution invalide n’est marquée comme validée.
- Les objectifs d’équité, de stabilité, de préférences et de réduction des heures supplémentaires influencent réellement le score sans contourner les règles strictes.
- Les plannings existants par poste restent compatibles et les libellés utilisateur restent dans les bundles i18n.
