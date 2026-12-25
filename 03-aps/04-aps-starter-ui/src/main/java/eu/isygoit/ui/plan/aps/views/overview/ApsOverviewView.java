package eu.isygoit.ui.plan.aps.views.overview;

import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.router.HasDynamicTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.spring.annotation.RouteScope;
import com.vaadin.flow.spring.annotation.SpringComponent;
import eu.isygoit.dto.data.MaterialDeliveryDto;
import eu.isygoit.dto.data.ProductionLineDto;
import eu.isygoit.dto.data.ProductionOrderDto;
import eu.isygoit.enums.MaterialDeliveryStatus;
import eu.isygoit.enums.ProductionPriority;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.aps.MaterialDeliveryFeignService;
import eu.isygoit.plan.feign.aps.ProductionLineFeignService;
import eu.isygoit.plan.feign.aps.ProductionOrderFeignService;
import eu.isygoit.ui.common.component.BarChart;
import eu.isygoit.ui.common.component.DonutChart;
import eu.isygoit.ui.common.component.GaugeChart;
import eu.isygoit.ui.common.component.HeatmapChart;
import eu.isygoit.ui.common.component.PageHeader;
import eu.isygoit.ui.common.component.StatCard;
import eu.isygoit.ui.common.component.StatCardGrid;
import eu.isygoit.ui.common.navigation.DeepLink;
import eu.isygoit.ui.common.view.ManagementVerticalView;
import eu.isygoit.ui.plan.aps.layout.ApsMainLayout;
import eu.isygoit.ui.plan.aps.views.common.ApsEnumTag;
import eu.isygoit.ui.plan.aps.views.common.ApsGridColumns;
import jakarta.annotation.security.PermitAll;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Analysis sheets of the production data: how many orders are open, late or due soon, how the due dates are spread over
 * the coming weeks by priority, which projects hold the open quantity, the state of the material deliveries and the
 * orders to watch, each with a link to its screen. Read-only; a block whose data cannot be read stays empty instead of
 * failing the page.
 */
@Slf4j
@SpringComponent
@RouteScope
@Route(value = "aps/overview", layout = ApsMainLayout.class)
@PermitAll
public class ApsOverviewView extends ManagementVerticalView implements HasDynamicTitle {

    private static final double ON_TIME_GOOD = 95.0;
    private static final double ON_TIME_WARN = 80.0;
    private static final int SOON_DAYS = 7;
    private static final int HEATMAP_WEEKS = 12;
    private static final int TOP_ITEMS = 8;
    private static final int WATCH_LIST_SIZE = 15;

    private final LocalDate today = LocalDate.now();

    @Autowired
    public ApsOverviewView(ProductionOrderFeignService orders, ProductionLineFeignService lines,
                           MaterialDeliveryFeignService deliveries) {
        setSizeFull();
        setPadding(true);
        setSpacing(false);
        addClassName("management-view");

        List<ProductionOrderDto> open = read(() -> orders.findAllList()).stream()
                .filter(order -> order.getStatus() != null && order.getStatus().isOpen()).toList();
        List<ProductionLineDto> lineList = read(() -> lines.findAllList());
        List<MaterialDeliveryDto> deliveryList = read(() -> deliveries.findAllList());

        Div content = new Div(keyFigures(open), gauge(open), charts(open, lineList, deliveryList),
                heatmap(open), watchList(open));
        content.addClassName("wams-module-home");
        add(new PageHeader("plan.aps.overview.title", "plan.aps.overview.subtitle"), content);
    }

    private StatCardGrid keyFigures(List<ProductionOrderDto> open) {
        long late = open.stream().filter(this::isLate).count();
        long soon = open.stream().filter(this::isDueSoon).count();
        long quantity = open.stream().map(ProductionOrderDto::getQuantity).filter(Objects::nonNull)
                .mapToLong(Long::longValue).sum();
        return new StatCardGrid(
                new StatCard(VaadinIcon.CLIPBOARD_TEXT, StatCard.Variant.PRIMARY,
                        I18n.t("plan.aps.overview.kpi.open"), String.valueOf(open.size())),
                new StatCard(VaadinIcon.WARNING, late > 0 ? StatCard.Variant.WARNING : StatCard.Variant.SUCCESS,
                        I18n.t("plan.aps.overview.kpi.late"), String.valueOf(late),
                        I18n.t("plan.aps.overview.kpi.late.tooltip")),
                new StatCard(VaadinIcon.CALENDAR_CLOCK, StatCard.Variant.NEUTRAL,
                        I18n.t("plan.aps.overview.kpi.soon", String.valueOf(SOON_DAYS)), String.valueOf(soon)),
                new StatCard(VaadinIcon.CUBES, StatCard.Variant.NEUTRAL,
                        I18n.t("plan.aps.overview.kpi.quantity"), String.valueOf(quantity)));
    }

    private GaugeChart gauge(List<ProductionOrderDto> open) {
        long onTime = open.stream().filter(order -> !isLate(order)).count();
        double percent = open.isEmpty() ? 100.0 : onTime * 100.0 / open.size();
        return new GaugeChart(I18n.t("plan.aps.overview.gauge.title"), percent,
                I18n.t("plan.aps.overview.gauge.caption", String.valueOf(onTime), String.valueOf(open.size())),
                ON_TIME_GOOD, ON_TIME_WARN, I18n.t("plan.aps.overview.gauge.good"),
                I18n.t("plan.aps.overview.gauge.warn"), I18n.t("plan.aps.overview.gauge.bad"));
    }

    private Div charts(List<ProductionOrderDto> open, List<ProductionLineDto> lines,
                       List<MaterialDeliveryDto> deliveries) {
        Div charts = new Div(lateBars(open), projectBars(open), deliveryDonut(deliveries), lineDonut(lines));
        charts.addClassName("wams-module-home__charts");
        return charts;
    }

    private BarChart lateBars(List<ProductionOrderDto> open) {
        List<BarChart.Bar> bars = open.stream().filter(this::isLate)
                .sorted(Comparator.comparingLong(this::daysLate).reversed()).limit(TOP_ITEMS)
                .map(order -> new BarChart.Bar(label(order), daysLate(order),
                        I18n.t("plan.aps.overview.days", String.valueOf(daysLate(order))),
                        I18n.t("plan.aps.overview.late.tooltip", label(order), project(order), String.valueOf(order.getDueDate()),
                                String.valueOf(order.getQuantity())),
                        "var(--wams-severity-blocking)"))
                .toList();
        return new BarChart(I18n.t("plan.aps.overview.late.title"), I18n.t("plan.aps.overview.late.empty"), bars);
    }

    private BarChart projectBars(List<ProductionOrderDto> open) {
        Map<String, Long> byProject = open.stream().filter(order -> order.getQuantity() != null)
                .collect(Collectors.groupingBy(this::project, Collectors.summingLong(ProductionOrderDto::getQuantity)));
        List<BarChart.Bar> bars = byProject.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed()).limit(TOP_ITEMS)
                .map(entry -> new BarChart.Bar(entry.getKey(), entry.getValue(), String.valueOf(entry.getValue()),
                        I18n.t("plan.aps.overview.projects.tooltip", entry.getKey(), String.valueOf(entry.getValue())),
                        null))
                .toList();
        return new BarChart(I18n.t("plan.aps.overview.projects.title"), I18n.t("plan.aps.overview.projects.empty"),
                bars);
    }

    private static DonutChart deliveryDonut(List<MaterialDeliveryDto> deliveries) {
        Map<MaterialDeliveryStatus, Long> byStatus = deliveries.stream().filter(value -> value.getStatus() != null)
                .collect(Collectors.groupingBy(MaterialDeliveryDto::getStatus, Collectors.counting()));
        List<DonutChart.Segment> segments = List.of(
                new DonutChart.Segment(I18n.t("aps.material.delivery.status.EXPECTED"),
                        byStatus.getOrDefault(MaterialDeliveryStatus.EXPECTED, 0L), "var(--wams-severity-info)"),
                new DonutChart.Segment(I18n.t("aps.material.delivery.status.DELAYED"),
                        byStatus.getOrDefault(MaterialDeliveryStatus.DELAYED, 0L), "var(--wams-severity-warning)"),
                new DonutChart.Segment(I18n.t("aps.material.delivery.status.RECEIVED"),
                        byStatus.getOrDefault(MaterialDeliveryStatus.RECEIVED, 0L), "var(--wams-severity-ok)"));
        return new DonutChart(I18n.t("plan.aps.overview.deliveries.title"),
                I18n.t("plan.aps.overview.deliveries.caption"), I18n.t("plan.aps.overview.deliveries.empty"), segments);
    }

    private static DonutChart lineDonut(List<ProductionLineDto> lines) {
        Map<String, Long> byProject = lines.stream()
                .collect(Collectors.groupingBy(line -> line.getProject() == null || line.getProject().getName() == null
                        ? "—" : line.getProject().getName(), java.util.TreeMap::new, Collectors.counting()));
        List<DonutChart.Segment> segments = byProject.entrySet().stream()
                .map(entry -> new DonutChart.Segment(entry.getKey(), entry.getValue())).toList();
        return new DonutChart(I18n.t("plan.aps.overview.lines.title"), I18n.t("plan.aps.overview.lines.caption"),
                I18n.t("plan.aps.overview.lines.empty"), segments);
    }

    /** Open orders by priority (rows) and due week (columns); the first column holds the orders already late. */
    private HeatmapChart heatmap(List<ProductionOrderDto> open) {
        LocalDate firstWeek = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        ProductionPriority[] priorities = ProductionPriority.values();
        List<String> columns = new ArrayList<>();
        columns.add(I18n.t("plan.aps.overview.heatmap.late"));
        for (int week = 0; week < HEATMAP_WEEKS; week++) {
            columns.add(firstWeek.plusWeeks(week).format(java.time.format.DateTimeFormatter.ofPattern("dd/MM")));
        }
        double[][] counts = new double[priorities.length][columns.size()];
        long[][] quantities = new long[priorities.length][columns.size()];
        for (ProductionOrderDto order : open) {
            if (order.getPriority() == null || order.getDueDate() == null) {
                continue;
            }
            int column = isLate(order) ? 0 : 1 + (int) ChronoUnit.WEEKS.between(firstWeek,
                    order.getDueDate().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)));
            if (column < 0 || column >= columns.size()) {
                continue;
            }
            counts[order.getPriority().ordinal()][column] += 1;
            quantities[order.getPriority().ordinal()][column] += Objects.requireNonNullElse(order.getQuantity(), 0L);
        }
        String[][] tooltips = new String[priorities.length][columns.size()];
        List<String> rows = new ArrayList<>();
        for (int row = 0; row < priorities.length; row++) {
            rows.add(I18n.t("aps.priority." + priorities[row].name()));
            for (int column = 0; column < columns.size(); column++) {
                tooltips[row][column] = I18n.t("plan.aps.overview.heatmap.tooltip", rows.get(row), columns.get(column),
                        String.valueOf((long) counts[row][column]), String.valueOf(quantities[row][column]));
            }
        }
        return new HeatmapChart(I18n.t("plan.aps.overview.heatmap.title"), I18n.t("plan.aps.overview.heatmap.empty"),
                I18n.t("plan.aps.overview.heatmap.low"), I18n.t("plan.aps.overview.heatmap.high"), rows, columns,
                counts, tooltips);
    }

    private Div watchList(List<ProductionOrderDto> open) {
        List<ProductionOrderDto> watch = open.stream().filter(order -> isLate(order) || isDueSoon(order))
                .sorted(Comparator.comparing(ProductionOrderDto::getDueDate)).limit(WATCH_LIST_SIZE).toList();
        Div section = new Div(new H3(I18n.t("plan.aps.overview.watch.title")));
        section.addClassName("wams-donut-chart");
        if (watch.isEmpty()) {
            section.add(new Span(I18n.t("plan.aps.overview.watch.empty")));
            return section;
        }
        Grid<ProductionOrderDto> grid = new Grid<>();
        grid.addComponentColumn(order -> ApsGridColumns.withTooltip(
                DeepLink.link(label(order), "aps/production-orders", order.getReference(),
                        I18n.t("plan.aps.overview.link.order")), label(order)))
                .setHeader(I18n.t("aps.order.field.reference")).setAutoWidth(true);
        grid.addComponentColumn(order -> ApsGridColumns.withTooltip(
                DeepLink.link(project(order), "aps/projects", project(order),
                        I18n.t("plan.aps.overview.link.project")), project(order)))
                .setHeader(I18n.t("aps.order.field.project")).setAutoWidth(true);
        grid.addComponentColumn(order -> {
            String lineName = order.getLine() == null ? "" : order.getLine().getName();
            return ApsGridColumns.withTooltip(DeepLink.link(lineName, "aps/production-lines",
                    order.getLine() == null ? null : order.getLine().getName(),
                    I18n.t("plan.aps.overview.link.line")), lineName);
        }).setHeader(I18n.t("aps.order.field.line")).setAutoWidth(true);
        ApsGridColumns.textColumn(grid, I18n.t("aps.order.field.dueDate"),
                order -> ApsGridColumns.date(order.getDueDate()));
        grid.addComponentColumn(order -> {
            Span badge = dueBadge(order);
            return ApsGridColumns.withTooltip(badge, badge.getText());
        })
                .setHeader(I18n.t("plan.aps.overview.watch.due")).setAutoWidth(true);
        grid.addComponentColumn(order -> {
                    Span tag = ApsEnumTag.ofOrUnknown(order.getPriority(), "aps.priority");
                    return ApsGridColumns.withTooltip(tag, tag.getText());
                })
                .setHeader(I18n.t("aps.order.field.priority")).setAutoWidth(true);
        grid.setItems(watch);
        grid.setAllRowsVisible(true);
        section.add(grid);
        return section;
    }

    private Span dueBadge(ProductionOrderDto order) {
        boolean late = isLate(order);
        long days = late ? daysLate(order) : ChronoUnit.DAYS.between(today, order.getDueDate());
        Span badge = new Span(I18n.t(late ? "plan.aps.overview.badge.late" : "plan.aps.overview.badge.soon",
                String.valueOf(days)));
        badge.getElement().getThemeList().add("badge " + (late ? "error" : days <= 2 ? "warning" : "contrast"));
        return ApsGridColumns.withTooltip(badge, badge.getText());
    }

    private boolean isLate(ProductionOrderDto order) {
        return order.getDueDate() != null && order.getDueDate().isBefore(today);
    }

    private boolean isDueSoon(ProductionOrderDto order) {
        return order.getDueDate() != null && !order.getDueDate().isBefore(today)
                && !order.getDueDate().isAfter(today.plusDays(SOON_DAYS));
    }

    private long daysLate(ProductionOrderDto order) {
        return order.getDueDate() == null ? 0 : ChronoUnit.DAYS.between(order.getDueDate(), today);
    }

    private String project(ProductionOrderDto order) {
        return order.getProject() == null || order.getProject().getName() == null ? "—" : order.getProject().getName();
    }

    private static String label(ProductionOrderDto order) {
        return order.getReference() != null ? order.getReference() : Objects.toString(order.getCode(), "—");
    }

    private static <T> List<T> read(Supplier<ResponseEntity<List<T>>> reader) {
        try {
            ResponseEntity<List<T>> response = reader.get();
            return response == null || response.getBody() == null ? List.of() : response.getBody();
        } catch (RuntimeException exception) {
            log.warn("An analysis sheet could not read its data", exception);
            return List.of();
        }
    }

    @Override
    public String getPageTitle() {
        return I18n.t("plan.aps.overview.title");
    }
}
