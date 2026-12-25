package eu.isygoit.ui.plan.aps.views.lines;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dnd.DragSource;
import com.vaadin.flow.component.dnd.DropTarget;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import eu.isygoit.dto.common.PaginatedResponseDto;
import eu.isygoit.dto.data.LineDependencyDto;
import eu.isygoit.dto.data.ProductionLineDto;
import eu.isygoit.enums.LineDependencyType;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.aps.ProductionLineFeignService;
import eu.isygoit.ui.common.notification.AppNotifications;
import eu.isygoit.ui.plan.aps.views.common.ServiceErrors;
import lombok.extern.slf4j.Slf4j;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * The production lines as a left-to-right flow diagram, one per project: a box per line and an arrow per dependency,
 * coloured by type. Editing is done in the diagram: the name of a box opens the line, the chip of an arrow or the link
 * button opens the dependencies, and dropping a box on another one adds a dependency. The arrows are an SVG layer under
 * the boxes; boxes and chips stay server-side components.
 */
@Slf4j
final class ProductionLineFlowView extends Div {

    private static final int NODE_WIDTH = 210;
    private static final int NODE_HEIGHT = 80;
    private static final int COLUMN_GAP = 150;
    private static final int ROW_GAP = 22;
    private static final int LANE_HEIGHT = 30;
    private static final int CHIP_HEIGHT = 24;

    private record Point(int x, int y) {
    }

    private record Edge(Long upstreamId, Long downstreamId, LineDependencyDto dependency) {
    }

    private final ProductionLineFeignService service;
    private final Consumer<ProductionLineDto> onEditLine;
    private final BiConsumer<ProductionLineDto, ProductionLineDto> onEditDependencies;
    private Map<Long, ProductionLineDto> lines = new LinkedHashMap<>();
    private Set<Long> criteriaMatches;
    private String search = "";

    ProductionLineFlowView(ProductionLineFeignService service, Consumer<ProductionLineDto> onEditLine,
                           BiConsumer<ProductionLineDto, ProductionLineDto> onEditDependencies) {
        this.service = service;
        this.onEditLine = onEditLine;
        this.onEditDependencies = onEditDependencies;
        addClassName("aps-line-flow");
    }

    /** Loads all lines for dependency context and pages through matching IDs for the diagram's own nodes. */
    void reload(String criteria) {
        try {
            criteriaMatches = criteria == null || criteria.isBlank() ? null : findCriteriaMatches(criteria);
            var response = service.findAllList();
            if (response == null || !response.getStatusCode().is2xxSuccessful()) {
                throw new IllegalStateException("No lines response");
            }
            List<ProductionLineDto> body = response.getBody() == null ? List.of() : response.getBody();
            lines = body.stream().collect(Collectors.toMap(ProductionLineDto::getId, line -> line,
                    (first, ignored) -> first, LinkedHashMap::new));
        } catch (Exception exception) {
            log.error("Failed to load the production lines of the flow diagram", exception);
            lines = new LinkedHashMap<>();
            criteriaMatches = null;
            AppNotifications.error(I18n.t("aps.line.view.load.error",
                    ServiceErrors.detail(exception).orElse(I18n.t("aps.error.noServiceDetails"))));
        }
        render();
    }

    private Set<Long> findCriteriaMatches(String criteria) {
        Set<Long> matches = new LinkedHashSet<>();
        int page = 0;
        int totalPages;
        do {
            var response = service.findAllFilteredByCriteria(criteria, page, 500);
            PaginatedResponseDto<? extends ProductionLineDto> result =
                    response == null ? null : response.getBody();
            if (response == null || !response.getStatusCode().is2xxSuccessful()
                    || result == null || result.getContent() == null) {
                throw new IllegalStateException("No filtered production-line page response");
            }
            result.getContent().stream().map(ProductionLineDto::getId)
                    .filter(Objects::nonNull).forEach(matches::add);
            totalPages = result.getTotalPages();
            page++;
        } while (page < totalPages);
        return matches;
    }

    void search(String value) {
        search = value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
        if (isVisible()) {
            render();
        }
    }

    List<ProductionLineDto> lines() {
        return List.copyOf(lines.values());
    }

    private void render() {
        removeAll();
        add(legend());
        Map<Long, List<ProductionLineDto>> projects = lines.values().stream()
                .filter(line -> criteriaMatches == null || criteriaMatches.contains(line.getId()))
                .sorted(Comparator.comparing(ProductionLineFlowView::projectName, String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(line -> Objects.toString(line.getName(), ""), String.CASE_INSENSITIVE_ORDER))
                .collect(Collectors.groupingBy(ProductionLineFlowView::projectId, LinkedHashMap::new,
                        Collectors.toList()));
        projects.values().removeIf(own -> own.stream().noneMatch(this::matches));
        if (projects.isEmpty()) {
            add(new Span(I18n.t("aps.line.flow.empty")));
            return;
        }
        projects.forEach((projectId, own) -> add(projectSection(projectId, own)));
    }

    private boolean matches(ProductionLineDto line) {
        return search.isEmpty()
                || Objects.toString(line.getName(), "").toLowerCase(Locale.ROOT).contains(search)
                || Objects.toString(line.getCode(), "").toLowerCase(Locale.ROOT).contains(search)
                || projectName(line).toLowerCase(Locale.ROOT).contains(search);
    }

    private Div legend() {
        Div legend = new Div();
        legend.addClassName("aps-line-flow__legend");
        for (LineDependencyType type : LineDependencyType.values()) {
            Span tag = new Span(typeLabel(type));
            tag.addClassNames("aps-line-flow__tag", "aps-line-flow__tag--" + variant(type));
            legend.add(tag);
        }
        Span help = new Span(I18n.t("aps.line.flow.help"));
        help.addClassName("aps-line-flow__help");
        legend.add(help);
        return legend;
    }

    /** One project: its lines, plus the lines of other projects they depend on (dashed boxes). */
    private Div projectSection(Long projectId, List<ProductionLineDto> own) {
        Map<Long, ProductionLineDto> nodes = new LinkedHashMap<>();
        own.forEach(line -> nodes.put(line.getId(), line));
        List<Edge> edges = new ArrayList<>();
        for (ProductionLineDto line : own) {
            if (line.getDependencies() == null) {
                continue;
            }
            for (LineDependencyDto dependency : line.getDependencies()) {
                ProductionLineDto upstream = lines.get(dependency.getUpstreamLineId());
                if (upstream != null) {
                    edges.add(new Edge(upstream.getId(), line.getId(), dependency));
                }
            }
        }
        edges.forEach(edge -> nodes.putIfAbsent(edge.upstreamId(), lines.get(edge.upstreamId())));

        Map<Long, Integer> columns = new HashMap<>();
        nodes.keySet().forEach(id -> column(id, edges, columns));
        Map<Long, Point> positions = new HashMap<>();
        int rows = layout(nodes, edges, columns, positions);
        int columnCount = columns.values().stream().mapToInt(Integer::intValue).max().orElse(0) + 1;
        long jumping = edges.stream().filter(edge -> !adjacent(edge, columns)).count();
        int width = columnCount * NODE_WIDTH + (columnCount - 1) * COLUMN_GAP;
        int boxesHeight = rows * (NODE_HEIGHT + ROW_GAP);
        int height = boxesHeight + (int) jumping * LANE_HEIGHT;

        Div canvas = new Div();
        canvas.addClassName("aps-line-flow__canvas");
        canvas.getStyle().set("width", width + "px").set("height", height + "px");
        addArrows(canvas, projectId, edges, columns, positions, width, height, boxesHeight);
        nodes.values().forEach(line -> canvas.add(box(line, positions.get(line.getId()),
                projectId.equals(projectId(line)))));

        Div section = new Div();
        section.addClassName("aps-line-flow__project");
        String color = own.get(0).getProject() == null ? null : own.get(0).getProject().getColor();
        if (color != null && !color.isBlank()) {
            section.getStyle().set("--project-color", color);
        }
        H3 title = new H3(projectName(own.get(0)));
        title.addClassName("aps-line-flow__title");
        Span summary = new Span(I18n.t("aps.line.flow.summary", own.size(), edges.size()));
        summary.addClassName("aps-line-flow__summary");
        Div scroll = new Div(canvas);
        scroll.addClassName("aps-line-flow__scroll");
        section.add(title, summary, scroll);
        return section;
    }

    /** Longest chain of dependencies leading to the line; the service refuses cycles. */
    private static int column(Long lineId, List<Edge> edges, Map<Long, Integer> columns) {
        Integer known = columns.get(lineId);
        if (known != null) {
            return known;
        }
        columns.put(lineId, 0);
        int result = 0;
        for (Edge edge : edges) {
            if (edge.downstreamId().equals(lineId)) {
                result = Math.max(result, column(edge.upstreamId(), edges, columns) + 1);
            }
        }
        columns.put(lineId, result);
        return result;
    }

    /**
     * Inside a column, a box sits near the average height of the boxes it depends on, which limits crossing arrows.
     *
     * @return the number of rows of the tallest column
     */
    private static int layout(Map<Long, ProductionLineDto> nodes, List<Edge> edges, Map<Long, Integer> columns,
                              Map<Long, Point> positions) {
        TreeMap<Integer, List<Long>> byColumn = nodes.keySet().stream()
                .collect(Collectors.groupingBy(columns::get, TreeMap::new, Collectors.toList()));
        int rows = byColumn.values().stream().mapToInt(List::size).max().orElse(1);
        Map<Long, Double> rowOf = new HashMap<>();
        byColumn.forEach((column, stage) -> {
            Map<Long, Double> wanted = new HashMap<>();
            stage.forEach(id -> wanted.put(id, edges.stream()
                    .filter(edge -> edge.downstreamId().equals(id) && rowOf.containsKey(edge.upstreamId()))
                    .mapToDouble(edge -> rowOf.get(edge.upstreamId()))
                    .average().orElse((rows - 1) / 2.0)));
            List<Long> ordered = new ArrayList<>(stage);
            ordered.sort(Comparator.comparingDouble(wanted::get));
            double offset = (rows - ordered.size()) / 2.0;
            for (int index = 0; index < ordered.size(); index++) {
                rowOf.put(ordered.get(index), offset + index);
                positions.put(ordered.get(index), new Point(column * (NODE_WIDTH + COLUMN_GAP),
                        (int) Math.round((offset + index) * (NODE_HEIGHT + ROW_GAP)) + ROW_GAP / 2));
            }
        });
        return rows;
    }

    private static boolean adjacent(Edge edge, Map<Long, Integer> columns) {
        return columns.get(edge.downstreamId()) - columns.get(edge.upstreamId()) == 1;
    }

    /** The SVG arrows (no text in them) and, on each arrow, a chip that opens the dependencies. */
    private void addArrows(Div canvas, Long projectId, List<Edge> edges, Map<Long, Integer> columns,
                           Map<Long, Point> positions, int width, int height, int boxesHeight) {
        StringBuilder svg = new StringBuilder("<svg width=\"").append(width).append("\" height=\"")
                .append(height).append("\"><defs>");
        for (LineDependencyType type : LineDependencyType.values()) {
            svg.append("<marker id=\"line-").append(projectId).append('-').append(variant(type))
                    .append("\" viewBox=\"0 0 10 10\" refX=\"9\" refY=\"5\" markerWidth=\"8\" markerHeight=\"8\"")
                    .append(" markerUnits=\"userSpaceOnUse\" orient=\"auto\"><path d=\"M0 0L10 5L0 10z\" class=\"head ")
                    .append(variant(type)).append("\"/></marker>");
        }
        svg.append("</defs>");
        List<Button> chips = new ArrayList<>();
        Map<String, Integer> samePair = new HashMap<>();
        int lane = 0;
        for (Edge edge : edges) {
            Point from = positions.get(edge.upstreamId());
            Point to = positions.get(edge.downstreamId());
            int x1 = from.x() + NODE_WIDTH;
            int y1 = from.y() + NODE_HEIGHT / 2;
            int x2 = to.x();
            int y2 = to.y() + NODE_HEIGHT / 2;
            String path;
            int chipX;
            int chipY;
            if (adjacent(edge, columns)) {
                int middle = (x1 + x2) / 2;
                path = "M" + x1 + " " + y1 + "C" + middle + " " + y1 + " " + middle + " " + y2 + " " + x2 + " " + y2;
                chipX = middle;
                chipY = (y1 + y2) / 2;
            } else {
                // Around the boxes: down through the gap, along a lane, up through the gap before the target.
                int bottom = boxesHeight + lane++ * LANE_HEIGHT + LANE_HEIGHT / 2;
                int left = x1 + 14;
                int right = x2 - 14;
                path = "M" + x1 + " " + y1 + "H" + left + "V" + bottom + "H" + right + "V" + y2 + "H" + x2;
                chipX = (left + right) / 2;
                chipY = bottom;
            }
            // several dependencies between the same two lines: one chip under the other
            chipY += samePair.merge(edge.upstreamId() + ">" + edge.downstreamId(), 1, Integer::sum) * CHIP_HEIGHT
                    - CHIP_HEIGHT;
            LineDependencyType type = edge.dependency().getType();
            svg.append("<path class=\"link ").append(variant(type)).append("\" d=\"").append(path)
                    .append("\" marker-end=\"url(#line-").append(projectId).append('-').append(variant(type))
                    .append(")\"/>");
            chips.add(chip(edge, chipX, chipY));
        }
        svg.append("</svg>");
        Div arrows = new Div();
        arrows.addClassName("aps-line-flow__arrows");
        arrows.getElement().setProperty("innerHTML", svg.toString());
        canvas.add(arrows);
        chips.forEach(canvas::add);
    }

    private Button chip(Edge edge, int x, int y) {
        LineDependencyDto dependency = edge.dependency();
        ProductionLineDto downstream = lines.get(edge.downstreamId());
        LineDependencyType type = dependency.getType();
        int offset = dependency.getShiftOffset() == null ? 0 : dependency.getShiftOffset();
        String text = switch (type) {
            case QUANTITY -> "≥ " + dependency.getQuantityThreshold();
            case TEMPORAL -> I18n.t("aps.line.flow.offset", offset);
            case SEQUENTIAL -> offset == 0 ? typeLabel(type) : I18n.t("aps.line.flow.offset", offset);
            case CONDITIONAL -> Objects.toString(dependency.getConditionLabel(), typeLabel(type));
            case SIMULTANEOUS -> typeLabel(type);
        };
        Button chip = new Button(text, event -> onEditDependencies.accept(downstream, null));
        if (type == LineDependencyType.CONDITIONAL) {
            chip.setIcon((Boolean.TRUE.equals(dependency.getConditionSatisfied())
                    ? VaadinIcon.UNLOCK : VaadinIcon.LOCK).create());
        }
        chip.addThemeVariants(ButtonVariant.LUMO_SMALL);
        chip.addClassNames("aps-line-flow__chip", "aps-line-flow__tag--" + variant(type));
        String value = switch (type) {
            case QUANTITY -> String.valueOf(dependency.getQuantityThreshold());
            case CONDITIONAL -> Objects.toString(dependency.getConditionLabel(), "");
            default -> String.valueOf(offset);
        };
        chip.setTooltipText(I18n.t("aps.line.flow.rule." + type.name(), downstream.getName(),
                lines.get(edge.upstreamId()).getName(), value));
        chip.getStyle().set("left", x + "px").set("top", y + "px");
        return chip;
    }

    private Div box(ProductionLineDto line, Point position, boolean own) {
        Div box = new Div();
        box.addClassName("aps-line-flow__box");
        box.getStyle().set("left", position.x() + "px").set("top", position.y() + "px")
                .set("width", NODE_WIDTH + "px").set("height", NODE_HEIGHT + "px");
        Button name = new Button(line.getName(), event -> onEditLine.accept(line));
        name.addClassName("aps-line-flow__name");
        name.addThemeVariants(ButtonVariant.LUMO_TERTIARY_INLINE);
        name.setTooltipText(line.getName() + " · " + projectName(line) + " · " + I18n.t("aps.line.action.edit"));
        Span rate = new Span(I18n.t("aps.line.flow.rate", String.valueOf(line.getRatePerShift()),
                Objects.toString(line.getUnit(), "")));
        rate.addClassName("aps-line-flow__rate");
        Div footer = new Div();
        footer.addClassName("aps-line-flow__footer");
        boolean active = Boolean.TRUE.equals(line.getActive());
        Span status = new Span(I18n.t(active ? "aps.line.field.active" : "aps.line.flow.inactive"));
        status.addClassNames("aps-line-flow__tag", "aps-line-flow__tag--" + (active ? "active" : "inactive"));
        Button link = new Button(VaadinIcon.LINK.create(), event -> onEditDependencies.accept(line, null));
        link.addThemeVariants(ButtonVariant.LUMO_SMALL, ButtonVariant.LUMO_TERTIARY_INLINE, ButtonVariant.LUMO_ICON);
        link.setTooltipText(I18n.t("aps.line.flow.editDependencies"));
        link.setAriaLabel(I18n.t("aps.line.flow.editDependencies"));
        footer.add(status, link);
        box.add(name, rate, footer);
        if (!own) {
            box.addClassName("aps-line-flow__box--external");
        }
        if (!active) {
            box.addClassName("aps-line-flow__box--inactive");
        }
        DragSource<Div> drag = DragSource.create(box);
        drag.setDragData(line.getId());
        drag.setDraggable(active);
        DropTarget.create(box).addDropListener(event -> event.getDragData()
                .map(lines::get)
                .ifPresent(upstream -> connect(upstream, line)));
        return box;
    }

    /** A box was dropped on another one: the target now depends on the dragged line. */
    private void connect(ProductionLineDto upstream, ProductionLineDto downstream) {
        if (upstream.getId().equals(downstream.getId())) {
            return;
        }
        if (!Objects.equals(upstream.getSiteId(), downstream.getSiteId())) {
            AppNotifications.error(I18n.t("aps.line.flow.otherSite"));
            return;
        }
        onEditDependencies.accept(downstream, upstream);
    }

    private static Long projectId(ProductionLineDto line) {
        return line.getProject() == null || line.getProject().getId() == null ? 0L : line.getProject().getId();
    }

    private static String projectName(ProductionLineDto line) {
        return line.getProject() == null ? "—" : Objects.toString(line.getProject().getName(), "—");
    }

    private static String variant(LineDependencyType type) {
        return type.name().toLowerCase(Locale.ROOT);
    }

    private static String typeLabel(LineDependencyType type) {
        return I18n.t("aps.dependency.type." + type.name());
    }
}
