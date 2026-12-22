package eu.isygoit.ui.plan.workforce.views.schedules;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.confirmdialog.ConfirmDialog;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import eu.isygoit.dto.data.ScheduleDependencyGraphDto;
import eu.isygoit.i18n.I18n;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.stream.Collectors;

final class ScheduleDependencyGraphView extends Div {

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
        Button help = new Button(I18n.t("schedule.analytics.dependencies.help"), VaadinIcon.INFO_CIRCLE_O.create(),
                event -> showHelp());
        add(help);
        Map<Long, ScheduleDependencyGraphDto.Node> nodes = graph.nodes().stream()
                .filter(node -> node.lineId() != null)
                .filter(node -> filters.projectId() == null || filters.projectId().equals(node.projectId()))
                .filter(node -> filters.lineId() == null || filters.lineId().equals(node.lineId()))
                .collect(Collectors.toMap(ScheduleDependencyGraphDto.Node::lineId, node -> node,
                        (first, ignored) -> first, LinkedHashMap::new));
        if (nodes.isEmpty()) {
            add(new Span(I18n.t("schedule.analytics.dependencies.empty")));
            return;
        }
        add(legend(nodes.values().stream().toList()));
        Map<Integer, List<ScheduleDependencyGraphDto.Node>> levels = nodes.values().stream()
                .sorted(Comparator.comparingInt(ScheduleDependencyGraphDto.Node::depth)
                        .thenComparing(ScheduleDependencyGraphDto.Node::lineName,
                                Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)))
                .collect(Collectors.groupingBy(ScheduleDependencyGraphDto.Node::depth, LinkedHashMap::new,
                        Collectors.toList()));
        HorizontalLayout columns = new HorizontalLayout();
        columns.addClassName("schedule-dependency-graph__levels");
        columns.setWidthFull();
        levels.forEach((depth, levelNodes) -> {
            Div column = new Div();
            column.addClassName("schedule-dependency-graph__level");
            column.add(new Span(I18n.t("schedule.analytics.dependencies.level", String.valueOf(depth))));
            levelNodes.forEach(node -> column.add(nodeButton(node)));
            columns.add(column);
        });
        add(columns);

        List<ScheduleDependencyGraphDto.Edge> visibleEdges = graph.edges().stream()
                .filter(edge -> nodes.containsKey(edge.upstreamLineId())
                        && nodes.containsKey(edge.downstreamLineId()))
                .toList();
        if (!visibleEdges.isEmpty()) {
            add(new H3(I18n.t("schedule.analytics.dependencies.edges")));
            Div edges = new Div();
            edges.addClassName("schedule-dependency-graph__edges");
            visibleEdges.forEach(edge -> edges.add(edgeRow(edge, nodes)));
            add(edges);
        }
    }

    private Div legend(List<ScheduleDependencyGraphDto.Node> nodes) {
        Div legend = new Div();
        legend.addClassName("schedule-dependency-graph__legend");
        Map<Long, ScheduleDependencyGraphDto.Node> projects = new LinkedHashMap<>();
        nodes.stream().filter(node -> node.projectId() != null)
                .forEach(node -> projects.putIfAbsent(node.projectId(), node));
        projects.values().forEach(project -> {
            Span swatch = new Span();
            swatch.addClassName("schedule-dependency-graph__swatch");
            swatch.getStyle().set("background-color", color(project.projectId()));
            legend.add(new Div(swatch, new Span(Objects.toString(project.projectName(),
                    String.valueOf(project.projectId())))));
        });
        legend.add(new Span("✓ " + I18n.t("schedule.analytics.dependencies.legend.ready")));
        legend.add(new Span("⛔ " + I18n.t("schedule.analytics.dependencies.legend.blocked")));
        return legend;
    }

    private Button nodeButton(ScheduleDependencyGraphDto.Node node) {
        String title = (node.blocked() ? "⛔ " : node.hasRuns() ? "✓ " : "○ ")
                + Objects.toString(node.lineCode(), Objects.toString(node.lineName(),
                String.valueOf(node.lineId())));
        Button button = new Button(title, event -> onSelectLine.accept(node.lineId()));
        button.addClassName("schedule-dependency-graph__node");
        button.setWidthFull();
        button.getStyle().set("--project-color", color(node.projectId()));
        button.setTooltipText(Objects.toString(node.projectName(), "")
                + (node.blocked() ? " · " + I18n.t("schedule.analytics.dependencies.blocked") : "")
                + (node.hasRuns() ? "" : " · " + I18n.t("schedule.analytics.dependencies.noRuns")));
        return button;
    }

    private Div edgeRow(ScheduleDependencyGraphDto.Edge edge,
                        Map<Long, ScheduleDependencyGraphDto.Node> nodes) {
        String upstream = nodeLabel(nodes.get(edge.upstreamLineId()));
        String downstream = nodeLabel(nodes.get(edge.downstreamLineId()));
        Div row = new Div();
        row.addClassName("schedule-dependency-graph__edge");
        Span relationship = new Span(upstream + " → " + downstream);
        Span details = new Span(Objects.toString(edge.label(), edge.type())
                + (edge.violated() ? " · " + I18n.t("schedule.analytics.dependencies.violated") : ""));
        row.add(relationship, details);
        if (edge.conditional()) {
            Button toggle = new Button(I18n.t(edge.conditionSatisfied()
                    ? "schedule.analytics.dependencies.condition.reopen"
                    : "schedule.analytics.dependencies.condition.satisfy"),
                    event -> confirmConditionChange(edge));
            row.add(toggle);
        }
        if (edge.violated()) {
            row.addClassName("schedule-dependency-graph__edge--violated");
        }
        return row;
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
        return node == null ? "" : Objects.toString(node.lineCode(),
                Objects.toString(node.lineName(), String.valueOf(node.lineId())));
    }

    private static String color(Long projectId) {
        int hue = Math.floorMod(Objects.hashCode(projectId), 360);
        return "hsl(" + hue + ", 60%, 42%)";
    }

    private void showHelp() {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle(I18n.t("schedule.analytics.dependencies.help"));
        dialog.add(new Span(I18n.t("schedule.analytics.dependencies.helpText")));
        dialog.getFooter().add(new Button(I18n.t("common.close"), event -> dialog.close()));
        dialog.open();
    }
}
