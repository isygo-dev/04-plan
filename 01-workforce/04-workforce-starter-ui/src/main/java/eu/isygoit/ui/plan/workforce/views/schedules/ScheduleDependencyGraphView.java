package eu.isygoit.ui.plan.workforce.views.schedules;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.confirmdialog.ConfirmDialog;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.popover.Popover;
import com.vaadin.flow.component.popover.PopoverPosition;
import com.vaadin.flow.component.shared.Tooltip;
import eu.isygoit.dto.data.ScheduleDependencyGraphDto;
import eu.isygoit.i18n.I18n;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * Line dependencies drawn as a left-to-right flow diagram, one per project: a box per production line and an arrow per
 * dependency, coloured by type. The arrows are an SVG layer under the boxes; the boxes stay server-side components.
 */
final class ScheduleDependencyGraphView extends Div {

    /** Dependency types, in the order of the legend. */
    private static final List<String> TYPES =
            List.of("SEQUENTIAL", "QUANTITY", "TEMPORAL", "SIMULTANEOUS", "CONDITIONAL");
    private static final int NODE_WIDTH = 200;
    private static final int NODE_HEIGHT = 78;
    private static final int COLUMN_GAP = 76;
    private static final int ROW_GAP = 22;
    /** Height of one lane under the boxes, for the arrows that jump over a column. */
    private static final int LANE_HEIGHT = 16;

    private record Point(int x, int y) {
    }

    private final ScheduleDependencyGraphDto graph;
    private final Consumer<Long> onSelectLine;
    private final BiConsumer<ScheduleDependencyGraphDto.Edge, Boolean> onSetCondition;
    private ScheduleProductionFilterState.Filters filters =
            new ScheduleProductionFilterState.Filters(null, null, null, null, null);

    ScheduleDependencyGraphView(ScheduleDependencyGraphDto graph, ScheduleProductionFilterState filterState,
                                Consumer<Long> onSelectLine,
                                BiConsumer<ScheduleDependencyGraphDto.Edge, Boolean> onSetCondition) {
        this.graph = graph;
        this.onSelectLine = onSelectLine;
        this.onSetCondition = onSetCondition;
        addClassName("schedule-dependency-graph");
        filters = filterState.get();
        filterState.addListener(value -> {
            filters = value;
            render();
        });
        render();
    }

    private void render() {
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
                        .thenComparing(ScheduleDependencyGraphDto.Node::lineName,
                                Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)))
                .toList();
        add(toolbar());
        if (visible.isEmpty()) {
            add(new Span(I18n.t("schedule.analytics.dependencies.empty")));
            return;
        }
        visible.stream()
                .collect(Collectors.groupingBy(node -> Objects.requireNonNullElse(node.projectId(), 0L),
                        LinkedHashMap::new, Collectors.toList()))
                .forEach((projectId, nodes) -> add(projectSection(projectId, nodes, allNodes)));
    }

    /** Legend: one coloured tag per dependency type, then the help button. */
    private Div toolbar() {
        Div toolbar = new Div();
        toolbar.addClassName("schedule-dependency-graph__legend");
        TYPES.forEach(type -> toolbar.add(tag(typeLabel(type), "type-" + type.toLowerCase(Locale.ROOT),
                I18n.t("schedule.analytics.dependencies.rule." + type,
                        I18n.t("schedule.analytics.dependencies.downstream"),
                        I18n.t("schedule.analytics.dependencies.upstream"), "N"))));
        toolbar.add(tag(I18n.t("schedule.analytics.dependencies.violated"), "violated", null));
        String target = I18n.t("schedule.analytics.dependencies.target");
        toolbar.add(tag(target + " ≥ 100 %", "met", null), tag(target + " 80–99 %", "near", null),
                tag(target + " < 80 %", "short", null));
        Button help = new Button(I18n.t("schedule.analytics.dependencies.help"), VaadinIcon.INFO_CIRCLE_O.create(),
                event -> showHelp());
        help.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL);
        toolbar.add(help);
        return toolbar;
    }

    /** One project: its lines, plus the lines of other projects they depend on (dashed boxes). */
    private Div projectSection(Long projectId, List<ScheduleDependencyGraphDto.Node> own,
                               Map<Long, ScheduleDependencyGraphDto.Node> allNodes) {
        Map<Long, ScheduleDependencyGraphDto.Node> nodes = new LinkedHashMap<>();
        own.forEach(node -> nodes.put(node.lineId(), node));
        List<ScheduleDependencyGraphDto.Edge> edges = graph.edges().stream()
                .filter(edge -> nodes.containsKey(edge.downstreamLineId())
                        && allNodes.containsKey(edge.upstreamLineId()))
                .toList();
        edges.forEach(edge -> nodes.putIfAbsent(edge.upstreamLineId(), allNodes.get(edge.upstreamLineId())));

        Map<Long, Point> positions = new HashMap<>();
        Map<Long, Integer> columns = new HashMap<>();
        int rows = layout(nodes, edges, columns, positions);
        int columnCount = columns.values().stream().mapToInt(Integer::intValue).max().orElse(0) + 1;
        long jumping = edges.stream()
                .filter(edge -> columns.get(edge.downstreamLineId()) - columns.get(edge.upstreamLineId()) != 1)
                .count();
        int width = columnCount * NODE_WIDTH + (columnCount - 1) * COLUMN_GAP;
        int boxesHeight = rows * (NODE_HEIGHT + ROW_GAP);
        int height = boxesHeight + (int) jumping * LANE_HEIGHT;

        Div canvas = new Div();
        canvas.addClassName("schedule-dependency-graph__canvas");
        canvas.getStyle().set("width", width + "px").set("height", height + "px");
        Div arrows = new Div();
        arrows.addClassName("schedule-dependency-graph__arrows");
        arrows.getElement().setProperty("innerHTML",
                svg(projectId, edges, nodes, columns, positions, width, height, boxesHeight));
        canvas.add(arrows);
        String prefix = commonPrefix(own);
        nodes.values().forEach(node -> canvas.add(box(node, positions.get(node.lineId()),
                Objects.requireNonNullElse(node.projectId(), 0L).equals(projectId) ? prefix : "",
                Objects.requireNonNullElse(node.projectId(), 0L).equals(projectId), edges)));

        Div section = new Div();
        section.addClassName("schedule-dependency-graph__project");
        section.getStyle().set("--project-color", ProjectColors.project(own.get(0).projectId()));
        H3 title = new H3(Objects.toString(own.get(0).projectName(),
                I18n.t("schedule.analytics.unknownProject")));
        title.addClassName("schedule-dependency-graph__title");
        Div scroll = new Div(canvas);
        scroll.addClassName("schedule-dependency-graph__scroll");
        section.add(title, scroll);
        return section;
    }

    /**
     * Columns follow the dependency depth; inside a column, a box sits near the average height of the boxes it depends
     * on, which limits crossing arrows.
     *
     * @return the number of rows of the tallest column
     */
    private static int layout(Map<Long, ScheduleDependencyGraphDto.Node> nodes,
                              List<ScheduleDependencyGraphDto.Edge> edges, Map<Long, Integer> columns,
                              Map<Long, Point> positions) {
        TreeMap<Integer, List<ScheduleDependencyGraphDto.Node>> byDepth = nodes.values().stream()
                .collect(Collectors.groupingBy(ScheduleDependencyGraphDto.Node::depth, TreeMap::new,
                        Collectors.toList()));
        int rows = byDepth.values().stream().mapToInt(List::size).max().orElse(1);
        Map<Long, Double> rowOf = new HashMap<>();
        int column = 0;
        for (List<ScheduleDependencyGraphDto.Node> stage : byDepth.values()) {
            Map<Long, Double> wanted = new HashMap<>();
            stage.forEach(node -> wanted.put(node.lineId(), edges.stream()
                    .filter(edge -> edge.downstreamLineId().equals(node.lineId())
                            && rowOf.containsKey(edge.upstreamLineId()))
                    .mapToDouble(edge -> rowOf.get(edge.upstreamLineId()))
                    .average().orElse((rows - 1) / 2.0)));
            List<ScheduleDependencyGraphDto.Node> ordered = new ArrayList<>(stage);
            ordered.sort(Comparator.comparingDouble(node -> wanted.get(node.lineId())));
            double offset = (rows - ordered.size()) / 2.0;
            for (int index = 0; index < ordered.size(); index++) {
                Long lineId = ordered.get(index).lineId();
                rowOf.put(lineId, offset + index);
                columns.put(lineId, column);
                positions.put(lineId, new Point(column * (NODE_WIDTH + COLUMN_GAP),
                        (int) Math.round((offset + index) * (NODE_HEIGHT + ROW_GAP)) + ROW_GAP / 2));
            }
            column++;
        }
        return rows;
    }

    private String svg(Long projectId, List<ScheduleDependencyGraphDto.Edge> edges,
                       Map<Long, ScheduleDependencyGraphDto.Node> nodes, Map<Long, Integer> columns,
                       Map<Long, Point> positions, int width, int height, int boxesHeight) {
        StringBuilder svg = new StringBuilder("<svg width=\"").append(width).append("\" height=\"")
                .append(height).append("\"><defs>");
        List<String> variants = new ArrayList<>(TYPES.stream().map(type -> type.toLowerCase(Locale.ROOT)).toList());
        variants.add("violated");
        variants.add("unknown");
        for (String variant : variants) {
            svg.append("<marker id=\"dep-").append(projectId).append('-').append(variant)
                    .append("\" viewBox=\"0 0 10 10\" refX=\"9\" refY=\"5\" markerWidth=\"8\" markerHeight=\"8\"")
                    .append(" markerUnits=\"userSpaceOnUse\" orient=\"auto\"><path d=\"M0 0L10 5L0 10z\" class=\"head ")
                    .append(variant).append("\"/></marker>");
        }
        svg.append("</defs>");
        int lane = 0;
        for (ScheduleDependencyGraphDto.Edge edge : edges) {
            Point from = positions.get(edge.upstreamLineId());
            Point to = positions.get(edge.downstreamLineId());
            int x1 = from.x() + NODE_WIDTH;
            int y1 = from.y() + NODE_HEIGHT / 2;
            int x2 = to.x();
            int y2 = to.y() + NODE_HEIGHT / 2;
            String path;
            int labelX;
            int labelY;
            if (columns.get(edge.downstreamLineId()) - columns.get(edge.upstreamLineId()) == 1) {
                int middle = (x1 + x2) / 2;
                path = "M" + x1 + " " + y1 + "C" + middle + " " + y1 + " " + middle + " " + y2 + " " + x2 + " " + y2;
                labelX = middle;
                labelY = (y1 + y2) / 2 - 4;
            } else {
                // Around the boxes: down through the gap, along a lane, up through the gap before the target.
                int bottom = boxesHeight + lane++ * LANE_HEIGHT + LANE_HEIGHT / 2;
                int left = x1 + 14;
                int right = x2 - 14;
                path = "M" + x1 + " " + y1 + "H" + left + "V" + bottom + "H" + right + "V" + y2 + "H" + x2;
                labelX = (left + right) / 2;
                labelY = bottom - 3;
            }
            String type = TYPES.contains(edge.type()) ? edge.type() : "UNKNOWN";
            String variant = edge.violated() ? "violated" : type.toLowerCase(Locale.ROOT);
            svg.append("<g><title>").append(escape(rule(edge, nodes))).append("</title>")
                    .append("<path class=\"hit\" d=\"").append(path).append("\"/>")
                    .append("<path class=\"link ").append(variant).append("\" d=\"").append(path)
                    .append("\" marker-end=\"url(#dep-").append(projectId).append('-').append(variant).append(")\"/>");
            String parameter = parameter(edge);
            if (!parameter.isBlank()) {
                svg.append("<text x=\"").append(labelX).append("\" y=\"").append(labelY).append("\">")
                        .append(escape(parameter)).append("</text>");
            }
            svg.append("</g>");
        }
        return svg.append("</svg>").toString();
    }

    private Div box(ScheduleDependencyGraphDto.Node node, Point position, String prefix, boolean own,
                    List<ScheduleDependencyGraphDto.Edge> edges) {
        Div box = new Div();
        box.addClassName("schedule-dependency-graph__box");
        box.getStyle().set("left", position.x() + "px").set("top", position.y() + "px")
                .set("width", NODE_WIDTH + "px").set("height", NODE_HEIGHT + "px");
        box.getStyle().set("--project-color", ProjectColors.phase(node.projectId(), node.lineId(), graph.nodes().stream()
                .filter(value -> Objects.equals(value.projectId(), node.projectId()))
                .map(ScheduleDependencyGraphDto.Node::lineId).toList()));
        String fullName = nodeLabel(node);
        Button name = new Button(fullName.startsWith(prefix) ? fullName.substring(prefix.length()) : fullName,
                event -> onSelectLine.accept(node.lineId()));
        name.addClassName("schedule-dependency-graph__node");
        name.addThemeVariants(ButtonVariant.LUMO_TERTIARY_INLINE);
        Div footer = new Div();
        footer.addClassName("schedule-dependency-graph__footer");
        if (node.blocked()) {
            box.addClassName("schedule-dependency-graph__box--blocked");
            footer.add(tag(I18n.t("schedule.analytics.dependencies.blocked"), "violated", null));
        } else if (node.hasRuns()) {
            footer.add(tag(I18n.t("schedule.analytics.dependencies.legend.ready"), "planned", null));
        } else {
            box.addClassName("schedule-dependency-graph__box--idle");
            footer.add(tag(I18n.t("schedule.analytics.dependencies.noRuns"), "idle", null));
        }
        if (!own) {
            box.addClassName("schedule-dependency-graph__box--external");
        } else {
            edges.stream()
                    .filter(edge -> edge.conditional() && edge.downstreamLineId().equals(node.lineId()))
                    .forEach(edge -> footer.add(conditionButton(edge)));
        }
        if (node.targetQuantity() != null && node.targetQuantity() > 0) {
            box.addClassName("schedule-dependency-graph__box--" + level(node));
        }
        box.add(name, progress(node), footer);
        details(box, node, fullName);
        return box;
    }

    /** Compact view on the box: how much of the target the result reaches. The figures are in the details card. */
    private static Div progress(ScheduleDependencyGraphDto.Node node) {
        Div progress = new Div();
        progress.addClassName("schedule-dependency-graph__progress");
        if (node.targetQuantity() == null || node.targetQuantity() <= 0) {
            return progress;
        }
        long percent = percent(node);
        Div fill = new Div();
        fill.addClassName("schedule-dependency-graph__bar-fill");
        fill.getStyle().set("width", Math.min(100, percent) + "%");
        Div bar = new Div(fill);
        bar.addClassName("schedule-dependency-graph__bar");
        progress.addClassName("schedule-dependency-graph__progress--" + level(node));
        progress.add(bar, new Span(percent + " %"));
        return progress;
    }

    /** Card shown when the box is hovered or focused. */
    private static void details(Div box, ScheduleDependencyGraphDto.Node node, String fullName) {
        Div card = new Div();
        card.addClassName("schedule-dependency-popover");
        Span title = new Span(fullName);
        title.addClassName("schedule-dependency-popover__title");
        Span project = new Span(Objects.toString(node.projectName(), ""));
        project.addClassName("schedule-dependency-popover__project");
        card.add(title, project);
        if (node.targetQuantity() != null) {
            long planned = Objects.requireNonNullElse(node.plannedQuantity(), 0L);
            String unit = " " + Objects.toString(node.unit(), "");
            card.add(row("target", node.targetQuantity() + unit, "neutral"),
                    row("planned", planned + unit
                            + (node.targetQuantity() > 0 ? " (" + percent(node) + " %)" : ""), level(node)),
                    row("actual", Objects.requireNonNullElse(node.actualQuantity(), 0L) + unit, "neutral"));
            if (planned < node.targetQuantity()) {
                card.add(row("missing", (node.targetQuantity() - planned) + unit, level(node)));
            }
        }
        Span hint = new Span(I18n.t("schedule.analytics.dependencies.openInGantt"));
        hint.addClassName("schedule-dependency-popover__hint");
        card.add(hint);
        Popover popover = new Popover(card);
        popover.setTarget(box);
        popover.setOpenOnClick(false);
        popover.setOpenOnHover(true);
        popover.setOpenOnFocus(true);
        popover.setHoverDelay(200);
        popover.setPosition(PopoverPosition.TOP);
    }

    private static Div row(String key, String value, String level) {
        Span label = new Span(I18n.t("schedule.analytics.dependencies." + key));
        Span figure = new Span(value);
        figure.addClassNames("schedule-dependency-popover__value", "schedule-dependency-popover__value--" + level);
        Div row = new Div(label, figure);
        row.addClassName("schedule-dependency-popover__row");
        return row;
    }

    private static long percent(ScheduleDependencyGraphDto.Node node) {
        return Objects.requireNonNullElse(node.plannedQuantity(), 0L) * 100 / Math.max(1L, node.targetQuantity());
    }

    /** met: target reached; near: at least 80 %; short: below. */
    private static String level(ScheduleDependencyGraphDto.Node node) {
        long percent = percent(node);
        return percent >= 100 ? "met" : percent >= 80 ? "near" : "short";
    }

    private Button conditionButton(ScheduleDependencyGraphDto.Edge edge) {
        Button toggle = new Button((edge.conditionSatisfied() ? VaadinIcon.UNLOCK : VaadinIcon.LOCK).create(),
                event -> confirmConditionChange(edge));
        String label = I18n.t(edge.conditionSatisfied()
                ? "schedule.analytics.dependencies.condition.reopen"
                : "schedule.analytics.dependencies.condition.satisfy");
        toggle.setAriaLabel(label);
        toggle.setTooltipText(Objects.toString(edge.label(), "") + " · " + label);
        toggle.addThemeVariants(ButtonVariant.LUMO_SMALL, ButtonVariant.LUMO_TERTIARY_INLINE, ButtonVariant.LUMO_ICON);
        return toggle;
    }

    private static String parameter(ScheduleDependencyGraphDto.Edge edge) {
        String value = Objects.toString(edge.label(), "");
        return switch (Objects.toString(edge.type(), "")) {
            case "TEMPORAL" -> I18n.t("schedule.analytics.dependencies.offset", value.isBlank() ? "1" : value);
            case "SEQUENTIAL" -> value.isBlank() || "0".equals(value)
                    ? "" : I18n.t("schedule.analytics.dependencies.offset", value);
            case "QUANTITY" -> value.isBlank() ? "" : "≥ " + value;
            default -> "";
        };
    }

    private static String rule(ScheduleDependencyGraphDto.Edge edge,
                               Map<Long, ScheduleDependencyGraphDto.Node> nodes) {
        String type = TYPES.contains(edge.type()) ? edge.type() : "UNKNOWN";
        String value = Objects.toString(edge.label(), "");
        if (value.isBlank() && "TEMPORAL".equals(type)) {
            value = "1";
        }
        String rule = I18n.t("schedule.analytics.dependencies.rule." + type,
                nodeLabel(nodes.get(edge.downstreamLineId())), nodeLabel(nodes.get(edge.upstreamLineId())), value);
        return edge.violated() ? rule + " (" + I18n.t("schedule.analytics.dependencies.violated") + ")" : rule;
    }

    /** The "S1 P1 - " part shared by every line of a project, not repeated in the boxes. */
    private static String commonPrefix(List<ScheduleDependencyGraphDto.Node> nodes) {
        String first = nodeLabel(nodes.get(0));
        int end = first.indexOf(" - ");
        if (nodes.size() < 2 || end < 0) {
            return "";
        }
        String prefix = first.substring(0, end + 3);
        return nodes.stream().allMatch(node -> nodeLabel(node).startsWith(prefix)) ? prefix : "";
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

    private static String escape(String value) {
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    private void confirmConditionChange(ScheduleDependencyGraphDto.Edge edge) {
        boolean satisfied = !edge.conditionSatisfied();
        ConfirmDialog dialog = new ConfirmDialog();
        dialog.setHeader(I18n.t("schedule.analytics.dependencies.condition.title"));
        dialog.setText(I18n.t(satisfied
                ? "schedule.analytics.dependencies.condition.confirmSatisfy"
                : "schedule.analytics.dependencies.condition.confirmReopen"));
        dialog.setCancelable(true);
        dialog.setConfirmText(I18n.t("schedule.analytics.dependencies.condition.confirm"));
        dialog.addConfirmListener(event -> onSetCondition.accept(edge, satisfied));
        dialog.open();
    }

    private static String nodeLabel(ScheduleDependencyGraphDto.Node node) {
        return node == null ? "" : Objects.toString(node.lineName(),
                Objects.toString(node.lineCode(), String.valueOf(node.lineId())));
    }

    private void showHelp() {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle(I18n.t("schedule.analytics.dependencies.help"));
        dialog.add(new Span(I18n.t("schedule.analytics.dependencies.helpText")));
        dialog.getFooter().add(new Button(I18n.t("common.close"), event -> dialog.close()));
        dialog.open();
    }
}
