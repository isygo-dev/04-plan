# Plan — pauses de shift : calcul par niveaux et paramétrage

## Objectif
Prendre en compte les pauses planifiées par shift (plusieurs pauses, heure de début et de fin) dans le calcul, de façon
paramétrable par planning, sans changer le comportement d'Edyra ni des plannings existants.

## Paramètres (par planning, écran « Options de génération », chacun avec un bouton « ? »)
| Paramètre | Valeurs | Effet |
|---|---|---|
| `breakLoadMode` | `IGNORE` (défaut), `NET_DURATION` (niveau 1), `SPLIT_BY_PERIOD` (niveau 2) | Mesure de charge des limites d'heures et de l'équité envoyée à Plan Core : `TICKS`, `NET_TICKS`, `NET_TICKS_SPLIT`. |
| `breakCoveragePolicy` | `MACHINE_STOPS` (défaut), `REPORT_WARNING`, `REPORT_BLOCKING`, `STAGGER` (niveau 3) | Contrôle de la couverture machine pendant les pauses ; `STAGGER` décale les pauses après l'import. |
| `breakStaggerWindowMinutes` | 0 à 180 (défaut 30) | Amplitude du décalage des pauses (`STAGGER`). |
| `breakMinPresentPercent` | 0 à 100 (défaut 50) | Part des opérateurs d'une machine qui doit rester présente pendant les pauses. |

## Plan Core (contrat partagé avec Edyra, rétrocompatible)
- `Task.breaks` facultatif (`TaskBreak(offsetTicks, lengthTicks)`) ; l'ancien constructeur à 20 arguments est conservé.
- `LoadMetric` : `NET_TICKS` (durée − pauses, comptée dans la période de départ) et `NET_TICKS_SPLIT` (idem, répartie par
  période pour les tâches à début fixe ; début variable : comme `NET_TICKS`).
- Un seul point de calcul : `NetLoad` (modèle CP-SAT, objectifs et contrôleurs). Sans pause ou avec `TICKS`/`COUNT`,
  les valeurs sont celles d'avant.

## Workforce
- Niveaux 1 et 2 : `PlanningRequestBuilder` envoie les pauses (une pause centrée si le shift n'a qu'une durée de pause)
  et choisit la mesure de charge. L'avertissement `SHIFT_PAUSE_NOT_MODELED` n'apparaît qu'en mode `IGNORE`.
- Niveau 3 : `BreakCoverage` (trous de couverture, décalage), `ScheduleVerifier` (constat `MACHINE_BREAK_COVERAGE_GAP`),
  `ScheduleService` (décalage à l'import, `break_offset_minutes` par affectation). Les trous ne bloquent jamais un import ni
  une modification manuelle ; seul `REPORT_BLOCKING` empêche la validation.
- Affichage : pauses en hachures sur le Gantt, décalage compris.

## Edyra
- `edyra.pilot.plan.teacher-load-metric` (`TICKS` par défaut, `NET_TICKS`, `NET_TICKS_SPLIT`) : mesure de la limite
  quotidienne des enseignants. Les leçons n'ont pas de pause : les trois mesures donnent la même limite aujourd'hui.

## Limites connues
- `STAGGER` est une rotation déterministe après le calcul, pas une optimisation du solveur.
- `NET_TICKS_SPLIT` ne répartit que les tâches à début fixe (cas des tâches de planning).
- Les textes d'aide sont traduits en français et en anglais ; les autres langues affichent l'anglais.

## Validation à lancer
- Plan Core : `mvn -pl 03-plan-starter-parent -am test` depuis `02-wams-core/08-plan-core`.
- Workforce : `mvn -pl 03-workforce-starter-parent,04-workforce-starter-ui -am test`.
- Edyra : `mvn -pl 03-edyra-pilot/03-pilot-starter-parent -am test` depuis `10-edyra`.
