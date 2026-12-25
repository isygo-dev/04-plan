const fs=require('fs');
function load(p){const t=fs.readFileSync(p,'utf8');return {crlf:t.includes('\r\n'),t:t.replace(/\r\n/g,'\n')};}
function save(p,f){fs.writeFileSync(p,f.crlf?f.t.replace(/\n/g,'\r\n'):f.t);console.log('ok',p.split('/').pop());}
// 1. view
const jp='java/eu/isygoit/ui/plan/workforce/views/schedules/ScheduleDependencyGraphView.java';
const j=load(jp);
const start=j.t.indexOf('    private void render() {'), end=j.t.indexOf('    private void confirmConditionChange(');
const body=`    private void render() {
        removeAll();
        Map<Long, ScheduleDependencyGraphDto.Node> allNodes = graph.nodes().stream()
                .filter(node -> node.lineId() != null)
                .collect(Collectors.toMap(ScheduleDependencyGraphDto.Node::lineId, node -> node,
                        (first, ignored) -> first, LinkedHashMap::new));
        List<ScheduleDependencyGraphDto.Node> visible = allNodes.values().stream()
                .filter(node -> filters.projectId() == null || filters.projectId().equals(node.projectId()))
                .filter(node -> filters.lineId() == null || filters.lineId().equals(node.lineId()))
                .sorted(Comparator.comparing(ScheduleDependencyGraphDto.Node::projectName,
                                Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER))
                        .thenComparingInt(ScheduleDependencyGraphDto.Node::depth)
                        .thenComparing(ScheduleDependencyGraphDto.Node::lineName,
                                Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)))
                .toList();
        add(toolbar());
        if (visible.isEmpty()) {
            add(new Span(I18n.t("schedule.analytics.dependencies.empty")));
            return;
        }
        Map<Long, List<ScheduleDependencyGraphDto.Edge>> incoming = graph.edges().stream()
                .filter(edge -> allNodes.containsKey(edge.upstreamLineId()))
                .collect(Collectors.groupingBy(ScheduleDependencyGraphDto.Edge::downstreamLineId));
        visible.stream()
                .collect(Collectors.groupingBy(node -> Objects.requireNonNullElse(node.projectId(), 0L),
                        LinkedHashMap::new, Collectors.toList()))
                .values().forEach(nodes -> add(projectSection(nodes, incoming, allNodes)));
    }

    /** Help button, then the legend: one coloured tag per dependency type and per line status. */
    private Div toolbar() {
        Div toolbar = new Div();
        toolbar.addClassName("schedule-dependency-graph__legend");
        TYPES.forEach(type -> toolbar.add(tag(typeLabel(type), "type-" + type.toLowerCase(Locale.ROOT),
                I18n.t("schedule.analytics.dependencies.rule." + type,
                        I18n.t("schedule.analytics.dependencies.downstream"),
                        I18n.t("schedule.analytics.dependencies.upstream"), "N"))));
        toolbar.add(tag(I18n.t("schedule.analytics.dependencies.violated"), "violated", null));
        Button help = new Button(I18n.t("schedule.analytics.dependencies.help"), VaadinIcon.INFO_CIRCLE_O.create(),
                event -> showHelp());
        help.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL);
        toolbar.add(help);
        return toolbar;
    }

    /** One project: its lines in stage columns, read from left to right. */
    private Div projectSection(List<ScheduleDependencyGraphDto.Node> nodes,
                               Map<Long, List<ScheduleDependencyGraphDto.Edge>> incoming,
                               Map<Long, ScheduleDependencyGraphDto.Node> allNodes) {
        ScheduleDependencyGraphDto.Node first = nodes.get(0);
        Div section = new Div();
        section.addClassName("schedule-dependency-graph__project");
        section.getStyle().set("--project-color", color(first.projectId()));
        H3 title = new H3(Objects.toString(first.projectName(),
                I18n.t("schedule.analytics.unknownProject")));
        title.addClassName("schedule-dependency-graph__title");
        section.add(title);
        Div stages = new Div();
        stages.addClassName("schedule-dependency-graph__stages");
        Map<Integer, List<ScheduleDependencyGraphDto.Node>> byDepth = nodes.stream()
                .collect(Collectors.groupingBy(ScheduleDependencyGraphDto.Node::depth, TreeMap::new,
                        Collectors.toList()));
        int number = 0;
        for (List<ScheduleDependencyGraphDto.Node> stageNodes : byDepth.values()) {
            Div stage = new Div();
            stage.addClassName("schedule-dependency-graph__stage");
            Span header = new Span(I18n.t("schedule.analytics.dependencies.stage", String.valueOf(++number)));
            header.addClassName("schedule-dependency-graph__stage-title");
            stage.add(header);
            stageNodes.forEach(node -> stage.add(card(node, incoming.getOrDefault(node.lineId(), List.of()),
                    allNodes)));
            stages.add(stage);
        }
        section.add(stages);
        return section;
    }

    private Div card(ScheduleDependencyGraphDto.Node node, List<ScheduleDependencyGraphDto.Edge> dependencies,
                     Map<Long, ScheduleDependencyGraphDto.Node> allNodes) {
        Div card = new Div();
        card.addClassName("schedule-dependency-graph__card");
        Button name = new Button(nodeLabel(node), event -> onSelectLine.accept(node.lineId()));
        name.addClassName("schedule-dependency-graph__node");
        name.addThemeVariants(ButtonVariant.LUMO_TERTIARY_INLINE);
        name.setTooltipText(I18n.t("schedule.analytics.dependencies.openInGantt"));
        card.add(name);
        if (node.blocked()) {
            card.addClassName("schedule-dependency-graph__card--blocked");
            card.add(tag(I18n.t("schedule.analytics.dependencies.blocked"), "violated", null));
        } else if (node.hasRuns()) {
            card.add(tag(I18n.t("schedule.analytics.dependencies.legend.ready"), "planned", null));
        } else {
            card.add(tag(I18n.t("schedule.analytics.dependencies.noRuns"), "idle", null));
        }
        dependencies.stream()
                .sorted(Comparator.comparingInt((ScheduleDependencyGraphDto.Edge edge) -> {
                    int index = TYPES.indexOf(edge.type());
                    return index < 0 ? TYPES.size() : index;
                }).thenComparing(edge -> nodeLabel(allNodes.get(edge.upstreamLineId()))))
                .forEach(edge -> card.add(dependencyRow(edge, node, allNodes.get(edge.upstreamLineId()))));
        return card;
    }

    private Div dependencyRow(ScheduleDependencyGraphDto.Edge edge, ScheduleDependencyGraphDto.Node downstream,
                              ScheduleDependencyGraphDto.Node upstream) {
        String type = TYPES.contains(edge.type()) ? edge.type() : "UNKNOWN";
        String value = Objects.toString(edge.label(), "");
        if (value.isBlank() && "TEMPORAL".equals(type)) {
            value = "1";
        }
        String rule = I18n.t("schedule.analytics.dependencies.rule." + type,
                nodeLabel(downstream), nodeLabel(upstream), value);
        if (!Objects.equals(downstream.projectId(), upstream.projectId())) {
            rule += " (" + Objects.toString(upstream.projectName(), "") + ")";
        }
        Div row = new Div();
        row.addClassName("schedule-dependency-graph__dependency");
        row.add(tag(typeLabel(type), edge.violated() ? "violated" : "type-" + type.toLowerCase(Locale.ROOT), rule));
        String parameter = switch (type) {
            case "TEMPORAL" -> I18n.t("schedule.analytics.dependencies.offset", value);
            case "SEQUENTIAL" -> value.isBlank() || "0".equals(value)
                    ? "" : I18n.t("schedule.analytics.dependencies.offset", value);
            case "QUANTITY" -> value.isBlank() ? "" : "≥ " + value;
            default -> value;
        };
        Span source = new Span("← " + nodeLabel(upstream) + (parameter.isBlank() ? "" : " · " + parameter));
        Tooltip.forComponent(source).setText(rule);
        row.add(source);
        if (edge.conditional()) {
            Button toggle = new Button(I18n.t(edge.conditionSatisfied()
                    ? "schedule.analytics.dependencies.condition.reopen"
                    : "schedule.analytics.dependencies.condition.satisfy"),
                    event -> confirmConditionChange(edge));
            toggle.addThemeVariants(ButtonVariant.LUMO_SMALL);
            row.add(toggle);
        }
        return row;
    }

    private static Span tag(String text, String variant, String tooltip) {
        Span tag = new Span(text);
        tag.addClassNames("schedule-dependency-graph__tag", "schedule-dependency-graph__tag--" + variant);
        if (tooltip != null) {
            Tooltip.forComponent(tag).setText(tooltip);
        }
        return tag;
    }

    private static String typeLabel(String type) {
        return I18n.t("schedule.analytics.dependencies.type." + type);
    }

`;
j.t=j.t.slice(0,start)+body+j.t.slice(end);
const s2=j.t.indexOf('    private static String nodeLabel('), e2=j.t.indexOf('    private static String color(');
j.t=j.t.slice(0,s2)+`    private static String nodeLabel(ScheduleDependencyGraphDto.Node node) {
        return node == null ? "" : Objects.toString(node.lineName(),
                Objects.toString(node.lineCode(), String.valueOf(node.lineId())));
    }

`+j.t.slice(e2);
j.t=j.t.replace('final class ScheduleDependencyGraphView extends Div {\n',`final class ScheduleDependencyGraphView extends Div {

    /** Dependency types, in the order of the legend and of the rows of a card. */
    private static final List<String> TYPES =
            List.of("SEQUENTIAL", "QUANTITY", "TEMPORAL", "SIMULTANEOUS", "CONDITIONAL");
`);
j.t=j.t.replace('import com.vaadin.flow.component.button.Button;\n','import com.vaadin.flow.component.button.Button;\nimport com.vaadin.flow.component.button.ButtonVariant;\n')
 .replace('import com.vaadin.flow.component.icon.VaadinIcon;\nimport com.vaadin.flow.component.orderedlayout.HorizontalLayout;\n','import com.vaadin.flow.component.icon.VaadinIcon;\nimport com.vaadin.flow.component.shared.Tooltip;\n')
 .replace('import java.util.List;\nimport java.util.Map;\nimport java.util.Objects;\n','import java.util.List;\nimport java.util.Locale;\nimport java.util.Map;\nimport java.util.Objects;\nimport java.util.TreeMap;\n');
save(jp,j);
// 2. styles
const sp='resources/META-INF/resources/frontend/styles/scss/views/_schedule.scss';
const s=load(sp);
const a=s.t.indexOf('\n.schedule-dependency-graph {'), b=s.t.indexOf('\n.schedule-production-dashboard {');
if(a<0||b<a)throw new Error('scss');
s.t=s.t.slice(0,a)+`
.schedule-dependency-graph {
  display: flex;
  flex-direction: column;
  gap: var(--lumo-space-m);
  min-width: 0;

  &__legend {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    gap: var(--lumo-space-s);
  }

  &__project {
    padding: var(--lumo-space-s) var(--lumo-space-m) var(--lumo-space-m);
    border: 1px solid var(--lumo-contrast-10pct);
    border-left: 4px solid var(--project-color, var(--lumo-primary-color));
    border-radius: var(--lumo-border-radius-m);
    background: var(--lumo-base-color);
  }

  &__title {
    margin: 0 0 var(--lumo-space-s);
    font-size: var(--lumo-font-size-m);
  }

  &__stages {
    display: flex;
    align-items: stretch;
    gap: var(--lumo-space-l);
    overflow-x: auto;
  }

  &__stage {
    position: relative;
    display: flex;
    flex: 1 0 14rem;
    flex-direction: column;
    gap: var(--lumo-space-s);
    min-width: 14rem;

    // arrow towards the next stage
    &:not(:last-child)::after {
      content: "→";
      position: absolute;
      top: 50%;
      right: calc(-1 * var(--lumo-space-l));
      width: var(--lumo-space-l);
      color: var(--lumo-tertiary-text-color);
      font-size: var(--lumo-font-size-l);
      text-align: center;
    }
  }

  &__stage-title {
    color: var(--lumo-secondary-text-color);
    font-size: var(--lumo-font-size-xs);
    font-weight: 700;
    text-transform: uppercase;
  }

  &__card {
    display: flex;
    flex-direction: column;
    align-items: flex-start;
    gap: var(--lumo-space-xs);
    padding: var(--lumo-space-s);
    border: 1px solid var(--lumo-contrast-20pct);
    border-radius: var(--lumo-border-radius-m);
    background: var(--lumo-base-color);

    &--blocked {
      border-color: var(--lumo-error-color);
    }
  }

  &__node {
    margin: 0;
    color: var(--lumo-header-text-color);
    font-weight: 600;
    text-align: left;
  }

  &__dependency {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    gap: var(--lumo-space-xs);
    font-size: var(--lumo-font-size-xs);
  }

  &__tag {
    display: inline-block;
    padding: 0.1rem 0.5rem;
    border-radius: var(--lumo-border-radius-pill, 1rem);
    background: var(--lumo-contrast-10pct);
    color: var(--lumo-body-text-color);
    font-size: var(--lumo-font-size-xxs);
    font-weight: 700;
    white-space: nowrap;

    &--type-sequential {
      background: #dbeafe;
      color: #1e40af;
    }

    &--type-quantity {
      background: #ede9fe;
      color: #5b21b6;
    }

    &--type-temporal {
      background: #fef3c7;
      color: #92400e;
    }

    &--type-simultaneous {
      background: #ccfbf1;
      color: #115e59;
    }

    &--type-conditional {
      background: #fce7f3;
      color: #9d174d;
    }

    &--planned {
      background: var(--lumo-success-color-10pct);
      color: var(--lumo-success-text-color);
    }

    &--idle {
      background: var(--lumo-contrast-10pct);
      color: var(--lumo-secondary-text-color);
    }

    &--violated {
      background: var(--lumo-error-color-10pct);
      color: var(--lumo-error-text-color);
    }
  }
}
`+s.t.slice(b);
save(sp,s);
// 3. translations: type labels, rules, stage, offset, downstream, upstream, open
const T={
fr:[['Flux','Quantité','Décalage','Simultanée','Conditionnelle','Autre'],
 ['{0} ne produit jamais plus que ce que {1} a déjà terminé.','{0} démarre quand {1} a fourni au moins {2} unités.','{0} tourne {2} poste(s) après un run de {1}.','{0} tourne seulement sur un poste où {1} tourne aussi.','{0} attend la condition « {2} » liée à {1}.','{0} dépend de {1}.'],
 'Étape {0}','+{0} poste(s)','La chaîne aval','la chaîne amont','Voir les runs dans le Gantt'],
en:[['Flow','Quantity','Offset','Simultaneous','Conditional','Other'],
 ['{0} never produces more than {1} has already finished.','{0} starts once {1} has supplied at least {2} units.','{0} runs {2} shift(s) after a run of {1}.','{0} only runs in a shift where {1} runs too.','{0} waits for the condition "{2}" linked to {1}.','{0} depends on {1}.'],
 'Stage {0}','+{0} shift(s)','The downstream line','the upstream line','Show the runs in the Gantt'],
de:[['Fluss','Menge','Versatz','Gleichzeitig','Bedingt','Andere'],
 ['{0} produziert nie mehr, als {1} bereits fertiggestellt hat.','{0} startet, sobald {1} mindestens {2} Einheiten geliefert hat.','{0} läuft {2} Schicht(en) nach einem Lauf von {1}.','{0} läuft nur in einer Schicht, in der auch {1} läuft.','{0} wartet auf die Bedingung „{2}“ zu {1}.','{0} hängt von {1} ab.'],
 'Stufe {0}','+{0} Schicht(en)','Die nachgelagerte Linie','die vorgelagerte Linie','Läufe im Gantt anzeigen'],
es:[['Flujo','Cantidad','Desfase','Simultánea','Condicional','Otra'],
 ['{0} nunca produce más de lo que {1} ya ha terminado.','{0} empieza cuando {1} ha suministrado al menos {2} unidades.','{0} funciona {2} turno(s) después de una ejecución de {1}.','{0} solo funciona en un turno en el que también funciona {1}.','{0} espera la condición «{2}» ligada a {1}.','{0} depende de {1}.'],
 'Etapa {0}','+{0} turno(s)','La línea posterior','la línea anterior','Ver las ejecuciones en el Gantt'],
it:[['Flusso','Quantità','Sfasamento','Simultanea','Condizionale','Altra'],
 ['{0} non produce mai più di quanto {1} ha già terminato.','{0} parte quando {1} ha fornito almeno {2} unità.','{0} gira {2} turno/i dopo una esecuzione di {1}.','{0} gira solo in un turno in cui gira anche {1}.','{0} attende la condizione «{2}» legata a {1}.','{0} dipende da {1}.'],
 'Fase {0}','+{0} turno/i','La linea a valle','la linea a monte','Vedi le esecuzioni nel Gantt'],
ar:[['تدفق','كمية','إزاحة','متزامنة','مشروطة','أخرى'],
 ['لا ينتج {0} أكثر مما أنهاه {1}.','يبدأ {0} عندما يوفر {1} ما لا يقل عن {2} وحدة.','يعمل {0} بعد {2} نوبة من تشغيل {1}.','يعمل {0} فقط في نوبة يعمل فيها {1} أيضا.','ينتظر {0} الشرط «{2}» المرتبط بـ {1}.','{0} يعتمد على {1}.'],
 'المرحلة {0}','+{0} نوبة','الخط اللاحق','الخط السابق','عرض التشغيلات في مخطط غانت']};
const files={'':'en',_fr_FR:'fr',_en_US:'en',_de_DE:'de',_es_ES:'es',_it_IT:'it',_ar_SA:'ar'};
const types=['SEQUENTIAL','QUANTITY','TEMPORAL','SIMULTANEOUS','CONDITIONAL','UNKNOWN'];
for(const [suffix,lang] of Object.entries(files)){
 const p='resources/i18n/workforce/messages'+suffix+'.properties';const f=load(p);const v=T[lang];
 const k='schedule.analytics.dependencies.';
 if(f.t.includes(k+'type.SEQUENTIAL='))continue;
 let add=types.map((t,i)=>k+'type.'+t+'='+v[0][i]).concat(types.map((t,i)=>k+'rule.'+t+'='+v[1][i]),
  [k+'stage='+v[2],k+'offset='+v[3],k+'downstream='+v[4],k+'upstream='+v[5],k+'openInGantt='+v[6]]);
 f.t=f.t.replace(/\n*$/,'\n')+add.join('\n')+'\n';
 const help={fr:'Chaque bloc est un projet, lu de gauche à droite par étapes. Sur chaque chaîne, les étiquettes colorées indiquent de quelle chaîne amont elle dépend ; survolez-les pour lire la règle. Une étiquette rouge signale une dépendance non respectée.',
  en:'Each block is a project, read from left to right by stage. On each line, the coloured tags show which upstream line it depends on; hover them to read the rule. A red tag marks a dependency that is not met.'}[lang];
 if(help)f.t=f.t.replace(/^(schedule\.analytics\.dependencies\.helpText=).*$/m,(m,x)=>x+help);
 save(p,f);
}
