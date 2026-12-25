# WORKFORCE PLAN
# SCÉNARIO INDUSTRIEL : USINE TEXTILE MULTI-PROJETS ET MULTI-LIGNES

## 1. Présentation générale de l'usine

L'entreprise TEXTILE FACTORY est une usine spécialisée dans la fabrication de vêtements pour différentes marques internationales et locales.

Elle travaille sur plusieurs collections simultanément :
- Vêtements de sport.
- Jeans et pantalons.
- T-shirts et polos.
- Chemises.
- Vestes.
- Vêtements professionnels.
- Vêtements personnalisés.

L'usine reçoit des commandes de plusieurs clients, avec des quantités, modèles, tissus, couleurs, tailles et dates de livraison différents.

Elle doit organiser ses ressources afin de respecter les délais tout en optimisant les coûts, la capacité des machines et la disponibilité des équipes.

### 1.1 Capacité de l'usine

| Indicateur | Valeur |
|---|---:|
| Départements | 9 |
| Ateliers | 12 |
| Lignes de confection | 18 |
| Machines de production | 420 |
| Employés | 650 |
| Équipes | 30 |
| Compétences | 55 |
| Postes de travail | 2 ou 3 selon atelier |
| Jours de production | 6 jours/semaine |
| Capacité moyenne | 12 000 pièces/jour |

Les valeurs sont fictives et servent à construire un scénario de validation.

## 2. Organisation de l'usine

L'usine est organisée en neuf départements.

| Département | Responsabilité |
|---|---|
| Approvisionnement | Réception des tissus et accessoires |
| Stockage | Gestion des matières premières |
| Bureau méthodes | Étude des modèles et gammes |
| Coupe | Découpe des tissus |
| Préparation | Préparation des composants |
| Confection | Assemblage des vêtements |
| Finition | Repassage et finition |
| Contrôle qualité | Inspection et validation |
| Emballage et expédition | Conditionnement et livraison |

Chaque département possède ses propres équipes, machines, calendriers, compétences et capacités.

Certains ateliers sont spécialisés, tandis que d'autres peuvent travailler sur plusieurs catégories de produits.

## 3. Les projets de production

L'usine gère simultanément six projets correspondant à différentes commandes clients.

### Projet P1 — Collection Sport

- Client : SportBrand.
- Produit : T-shirts techniques et shorts.
- Quantité : 30 000 pièces.
- Livraison : 25 jours.
- Priorité : très haute.
- Matière : polyester technique.
- Particularité : couture spécialisée et contrôle d'élasticité.

### Projet P2 — Collection Denim

- Client : DenimStyle.
- Produit : Jeans et pantalons.
- Quantité : 18 000 pièces.
- Livraison : 30 jours.
- Priorité : haute.
- Matière : denim.
- Particularité : lavage, délavage et accessoires métalliques.

### Projet P3 — Collection Casual

- Client : FashionGroup.
- Produit : Chemises et polos.
- Quantité : 25 000 pièces.
- Livraison : 35 jours.
- Priorité : normale.
- Matière : coton et mélanges.
- Particularité : nombreuses variantes de couleurs et de tailles.

### Projet P4 — Vêtements professionnels

- Client : IndustrialWear.
- Produit : Combinaisons et vestes professionnelles.
- Quantité : 12 000 pièces.
- Livraison : 20 jours.
- Priorité : critique.
- Matière : tissu résistant.

> **Note.** Le fichier d'origine s'arrêtait au milieu de la matière de P4. Tout ce qui suit est une **suite proposée, à valider** ; les chiffres sont fictifs. Elle est descriptive : ses lignes, cadences et événements ne sont pas ceux chargés par les scripts. **Pour tester, seule la « Fiche de test » en fin de document fait foi.**

- Particularité : coutures renforcées et contrôle de résistance.

### Projet P5 — Vestes

- Client : OutdoorCo.
- Produit : vestes.
- Quantité : 6 000 pièces.
- Livraison : 40 jours.
- Priorité : normale.
- Matière : tissu imperméable.

### Projet P6 — Série personnalisée

- Client : EventPrint.
- Produit : polos personnalisés.
- Quantité : 3 000 pièces.
- Livraison : 15 jours.
- Priorité : haute.
- Matière : coton.

## 4. Lignes de confection et cadences

Cadence en pièces par ligne et par poste. Deux postes par jour, 6 jours par semaine.

| Lignes | Projet | Cadence par ligne et par poste | Capacité par jour |
|---|---|---:|---:|
| L01 à L04 | P1 | 220 | 1 760 |
| L05 à L07 | P2 | 150 | 900 |
| L08 à L11 | P3 | 140 | 1 120 |
| L12 à L14 | P4 | 140 | 840 |
| L15 et L16 | P5 | 80 | 320 |
| L17 et L18 | P6 | 100 | 400 |

La coupe, la finition et le contrôle qualité ne sont pas chargés : le jeu de test se limite aux 18 lignes de confection.

## 5. Événements

1. Le tissu denim arrive avec 3 jours de retard.
2. Une ligne de P4 est en panne pendant 2 postes.
3. Commande urgente de 2 000 polos sous 10 jours.

## 6. Périmètre par rapport au moteur

| Besoin | Statut | Commentaire |
|---|---|---|
| Lignes, cadences, commandes, échéances, priorités | Couvert | Décision par jour et par poste |
| Tissus, stocks, livraisons | Couvert | Une matière par couleur si la couleur doit être suivie |
| Changement de couleur ou de modèle | Approché | Matrice de réglage, au sein d'un même projet |
| Variantes de tailles | Hors périmètre | Quantités agrégées par commande |
| Lots bloqués et reprise qualité | Hors périmètre | Porte qualité ouverte ou fermée seulement |

## 7. Fiche de test (scripts SQL S3)

Site `TEXTILE-FACTORY`, à échelle réduite : 142 employés, 25 machines, 13 compétences, 6 projets, 38 chaînes, 9 matières, 7 commandes. Les projets P5 (vestes) et P6 (personnalisés) sont des hypothèses.

### Chargement (pgAdmin)

1. Démarrer les applications Workforce et APS une fois (création des tables et séquences).
2. Dans le *Query Tool* de la base de l'application, ouvrir puis exécuter **en entier** (F5), dans cet ordre, depuis `00-root/04-plan/scripts/` :
   1. `S3-Textile-Workforce-seed.sql`
   2. `S3-Textile-APS-seed.sql`
3. En cas d'erreur, exécuter `ROLLBACK;` avant de relancer : rien n'a été inséré.

Les dates sont relatives au **premier lundi après le jour d'exécution** (noté J0). Relancer le script la même semaine n'ajoute pas de doublon ; le relancer une semaine plus tard ajoute une nouvelle fenêtre. Ces scripts n'ont **jamais été exécutés** : seuls les noms de tables, colonnes, séquences et valeurs d'énumération ont été contrôlés contre le code.

Contrôle après chargement (attendu : 142, 25, 38) :

```sql
SELECT (SELECT count(*) FROM "plan-workforce".t_employee e JOIN "plan-workforce".t_site s ON s.id = e.site_id WHERE s.code = 'TEXTILE-FACTORY') AS employees,
       (SELECT count(*) FROM "plan-workforce".t_machine m JOIN "plan-workforce".t_site s ON s.id = m.site_id WHERE s.code = 'TEXTILE-FACTORY') AS machines,
       (SELECT count(*) FROM "plan-aps".t_production_line WHERE code LIKE 'S3-%') AS lines;
```

### Plannings créés (brouillons)

| Code | Période | Production | Besoins non couverts | Durée de calcul |
|---|---|---|---|---|
| `TX-STAFF-<J0>` | 14 jours | non | autorisés | 120 s |
| `TX-PROD-<J0>` | 7 jours | oui | autorisés | 180 s |

### Cas de test

| N° | Action | Résultat attendu |
|---|---|---|
| T1 | Préflight puis génération de `TX-STAFF` | Calcul terminé ; couverture **à observer** |
| T2 | Contrôler les personnes | Aucune double affectation, 11 h de repos, 8 h par jour, 48 h par semaine, 6 jours consécutifs et 5 nuits par semaine au maximum |
| T3 | Contrôler absences et maintenances (`TX-CNF-M03` J0+1 3 jours ; `TX-CNF-A05` J0+2 2 jours ; `TX-CUP-N02` J0 2 nuits ; `TX-FIN-M04` J0+7 5 jours ; `CUT-AUTO-01` J0+2 6 h, 4 h ; `WASH-01` J0+3 14 h, 6 h ; `IRON-02` J0+4 6 h, 4 h) | Ni la personne ni les machines ne sont planifiées sur ces périodes |
| T4 | Préflight puis génération de `TX-PROD` | Calcul terminé ; quantités produites **à observer** |
| T5 | Contrôler la livraison denim `S3-DEL-DENIM-W1` (lundi J0, retard 48 h) | Sa quantité n'est pas utilisable avant mercredi. Le stock initial (5 941 m, minimum 540) couvre environ 5 runs de coupe (1 080 m chacun) : **l'effet peut être nul** |
| T6 | Contrôler la commande `S3-CMD-P4-URGENT` (6 000 pièces, J+5) | Retard projeté attendu par conception, **à observer** |

### Limites

Production du lundi au vendredi (`WEEKDAY`), `home_project_id` des équipes non renseigné. `TX-PROD` couvre 7 jours et chaque chaîne a un objectif **journalier** : seule la commande `S3-CMD-P4-URGENT` (J+5) est due dans la période ; les commandes `S3-CMD-001` à `006` (J+20 à J+35) n'influencent pas ce calcul.
