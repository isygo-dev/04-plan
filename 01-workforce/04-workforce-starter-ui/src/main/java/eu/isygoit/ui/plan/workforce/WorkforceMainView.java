package eu.isygoit.ui.plan.workforce;

import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.router.HasDynamicTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.RouteAlias;
import com.vaadin.flow.spring.annotation.RouteScope;
import com.vaadin.flow.spring.annotation.SpringComponent;
import eu.isygoit.dto.data.ScheduleDto;
import eu.isygoit.enums.ScheduleStatus;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.workforce.EmployeeFeignService;
import eu.isygoit.plan.feign.workforce.MachineFeignService;
import eu.isygoit.plan.feign.workforce.ScheduleFeignService;
import eu.isygoit.plan.feign.workforce.TeamFeignService;
import eu.isygoit.ui.common.component.DashboardShortcutsBar;
import eu.isygoit.ui.common.component.DonutChart;
import eu.isygoit.ui.common.component.ModuleHero;
import eu.isygoit.ui.common.component.StatCard;
import eu.isygoit.ui.common.component.StatCardGrid;
import eu.isygoit.ui.common.view.ManagementVerticalView;
import eu.isygoit.ui.plan.workforce.layout.WorkforceMainLayout;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Home of the module: what Workforce is for (objectives), the size of the workforce (key figures that open their
 * screen), how the plannings are distributed (charts) and shortcuts to the working screens. A figure that cannot be
 * read shows a dash instead of failing the page.
 */
@Slf4j
@RouteAlias(value = "workforce/home", layout = WorkforceMainLayout.class)
@RouteAlias(value = "workforce/dashboard", layout = WorkforceMainLayout.class)
@SpringComponent
@RouteScope
@Route(value = "workforce", layout = WorkforceMainLayout.class)
public class WorkforceMainView extends ManagementVerticalView implements HasDynamicTitle {

    private static final String UNKNOWN = "—";

    @Autowired
    public WorkforceMainView(EmployeeFeignService employees, MachineFeignService machines, TeamFeignService teams,
                             ScheduleFeignService schedules) {
        setSizeFull();
        setPadding(true);
        setSpacing(false);
        addClassName("management-view");

        List<ScheduleDto> scheduleList = read(() -> schedules.list(), List.of());
        Div home = new Div(hero(), keyFigures(employees, machines, teams, scheduleList), charts(scheduleList),
                shortcuts());
        home.addClassName("wams-module-home");
        add(home);
    }

    private static ModuleHero hero() {
        return new ModuleHero(VaadinIcon.CALENDAR_USER, I18n.t("plan.workforce.home.eyebrow"),
                I18n.t("plan.workforce.home.title"), I18n.t("plan.workforce.home.tagline"))
                .addObjective(VaadinIcon.USERS, I18n.t("plan.workforce.home.objective.cover.title"),
                        I18n.t("plan.workforce.home.objective.cover.text"))
                .addObjective(VaadinIcon.SCALE_UNBALANCE, I18n.t("plan.workforce.home.objective.rules.title"),
                        I18n.t("plan.workforce.home.objective.rules.text"))
                .addObjective(VaadinIcon.COG, I18n.t("plan.workforce.home.objective.machines.title"),
                        I18n.t("plan.workforce.home.objective.machines.text"))
                .addObjective(VaadinIcon.CHART, I18n.t("plan.workforce.home.objective.optimize.title"),
                        I18n.t("plan.workforce.home.objective.optimize.text"))
                .addAction(I18n.t("plan.workforce.nav.schedules"), VaadinIcon.CALENDAR, () -> go("workforce/schedules"),
                        true)
                .addAction(I18n.t("plan.workforce.nav.production-dashboard"), VaadinIcon.DASHBOARD,
                        () -> go("workforce/production-dashboard"), false);
    }

    private StatCardGrid keyFigures(EmployeeFeignService employees, MachineFeignService machines,
                                    TeamFeignService teams, List<ScheduleDto> scheduleList) {
        return new StatCardGrid(
                figure(VaadinIcon.USER, StatCard.Variant.PRIMARY, "plan.workforce.nav.employees",
                        count(() -> employees.getCount()), "workforce/employees"),
                figure(VaadinIcon.COG, StatCard.Variant.NEUTRAL, "plan.workforce.nav.machines",
                        count(() -> machines.getCount()), "workforce/machines"),
                figure(VaadinIcon.GROUP, StatCard.Variant.SUCCESS, "plan.workforce.nav.teams",
                        count(() -> teams.getCount()), "workforce/teams"),
                figure(VaadinIcon.CALENDAR, StatCard.Variant.WARNING, "plan.workforce.nav.schedules",
                        String.valueOf(scheduleList.size()), "workforce/schedules"));
    }

    private static StatCard figure(VaadinIcon icon, StatCard.Variant variant, String labelKey, String value,
                                   String route) {
        return new StatCard(icon, variant, I18n.t(labelKey), value).withNavigation(() -> go(route));
    }

    private static Div charts(List<ScheduleDto> schedules) {
        Map<ScheduleStatus, Long> byStatus = schedules.stream().filter(value -> value.status() != null)
                .collect(Collectors.groupingBy(ScheduleDto::status, Collectors.counting()));
        List<DonutChart.Segment> statusSegments = Arrays.stream(ScheduleStatus.values())
                .map(status -> new DonutChart.Segment(
                        I18n.t("schedule.status." + status.name().toLowerCase(Locale.ROOT)),
                        byStatus.getOrDefault(status, 0L)))
                .toList();
        long withProduction = schedules.stream().filter(value -> Boolean.TRUE.equals(value.includeProduction())).count();
        List<DonutChart.Segment> scopeSegments = List.of(
                new DonutChart.Segment(I18n.t("plan.workforce.home.chart.scope.production"), withProduction),
                new DonutChart.Segment(I18n.t("plan.workforce.home.chart.scope.staff"),
                        schedules.size() - withProduction));
        Div charts = new Div(
                new DonutChart(I18n.t("plan.workforce.home.chart.status"),
                        I18n.t("plan.workforce.home.chart.caption"), I18n.t("plan.workforce.home.chart.empty"),
                        statusSegments),
                new DonutChart(I18n.t("plan.workforce.home.chart.scope"),
                        I18n.t("plan.workforce.home.chart.caption"), I18n.t("plan.workforce.home.chart.empty"),
                        scopeSegments));
        charts.addClassName("wams-module-home__charts");
        return charts;
    }

    private static DashboardShortcutsBar shortcuts() {
        return new DashboardShortcutsBar(I18n.t("plan.workforce.dashboard.quick.actions"), List.of(
                shortcut(VaadinIcon.USER, "plan.workforce.nav.employees", "workforce/employees"),
                shortcut(VaadinIcon.CLOCK, "plan.workforce.nav.shift-templates", "workforce/shift-templates"),
                shortcut(VaadinIcon.COG, "plan.workforce.nav.machines", "workforce/machines"),
                shortcut(VaadinIcon.GROUP, "plan.workforce.nav.teams", "workforce/teams"),
                shortcut(VaadinIcon.CALENDAR, "plan.workforce.nav.schedules", "workforce/schedules")));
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
        return I18n.t("plan.workforce.dashboard.title");
    }
}
