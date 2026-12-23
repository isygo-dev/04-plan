package eu.isygoit.ui.plan.aps;

import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.router.HasDynamicTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.RouteAlias;
import com.vaadin.flow.spring.annotation.RouteScope;
import com.vaadin.flow.spring.annotation.SpringComponent;
import eu.isygoit.dto.data.ProductionOrderDto;
import eu.isygoit.enums.ProductionOrderStatus;
import eu.isygoit.enums.ProductionPriority;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.aps.MaterialFeignService;
import eu.isygoit.plan.feign.aps.ProductionLineFeignService;
import eu.isygoit.plan.feign.aps.ProductionOrderFeignService;
import eu.isygoit.plan.feign.aps.ProjectFeignService;
import eu.isygoit.ui.common.component.DashboardShortcutsBar;
import eu.isygoit.ui.common.component.DonutChart;
import eu.isygoit.ui.common.component.ModuleHero;
import eu.isygoit.ui.common.component.StatCard;
import eu.isygoit.ui.common.component.StatCardGrid;
import eu.isygoit.ui.common.view.ManagementVerticalView;
import eu.isygoit.ui.plan.aps.layout.ApsMainLayout;
import eu.isygoit.ui.plan.aps.views.start.StartChecklist;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Home of the module: what APS is for (objectives), the size of the production data (key figures that open their
 * screen), how the orders are distributed (charts), the getting-started checklist and shortcuts to the screens in the
 * order in which they are filled in. A figure that cannot be read shows a dash instead of failing the page.
 */
@Slf4j
@RouteAlias(value = "aps/home", layout = ApsMainLayout.class)
@RouteAlias(value = "aps/dashboard", layout = ApsMainLayout.class)
@SpringComponent
@RouteScope
@Route(value = "aps", layout = ApsMainLayout.class)
public class ApsMainView extends ManagementVerticalView implements HasDynamicTitle {

    private static final String UNKNOWN = "—";

    @Autowired
    public ApsMainView(ProjectFeignService projects, ProductionLineFeignService lines,
                       ProductionOrderFeignService orders, MaterialFeignService materials) {
        setSizeFull();
        setPadding(true);
        setSpacing(false);
        addClassName("management-view");

        List<ProductionOrderDto> orderList = read(() -> orders.findAllList(), List.of());
        Div home = new Div(hero(), keyFigures(projects, lines, orders, materials), charts(orderList),
                new StartChecklist(projects, lines, orders), shortcuts());
        home.addClassName("wams-module-home");
        add(home);
    }

    private static ModuleHero hero() {
        return new ModuleHero(VaadinIcon.FACTORY, I18n.t("plan.aps.home.eyebrow"), I18n.t("plan.aps.home.title"),
                I18n.t("plan.aps.home.tagline"))
                .addObjective(VaadinIcon.ROCKET, I18n.t("plan.aps.home.objective.model.title"),
                        I18n.t("plan.aps.home.objective.model.text"))
                .addObjective(VaadinIcon.CLIPBOARD_TEXT, I18n.t("plan.aps.home.objective.orders.title"),
                        I18n.t("plan.aps.home.objective.orders.text"))
                .addObjective(VaadinIcon.CUBES, I18n.t("plan.aps.home.objective.materials.title"),
                        I18n.t("plan.aps.home.objective.materials.text"))
                .addObjective(VaadinIcon.CONNECT, I18n.t("plan.aps.home.objective.dependencies.title"),
                        I18n.t("plan.aps.home.objective.dependencies.text"))
                .addAction(I18n.t("plan.aps.nav.production-orders"), VaadinIcon.CLIPBOARD_TEXT,
                        () -> go("aps/production-orders"), true)
                .addAction(I18n.t("plan.aps.nav.production-lines"), VaadinIcon.CLUSTER,
                        () -> go("aps/production-lines"), false);
    }

    private static StatCardGrid keyFigures(ProjectFeignService projects, ProductionLineFeignService lines,
                                           ProductionOrderFeignService orders, MaterialFeignService materials) {
        return new StatCardGrid(
                figure(VaadinIcon.ROCKET, StatCard.Variant.PRIMARY, "plan.aps.nav.projects",
                        count(() -> projects.getCount()), "aps/projects"),
                figure(VaadinIcon.CLUSTER, StatCard.Variant.SUCCESS, "plan.aps.nav.production-lines",
                        count(() -> lines.getCount()), "aps/production-lines"),
                figure(VaadinIcon.CLIPBOARD_TEXT, StatCard.Variant.WARNING, "plan.aps.nav.production-orders",
                        count(() -> orders.getCount()), "aps/production-orders"),
                figure(VaadinIcon.CUBES, StatCard.Variant.NEUTRAL, "plan.aps.nav.materials",
                        count(() -> materials.getCount()), "aps/materials"));
    }

    private static StatCard figure(VaadinIcon icon, StatCard.Variant variant, String labelKey, String value,
                                   String route) {
        return new StatCard(icon, variant, I18n.t(labelKey), value).withNavigation(() -> go(route));
    }

    private static Div charts(List<ProductionOrderDto> orders) {
        Div charts = new Div(
                donut("plan.aps.home.chart.status", orders, ProductionOrderDto::getStatus,
                        ProductionOrderStatus.values(), "aps.order.status."),
                donut("plan.aps.home.chart.priority", orders, ProductionOrderDto::getPriority,
                        ProductionPriority.values(), "aps.priority."));
        charts.addClassName("wams-module-home__charts");
        return charts;
    }

    private static <E extends Enum<E>> DonutChart donut(String titleKey, List<ProductionOrderDto> orders,
                                                        Function<ProductionOrderDto, E> classifier, E[] values,
                                                        String labelPrefix) {
        Map<E, Long> counts = orders.stream().map(classifier).filter(java.util.Objects::nonNull)
                .collect(Collectors.groupingBy(Function.identity(), Collectors.counting()));
        List<DonutChart.Segment> segments = Arrays.stream(values)
                .map(value -> new DonutChart.Segment(I18n.t(labelPrefix + value.name()),
                        counts.getOrDefault(value, 0L)))
                .toList();
        return new DonutChart(I18n.t(titleKey), I18n.t("plan.aps.home.chart.caption"),
                I18n.t("plan.aps.home.chart.empty"), segments);
    }

    private static DashboardShortcutsBar shortcuts() {
        return new DashboardShortcutsBar(I18n.t("plan.aps.start.shortcuts"), List.of(
                shortcut(VaadinIcon.ROCKET, "plan.aps.nav.projects", "aps/projects"),
                shortcut(VaadinIcon.CLUSTER, "plan.aps.nav.production-lines", "aps/production-lines"),
                shortcut(VaadinIcon.CLIPBOARD_TEXT, "plan.aps.nav.production-orders", "aps/production-orders"),
                shortcut(VaadinIcon.CUBES, "plan.aps.nav.materials", "aps/materials")));
    }

    private static DashboardShortcutsBar.Shortcut shortcut(VaadinIcon icon, String labelKey, String route) {
        return new DashboardShortcutsBar.Shortcut(icon, I18n.t(labelKey), () -> go(route));
    }

    private static void go(String route) {
        UI.getCurrent().navigate(route);
    }

    private static String count(Supplier<ResponseEntity<Long>> reader) {
        Long value = read(() -> reader.get(), null);
        return value == null ? UNKNOWN : String.valueOf(value);
    }

    private static <T> T read(Supplier<ResponseEntity<T>> reader, T fallback) {
        try {
            ResponseEntity<T> response = reader.get();
            return response == null || response.getBody() == null ? fallback : response.getBody();
        } catch (RuntimeException exception) {
            log.warn("A home page figure could not be read", exception);
            return fallback;
        }
    }

    @Override
    public String getPageTitle() {
        return I18n.t("plan.aps.start.title");
    }
}
