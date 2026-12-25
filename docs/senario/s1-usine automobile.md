# WORKFORCE PLAN
# Scénario de référence : usine automobile multi-projets et multi-lignes

## 1. Présentation générale de l'usine

L'usine automobile AUTOFACTORY est un complexe industriel qui fabrique plusieurs modèles de véhicules pour différents marchés et constructeurs.

Elle fonctionne 24h/24, 6 jours par semaine, avec trois équipes de production et plusieurs ateliers spécialisés.

### 1.1 Capacité industrielle

| Indicateur | Valeur |
|---|---:|
| Surface industrielle | 180 000 m² |
| Départements | 8 |
| Ateliers de production | 12 |
| Lignes de production | 15 |
| Machines et équipements | 240 |
| Employés | 850 |
| Équipes de travail | 36 |
| Compétences différentes | 65 |
| Types de postes | 3 |
| Durée d'un poste | 8 heures |
| Jours de production | 6 jours/semaine |
| Capacité cible | 450 véhicules/jour |

### 1.2 Organisation des départements

L'usine est organisée autour des départements suivants :

1. Emboutissage : fabrication des pièces de carrosserie.
2. Carrosserie : assemblage et soudage de la structure.
3. Peinture : préparation et peinture des carrosseries.
4. Assemblage mécanique : moteur, transmission et suspension.
5. Assemblage électrique : câblage et équipements électroniques.
6. Montage final : assemblage général du véhicule.
7. Contrôle qualité : inspections et essais.
8. Logistique : approvisionnement, stockage et alimentation des lignes.

Chaque département possède ses propres responsables, équipes, machines, calendriers et contraintes opérationnelles.

---

## 2. Les projets de production

L'usine doit gérer simultanément plusieurs projets de fabrication.

Chaque projet correspond à un modèle de véhicule ou à une commande industrielle particulière.

### Projet P1 — Véhicule thermique V1

- Quantité : 2 000 véhicules.
- Date de livraison : 30 jours.
- Priorité : haute.
- Cadence cible : 100 véhicules/jour.

Principales caractéristiques :
- Moteur thermique.
- Transmission mécanique.
- Carrosserie standard.
- Équipements électroniques classiques.

### Projet P2 — Véhicule électrique EV2

- Quantité : 1 500 véhicules.
- Date de livraison : 35 jours.
- Priorité : très haute.
- Cadence cible : 75 véhicules/jour.

Particularités :
- Batterie haute tension.
- Moteur électrique.
- Système électronique spécifique.
- Personnel habilité aux interventions sur systèmes haute tension.
- Contrôles électriques renforcés.

### Projet P3 — SUV hybride H3

- Quantité : 1 200 véhicules.
- Date de livraison : 40 jours.
- Priorité : normale.
- Cadence cible : 60 véhicules/jour.

Particularités :
- Groupe motopropulseur hybride.
- Carrosserie spécifique.
- Assemblage thermique et électrique.
- Calibration électronique particulière.

### Projet P4 — Véhicule utilitaire U4

- Quantité : 900 véhicules.
- Date de livraison : 45 jours.
- Priorité : haute.
- Cadence cible : 45 véhicules/jour.

Particularités :
- Structure renforcée.
- Pièces de carrosserie spécifiques.
- Capacité de charge différente.
- Ligne de montage adaptée.

### Projet P5 — Série spéciale S5

- Quantité : 300 véhicules.
- Date de livraison : 20 jours.
- Priorité : critique.
- Cadence cible : 30 véhicules/jour.

Particularités :
- Configuration personnalisée.
- Options spécifiques.
- Composants provenant de fournisseurs spécialisés.
- Contrôle qualité supplémentaire.

Les cinq projets sont exécutés simultanément et partagent une partie des ressources industrielles.

---

## 3. Organisation des lignes de production

L'usine possède 15 lignes réparties entre les différents ateliers.

| Atelier | Ligne | Fonction |
|---|---|---|
| Emboutissage | L01 | Panneaux latéraux |
| Emboutissage | L02 | Portières et capots |
| Carrosserie | L03 | Assemblage châssis |
| Carrosserie | L04 | Soudage structure |
| Carrosserie | L05 | Assemblage carrosserie |
| Peinture | L06 | Préparation |
| Peinture | L07 | Application peinture |
| Peinture | L08 | Séchage et finition |
| Mécanique | L09 | Moteur et transmission |
| Mécanique | L10 | Suspension et freinage |
| Électrique | L11 | Câblage |
| Électrique | L12 | Batterie et électronique |
| Montage final | L13 | Assemblage général |
| Montage final | L14 | Finition et équipements |
| Qualité | L15 | Inspection et validation |

Certaines lignes sont spécialisées, tandis que d'autres peuvent être configurées pour plusieurs modèles de véhicules après changement d'outillage et de paramètres.

### 3.1 Machines partagées

Plusieurs équipements sont utilisés par différents projets :

- Robots de soudage.
- Presses d'emboutissage.
- Centres d'usinage.
- Cabines de peinture.
- Fours de séchage.
- Bancs de calibration.
- Équipements de diagnostic électronique.
- Bancs de test moteur.
- Bancs de test batterie.
- Ponts élévateurs.
- Équipements de contrôle dimensionnel.

Exemple :

Le banc de calibration électronique est partagé entre P1, P2 et P3.

Il ne peut traiter qu'un véhicule à la fois et nécessite un changement de configuration entre deux modèles.

Le planning doit donc gérer :
- La disponibilité du banc.
- La compatibilité avec le modèle.
- La durée de calibration.
- Le temps de changement de configuration.
- La disponibilité d'un technicien qualifié.

---

## 4. Décomposition de la fabrication d'un véhicule

La fabrication d'un véhicule est modélisée comme un ensemble d'opérations industrielles dépendantes.

Chaque opération possède :
- Un identifiant.
- Un projet.
- Une ligne ou un poste de travail.
- Une durée.
- Une quantité à produire.
- Des ressources nécessaires.
- Des compétences requises.
- Des contraintes de démarrage.
- Des opérations précédentes.
- Des conditions de validation.

### 4.1 Phase A — Emboutissage

Objectif : fabriquer les composants métalliques de la carrosserie.

Opérations :

| Opération | Description | Durée indicative |
|---|---|---:|
| A01 | Préparation des tôles | 30 min/lot |
| A02 | Découpe | 20 min/lot |
| A03 | Emboutissage | 45 min/lot |
| A04 | Contrôle dimensionnel | 15 min/lot |
| A05 | Stockage intermédiaire | Selon capacité |

Ressources :
- Presse hydraulique.
- Presse mécanique.
- Robot de manutention.
- Opérateurs d'emboutissage.
- Contrôleurs qualité.

Contraintes :
- Chaque presse possède une capacité maximale.
- Les moules doivent être compatibles avec les pièces.
- Le changement de moule nécessite un temps de préparation.
- Certaines pièces nécessitent un contrôle avant transfert.
- Les lots doivent être disponibles avant le démarrage de la carrosserie.

### 4.2 Phase B — Carrosserie

Objectif : assembler la structure métallique du véhicule.

Opérations :

| Opération | Description |
|---|---|
| B01 | Préassemblage du plancher |
| B02 | Assemblage des côtés |
| B03 | Soudage du châssis |
| B04 | Assemblage du toit |
| B05 | Montage des portières |
| B06 | Contrôle géométrique |
| B07 | Validation de la carrosserie |

Contraintes :
- Les composants A doivent être disponibles.
- Les robots de soudage doivent être configurés pour le modèle.
- Certaines opérations nécessitent deux opérateurs simultanément.
- Un contrôleur qualité doit valider la géométrie.
- Une carrosserie non conforme retourne vers une opération de correction.

### 4.3 Phase C — Peinture

Objectif : appliquer les traitements et la peinture.

Opérations :

| Opération | Description |
|---|---|
| C01 | Nettoyage |
| C02 | Traitement anticorrosion |
| C03 | Application primaire |
| C04 | Application peinture |
| C05 | Séchage |
| C06 | Finition |
| C07 | Contrôle visuel |

Contraintes :
- Le traitement nécessite une température et une durée contrôlées.
- Le four possède une capacité limitée.
- Les couleurs identiques peuvent être regroupées pour limiter les changements.
- Un temps minimal de séchage doit être respecté.
- Les véhicules doivent être compatibles avec la cabine.
- Les défauts de peinture déclenchent une opération de reprise.

### 4.4 Phase D — Assemblage mécanique

Objectif : intégrer les composants mécaniques.

Opérations :
- D01 : préparation du moteur ou du groupe électrique.
- D02 : montage de la transmission.
- D03 : installation de la suspension.
- D04 : installation du système de freinage.
- D05 : montage des roues.
- D06 : assemblage du groupe motopropulseur.
- D07 : installation dans le véhicule.
- D08 : contrôle mécanique.

Contraintes :
- Les composants doivent être disponibles.
- Certains équipements nécessitent un pont élévateur.
- Les opérateurs doivent disposer des qualifications adaptées.
- Les composants doivent correspondre à la variante du véhicule.
- Certaines opérations peuvent être réalisées en parallèle.

### 4.5 Phase E — Assemblage électrique

Objectif : installer les composants électriques et électroniques.

Opérations :
- E01 : préparation du faisceau électrique.
- E02 : installation du câblage.
- E03 : montage des calculateurs.
- E04 : installation des capteurs.
- E05 : installation de la batterie.
- E06 : raccordement électrique.
- E07 : diagnostic électronique.
- E08 : validation électrique.

Contraintes :
- Les opérations haute tension nécessitent une habilitation spécifique.
- Les bancs de diagnostic sont partagés.
- Les calculateurs doivent être compatibles avec la version du véhicule.
- Les tests doivent être validés avant le montage final.

### 4.6 Phase F — Montage final

Objectif : assembler les différents sous-ensembles pour obtenir le véhicule complet.

Opérations :
- F01 : préparation de la carrosserie peinte.
- F02 : intégration du groupe motopropulseur.
- F03 : montage du tableau de bord.
- F04 : montage des sièges.
- F05 : installation des vitrages.
- F06 : montage des équipements intérieurs.
- F07 : montage des équipements extérieurs.
- F08 : raccordements finaux.
- F09 : démarrage et première mise en route.

Cette phase dépend de plusieurs ateliers.

Exemple : F02 ne peut démarrer que lorsque la carrosserie est disponible et que le groupe motopropulseur est validé.

### 4.7 Phase G — Contrôle qualité

Opérations :
- G01 : contrôle visuel.
- G02 : contrôle mécanique.
- G03 : contrôle électrique.
- G04 : diagnostic électronique.
- G05 : test de freinage.
- G06 : test dynamique.
- G07 : contrôle final.
- G08 : libération du véhicule.

Un véhicule ne peut être livré qu'après validation de toutes les étapes obligatoires.

En cas de non-conformité, le véhicule est orienté vers une opération de correction, puis repasse les contrôles concernés.

---

## 5. Dépendances entre opérations

La fabrication n'est pas une simple succession d'opérations.

Elle comporte des dépendances complexes entre lignes, ateliers et projets.

### Exemple 1 — Dépendance AND

Le montage final F02 nécessite :
- Une carrosserie peinte et validée.
- Un groupe motopropulseur disponible.
- Un sous-ensemble électrique préparé.

Les trois conditions doivent être satisfaites avant le démarrage.

### Exemple 2 — Dépendance OR

Une pièce peut être fabriquée :
- Sur la ligne L01.
- Ou sur la ligne L02 si celle-ci dispose de l'outillage compatible.

Le planificateur doit sélectionner la meilleure possibilité.

### Exemple 3 — Dépendance quantitative

Le montage final nécessite :
- 4 roues.
- 1 moteur.
- 1 transmission.
- 1 batterie selon le modèle.
- 1 jeu de faisceaux.

La disponibilité d'une quantité insuffisante ne doit pas autoriser la production de la quantité totale.

### Exemple 4 — Dépendance temporelle

Après peinture, un temps minimal de séchage doit être respecté avant certaines opérations de finition.

### Exemple 5 — Dépendance qualité

Un lot ne peut être transmis à l'atelier suivant que si le contrôle qualité est validé.

### Exemple 6 — Dépendance inter-projets

Le projet P5 utilise un composant électronique également fabriqué pour P2.

La disponibilité de ce composant dépend donc de la planification de P2 et de P5.

Le système doit gérer les priorités et les quantités réservées pour chaque projet.

---

## 6. Gestion des employés et des équipes

L'usine possède 850 employés répartis en 36 équipes.

Chaque employé possède :
- Un matricule.
- Une fonction.
- Une équipe principale.
- Plusieurs compétences.
- Des niveaux de qualification.
- Des habilitations.
- Un calendrier de disponibilité.
- Un historique d'affectation.
- Des limites contractuelles de travail.

### 6.1 Exemples de compétences

| Compétence | Niveau requis |
|---|---|
| Soudage industriel | 1 à 4 |
| Robotique industrielle | 1 à 4 |
| Emboutissage | 1 à 3 |
| Peinture industrielle | 1 à 3 |
| Assemblage mécanique | 1 à 4 |
| Diagnostic électronique | 1 à 4 |
| Haute tension | Certifié |
| Contrôle qualité | 1 à 4 |
| Maintenance électrique | 1 à 4 |
| Maintenance mécanique | 1 à 4 |
| Conduite de chariot | Certifié |

Un poste de travail peut nécessiter plusieurs compétences simultanément.

Exemple :

Une opération de diagnostic haute tension nécessite :
- Un technicien électronique niveau 3.
- Une habilitation haute tension valide.
- Un opérateur supplémentaire si la procédure l'impose.

### 6.2 Organisation des équipes

Chaque équipe possède :
- Un responsable.
- Un ensemble d'employés.
- Des compétences collectives.
- Un calendrier.
- Un poste de travail habituel.
- Des règles de composition.

Les équipes peuvent être fixes ou flexibles selon le département.

Certaines opérations peuvent nécessiter une équipe complète, tandis que d'autres permettent d'affecter individuellement des employés.

### 6.3 Gestion des postes

| Poste | Horaire |
|---|---|
| S1 | 06:00 – 14:00 |
| S2 | 14:00 – 22:00 |
| S3 | 22:00 – 06:00 |

Contraintes :
- Respect des temps de repos.
- Disponibilité réelle des employés.
- Limites d'heures supplémentaires.
- Rotation des équipes.
- Habilitations valides.
- Présence obligatoire d'un responsable sur certaines lignes.

Le système doit pouvoir gérer des calendriers différents pour les employés, les équipes, les machines et les lignes.

---

## 7. Gestion des ressources et des capacités

Chaque opération consomme plusieurs ressources.

Exemple : opération de soudage du châssis.

Ressources nécessaires :
- 1 robot de soudage.
- 1 poste de fixation.
- 2 opérateurs qualifiés.
- 1 opérateur de supervision.
- 1 jeu de composants métalliques.

L'opération ne peut démarrer que si toutes les ressources obligatoires sont disponibles.

Certaines ressources sont consommées pendant toute l'opération, d'autres uniquement pendant une partie de celle-ci.

Le système doit distinguer :
- Ressources obligatoires.
- Ressources alternatives.
- Ressources partagées.
- Ressources consommables.
- Ressources de capacité.
- Ressources humaines.
- Ressources matérielles.

### Capacité et parallélisme

Une cabine de peinture peut traiter plusieurs véhicules simultanément, dans une limite de capacité.

Un banc de diagnostic peut traiter un seul véhicule.

Un opérateur peut intervenir sur plusieurs tâches uniquement si leurs périodes ne se chevauchent pas et si les règles de sécurité l'autorisent.

Le moteur doit prendre en compte la capacité réelle des ressources, pas seulement leur disponibilité binaire.

---

## 8. Approvisionnement et gestion des matériaux

L'usine reçoit des composants de plusieurs fournisseurs.

Exemples :
- Moteurs.
- Batteries.
- Calculateurs.
- Pneumatiques.
- Sièges.
- Vitrages.
- Faisceaux électriques.
- Tôles.
- Peintures.

Chaque composant possède :
- Une quantité en stock.
- Une quantité réservée.
- Un délai d'approvisionnement.
- Une date de réception prévue.
- Une compatibilité avec les modèles.
- Une quantité de consommation par véhicule.

### Exemple de situation

Le fournisseur de batteries annonce un retard de 48 heures.

Le projet P2 est affecté, mais les projets P1 et P3 peuvent continuer.

Le système doit :
1. Identifier les opérations dépendantes des batteries.
2. Calculer les quantités manquantes.
3. Identifier les véhicules concernés.
4. Proposer une réorganisation des séquences.
5. Évaluer l'impact sur les dates de livraison.
6. Proposer des scénarios alternatifs.

---

## 9. Gestion de la maintenance

Les machines possèdent des calendriers de maintenance préventive.

Exemple :

Le robot de soudage RBT-014 nécessite :
- Maintenance toutes les 500 heures.
- Inspection de sécurité hebdomadaire.
- Intervention corrective en cas de panne.

La maintenance peut être :
- Planifiée.
- Préventive.
- Corrective.
- Conditionnelle.

Le planning de production doit réserver les périodes de maintenance et éviter de programmer des opérations pendant ces périodes.

Lorsqu'une maintenance imprévue survient, le moteur doit rechercher les ressources alternatives et recalculer les opérations impactées.

---

## 10. Planification globale

Le système doit produire un planning cohérent à plusieurs niveaux.

### Niveau 1 — Planification stratégique

Horizon : 3 à 12 mois.

Objectifs :
- Capacité globale de l'usine.
- Répartition des projets.
- Besoins en ressources.
- Besoins en personnel.
- Capacité des ateliers.
- Dates prévisionnelles de livraison.

### Niveau 2 — Planification tactique

Horizon : 1 à 12 semaines.

Objectifs :
- Répartition des quantités par ligne.
- Allocation des machines.
- Allocation des équipes.
- Gestion des stocks.
- Gestion des goulots d'étranglement.
- Anticipation des besoins en compétences.

### Niveau 3 — Ordonnancement opérationnel

Horizon : heure, poste, journée ou semaine.

Objectifs :
- Ordre précis des opérations.
- Affectation des machines.
- Affectation des employés.
- Affectation des équipes.
- Respect des dépendances.
- Gestion des changements de série.
- Gestion des priorités.

Ces niveaux doivent être cohérents et partager les mêmes données de planification.

---

## 11. Gestion des événements et replanification dynamique

Le système doit réagir aux événements industriels.

### Événement A — Panne machine

Le robot de soudage principal tombe en panne pendant 12 heures.

Conséquences :
- Les opérations affectées sont identifiées.
- Les machines alternatives sont recherchées.
- Les opérateurs peuvent être réaffectés.
- Les projets impactés sont recalculés.
- Les nouvelles dates de livraison sont estimées.

### Événement B — Absence de personnel

Deux techniciens habilités haute tension sont absents.

Conséquences :
- Les opérations nécessitant cette qualification sont identifiées.
- Les employés disponibles et qualifiés sont recherchés.
- Les équipes peuvent être recomposées si les règles l'autorisent.
- Les contraintes de repos et de temps de travail sont conservées.

### Événement C — Commande urgente

Un client demande 100 véhicules supplémentaires avec une livraison dans 10 jours.

Le système doit évaluer :
- Les capacités disponibles.
- Les ressources supplémentaires nécessaires.
- Les commandes qui seraient retardées.
- Les heures supplémentaires éventuelles.
- Les scénarios d'acceptation ou de refus.

### Événement D — Défaut qualité

Un lot de carrosseries est bloqué après contrôle.

Le système doit :
- Suspendre les opérations dépendantes.
- Identifier les lots concernés.
- Rechercher les opérations de reprise.
- Recalculer les disponibilités.
- Évaluer les impacts sur les projets.

### Événement E — Retard fournisseur

Un composant électronique arrive avec trois jours de retard.

Le système doit identifier les opérations qui peuvent être avancées, décalées ou réorganisées sans créer de conflits.

---

## 12. Simulation et scénarios What-if

Le planificateur doit pouvoir créer plusieurs scénarios sans modifier le planning officiel.

Exemple :

| Scénario | Description |
|---|---|
| S0 | Planning initial |
| S1 | Ajout d'une équipe de nuit |
| S2 | Utilisation d'une machine alternative |
| S3 | Report du projet P3 |
| S4 | Priorité maximale au projet P5 |
| S5 | Heures supplémentaires autorisées |
| S6 | Livraison fournisseur retardée |

Chaque scénario doit fournir :
- Quantité produite.
- Taux d'utilisation des machines.
- Taux d'utilisation des employés.
- Retards prévisionnels.
- Heures supplémentaires.
- Coût estimé.
- Goulots d'étranglement.
- Opérations non planifiées.
- Nombre de conflits.
- Impact sur les autres projets.

Le planificateur doit pouvoir comparer les scénarios et sélectionner celui qui répond le mieux aux objectifs industriels.

---

## 13. Fonctionnalités attendues de Workforce Plan

### Tableau de bord usine

Vue globale :
- Projets en cours.
- Production prévue et réalisée.
- Capacité disponible.
- Machines indisponibles.
- Employés disponibles.
- Opérations en retard.
- Alertes et conflits.
- Goulots d'étranglement.

### Planning multi-projets

Vue Gantt :
- Projets.
- Lots.
- Opérations.
- Dépendances.
- Jalons.
- Dates prévues.
- Dates réelles.

### Planning des lignes

Pour chaque ligne :
- Ordre des opérations.
- Charge prévue.
- Capacité.
- Changements de série.
- Temps d'arrêt.
- Disponibilité.

### Planning des machines

Pour chaque machine :
- Calendrier.
- Affectations.
- Maintenance.
- Temps de fonctionnement.
- Temps d'arrêt.
- Utilisation.
- Opérations en attente.

### Planning des équipes

Pour chaque équipe :
- Calendrier.
- Poste.
- Affectations.
- Charge.
- Compétences.
- Disponibilité.
- Responsable.

### Planning individuel

Pour chaque employé :
- Calendrier.
- Compétences.
- Affectations.
- Temps travaillé.
- Temps de repos.
- Disponibilité.
- Historique.

### Gestion des dépendances

Visualisation graphique des dépendances entre :
- Projets.
- Opérations.
- Lots.
- Composants.
- Ressources.

### Gestion des conflits

Le système doit expliquer :
- Pourquoi une opération ne peut pas être planifiée.
- Quelle ressource est indisponible.
- Quelle compétence manque.
- Quelle dépendance n'est pas satisfaite.
- Quel retard est provoqué.
- Quelles alternatives sont possibles.

---

## 14. Scénario de stress test global

Le planificateur doit être capable de traiter simultanément les événements suivants :

1. Le robot de soudage principal tombe en panne pendant 12 heures.
2. Deux techniciens haute tension sont absents.
3. Le fournisseur de batteries annonce 48 heures de retard.
4. Une commande urgente de 100 véhicules doit être intégrée.
5. Le banc de calibration électronique est saturé.
6. Une équipe de nuit est indisponible.
7. Un lot de carrosseries est bloqué pour non-conformité.
8. Une maintenance préventive doit être avancée.
9. Le projet P5 doit conserver sa date de livraison.
10. Le projet P2 devient prioritaire.

Le moteur doit analyser l'ensemble des impacts et proposer plusieurs plans alternatifs.

Il doit notamment :
- Préserver les opérations terminées.
- Éviter de déplacer inutilement les opérations en cours.
- Respecter les contraintes de sécurité et de qualification.
- Réserver les ressources critiques.
- Réorganiser les opérations indépendantes.
- Identifier les nouveaux goulots d'étranglement.
- Calculer les retards prévisionnels.
- Comparer les scénarios.
- Présenter les arbitrages au responsable de production.

Le système ne doit jamais présenter un planning comme réalisable si des contraintes obligatoires restent violées.

---

## 15. Critères de réussite

Workforce Plan doit démontrer sa capacité à :

1. Planifier simultanément les cinq projets.
2. Gérer les 15 lignes de production.
3. Allouer les machines et équipements partagés.
4. Affecter les employés selon leurs compétences.
5. Respecter les calendriers individuels et collectifs.
6. Gérer les dépendances complexes.
7. Respecter les contraintes de capacité.
8. Gérer les matières et composants disponibles.
9. Intégrer les opérations de maintenance.
10. Détecter les conflits.
11. Générer plusieurs scénarios.
12. Replanifier après des événements imprévus.
13. Expliquer les décisions de planification.
14. Comparer les résultats et les performances des scénarios.

## 16. Objectif final

Ce scénario représente le cas industriel de référence pour concevoir, développer et valider Workforce Plan.

Il doit servir de base pour :

- Définir le modèle métier.
- Définir les capacités de planification.
- Concevoir les contraintes d'optimisation.
- Valider le moteur de planification.
- Concevoir les interfaces de pilotage.
- Définir les scénarios de test.
- Mesurer la qualité des résultats.

**Vision : Workforce Plan doit être capable de planifier une usine automobile complète, de la matière première jusqu'au véhicule fini, en optimisant simultanément la production, les machines, les équipes, les employés et les ressources partagées.**

---

## 17. Fiche de test (scripts SQL S1)

Site `AUTOFACTORY`, à échelle réduite : 192 employés, 24 équipes, 34 machines, 5 projets, 35 chaînes, 5 commandes actives et une commande urgente inactive. Les postes « S1 / S2 / S3 » du §6.3 sont les postes Matin, Après-midi et Nuit.

### Chargement (pgAdmin)

1. Démarrer les applications Workforce et APS une fois (création des tables et séquences).
2. Dans le *Query Tool* de la base de l'application, ouvrir puis exécuter **en entier** (F5), dans cet ordre, depuis `00-root/04-plan/scripts/` :
   1. `S1-Automotive-Workforce-seed.sql`
   2. `S1-Automotive-APS-seed.sql`
3. En cas d'erreur, exécuter `ROLLBACK;` avant de relancer : rien n'a été inséré.

Les dates sont relatives au **premier lundi après le jour d'exécution** (noté J0). Relancer le script la même semaine n'ajoute pas de doublon ; le relancer une semaine plus tard ajoute une nouvelle fenêtre. Ces scripts n'ont **jamais été exécutés** : seuls les noms de tables, colonnes, séquences et valeurs d'énumération ont été contrôlés contre le code.

Contrôle après chargement (attendu : 192, 34, 24, 35) :

```sql
SELECT (SELECT count(*) FROM "plan-workforce".t_employee e JOIN "plan-workforce".t_site s ON s.id = e.site_id WHERE s.code = 'AUTOFACTORY') AS employees,
       (SELECT count(*) FROM "plan-workforce".t_machine m JOIN "plan-workforce".t_site s ON s.id = m.site_id WHERE s.code = 'AUTOFACTORY') AS machines,
       (SELECT count(*) FROM "plan-workforce".t_team t JOIN "plan-workforce".t_site s ON s.id = t.site_id WHERE s.code = 'AUTOFACTORY') AS teams,
       (SELECT count(*) FROM "plan-aps".t_production_line WHERE code LIKE 'S1-%') AS lines;
```

### Plannings créés (brouillons)

| Code | Période | Production | Besoins non couverts | Durée de calcul |
|---|---|---|---|---|
| `AF-STAFF-<J0>` | 14 jours | non | autorisés | 120 s |
| `AF-PROD-<J0>` | 7 jours | oui | autorisés | 900 s |

### Cas de test

| N° | Action | Résultat attendu |
|---|---|---|
| A1 | Préflight puis génération de `AF-STAFF` | Calcul terminé ; taux de couverture **à observer** |
| A2 | Contrôler les personnes | Aucune double affectation, 11 h de repos, 8 h par jour, 48 h par semaine, 6 jours consécutifs et 4 nuits par semaine au maximum |
| A3 | Contrôler les absences (`AF-MEC-M03` J0+1 3 jours, `AF-ELE-A02` J0+2 2 jours, `AF-BOD-N04` J0 1 nuit, `AF-QUA-M05` J0+7 5 jours) | Ces personnes ne sont pas affectées sur ces périodes |
| A4 | Contrôler les maintenances (`RBT-014` J0+2 14 h, 4 h ; `OVEN-01` J0+4 22 h, 8 h ; `CALIB-BENCH-01` J0+1 6 h, 3 h) | La machine n'est pas planifiée sur les postes touchés |
| A5 | Préflight puis génération de `AF-PROD` | Calcul terminé ; saturation du banc de calibration et retards **à observer** |
| A6 | Contrôler les opérateurs des runs | Compétences et habilitations exigées par la machine respectées |
| A7 | Événement A (panne `RBT-014`, J0+1 8 h, 12 h) ou B (absence de `AF-ELE-M01` et `AF-ELE-A01`, J0+2) : décommenter le bloc en fin du script Workforce, réexécuter le script entier, recalculer | La machine ou les personnes ne sont plus affectées sur la période ; l'impact est **à observer** |
| A8 | Événement C : activer la commande `S1-CMD-URG-100` (100 véhicules, échéance J+10), puis créer un planning avec production de **14 jours** (J0 à J0+13) et le calculer | La commande entre dans le calcul ; son retard éventuel est **à observer**. Sur `AF-PROD` (7 jours), elle n'a aucun effet |

Les livraisons de batteries (retard 48 h) et de calculateurs (retard 72 h) sont déjà chargées en `DELAYED` : leur effet sur les chaînes est à observer.

### Limites

`AF-PROD` couvre 7 jours et chaque chaîne a un objectif **journalier** : les commandes dues après J0+6 (`S1-CMD-001` à `005`, J+20 à J+45) n'influencent pas ce calcul et aucun retard ne peut y apparaître.

Production du lundi au vendredi (`WEEKDAY`), chaînes modélisées par projet et par phase et non comme 15 lignes physiques, `home_project_id` des équipes non renseigné.
