package eu.isygoit.ui.plan.workforce.views.schedules;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.HasDynamicTitle;
import com.vaadin.flow.spring.annotation.RouteScope;
import com.vaadin.flow.spring.annotation.SpringComponent;
import eu.isygoit.dto.data.ScheduleDto;
import eu.isygoit.dto.data.ScheduleFindingDto;
import eu.isygoit.dto.data.ScheduleProductionDashboardDto;
import eu.isygoit.dto.data.ScheduleProductionGlobalDto;
import eu.isygoit.dto.data.ScheduleProductionProjectDto;
import eu.isygoit.dto.data.ScheduleSetupChecklistDto;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.workforce.ScheduleFeignService;
import eu.isygoit.ui.common.component.PageHeader;
import eu.isygoit.ui.common.notification.AppNotifications;
import eu.isygoit.ui.plan.workforce.layout.WorkforceMainLayout;
import jakarta.annotation.security.PermitAll;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

@SpringComponent
@RouteScope
@Route(value = "workforce/production-dashboard", layout = WorkforceMainLayout.class)
@PermitAll
@Slf4j
public class ProductionDashboardView extends Div implements HasDynamicTitle {

    private final ScheduleFeignService service;
    private final ComboBox<ScheduleDto> schedule = new ComboBox<>(I18n.t("schedule.dashboard.schedule"));
    private final Div content = new Div();

    public ProductionDashboardView(ScheduleFeignService service) {
        this.service = service;
        addClassName("schedule-production-dashboard");
        schedule.setItemLabelGenerator(this::scheduleLabel);
        schedule.setClearButtonVisible(false);
        schedule.setWidth("min(100%, 34rem)");
        schedule.addValueChangeListener(event -> loadDashboard(event.getValue()));
        Div selector = new Div(schedule);
        selector.addClassName("schedule-production-dashboard__selector");
        add(new PageHeader("plan.workforce.nav.production-dashboard", "schedule.dashboard.subtitle"),
                selector, content);
        loadSchedules();
    }

    private void loadSchedules() {
        try {
            ResponseEntity<List<ScheduleDto>> response = service.list();
            if (response == null || !response.getStatusCode().is2xxSuccessful() || response.getBody() == null) {
                throw new IllegalStateException("Workforce returned no schedules.");
            }
            List<ScheduleDto> schedules = response.getBody().stream()
                    .filter(ScheduleDto::includeProduction)
                    .sorted(Comparator.comparing(ScheduleDto::startDate,
                            Comparator.nullsLast(Comparator.reverseOrder())))
                    .toList();
            schedule.setItems(schedules);
            if (schedules.isEmpty()) {
                content.add(callout(VaadinIcon.INFO_CIRCLE_O, "info",
                        I18n.t("schedule.dashboard.noSchedules")));
            } else {
                schedule.setValue(schedules.get(0));
            }
        } catch (RuntimeException exception) {
            log.error("Failed to load production dashboard schedules", exception);
            content.removeAll();
            content.add(callout(VaadinIcon.WARNING, "blocking", I18n.t("schedule.dashboard.loadError")));
            AppNotifications.error(I18n.t("schedule.dashboard.loadError"));
        }
    }

    private String scheduleLabel(ScheduleDto value) {
        String title = StringUtils.hasText(value.code()) ? value.code() : I18n.t("schedule.view.untitled");
        return title + " · " + Objects.toString(value.startDate(), "—") + " – "
                + Objects.toString(value.endDate(), "—");
    }

    private void loadDashboard(ScheduleDto selected) {
        content.removeAll();
        if (selected == null || selected.id() == null) {
            return;
        }
        try {
            ResponseEntity<ScheduleProductionDashboardDto> response = service.productionDashboard(selected.id());
            if (response == null || !response.getStatusCode().is2xxSuccessful() || response.getBody() == null) {
                throw new IllegalStateException("Workforce returned no production dashboard.");
            }
            render(selected, response.getBody());
        } catch (RuntimeException exception) {
            log.error("Failed to load production dashboard for schedule {}", selected.id(), exception);
            content.add(callout(VaadinIcon.WARNING, "blocking", I18n.t("schedule.dashboard.loadError")));
        }
    }

    private void render(ScheduleDto selected, ScheduleProductionDashboardDto dashboard) {
        if (dashboard.global() == null) {
            content.add(callout(VaadinIcon.WARNING, "blocking", I18n.t("schedule.dashboard.loadError")));
            return;
        }
        content.add(kpis(dashboard.global()));
        content.add(projects(dashboard.global()));
        content.add(alerts(dashboard.alerts(), selected.id()));
        content.add(checklist(dashboard.checklist()));
    }

    private Div kpis(ScheduleProductionGlobalDto global) {
        Div tiles = new Div();
        tiles.addClassName("schedule-kpis");
        tiles.add(kpi(I18n.t("schedule.dashboard.kpi.targets"),
                percent(global.targetAttainmentPercent()), "info"));
        tiles.add(kpi(I18n.t("schedule.dashboard.kpi.lateOrders"),
                NumberFormat.getIntegerInstance().format(global.lateOrderCount()), "warn"));
        tiles.add(kpi(I18n.t("schedule.dashboard.kpi.machineUtilization"),
                percent(global.machineUtilizationPercent()), "info"));
        tiles.add(kpi(I18n.t("schedule.dashboard.kpi.estimatedCost"),
                amount(global.estimatedCost()), "good"));
        return tiles;
    }

    private Div kpi(String label, String value, String tone) {
        Div tile = new Div();
        tile.addClassName("schedule-kpi");
        tile.addClassName("schedule-kpi--" + tone);
        Span metric = new Span(value);
        metric.addClassName("schedule-kpi__value");
        Span caption = new Span(label);
        caption.addClassName("schedule-kpi__label");
        tile.add(metric, caption);
        return tile;
    }

    private Component projects(ScheduleProductionGlobalDto global) {
        Div section = section(I18n.t("schedule.dashboard.projects"));
        List<ScheduleProductionProjectDto> projects = new ArrayList<>(global.projects());
        if (projects.isEmpty()) {
            section.add(callout(VaadinIcon.INFO_CIRCLE_O, "info",
                    I18n.t("schedule.dashboard.projects.empty")));
            return section;
        }
        Grid<ScheduleProductionProjectDto> grid = new Grid<>(ScheduleProductionProjectDto.class, false);
        grid.addClassName("schedule-grid");
        grid.addColumn(ScheduleProductionProjectDto::projectName)
                .setHeader(I18n.t("schedule.production.project")).setAutoWidth(true).setFlexGrow(2);
        grid.addColumn(ScheduleProductionProjectDto::priority)
                .setHeader(I18n.t("schedule.production.order.priority")).setAutoWidth(true);
        grid.addColumn(value -> value.plannedQuantity() + " / " + value.targetQuantity())
                .setHeader(I18n.t("schedule.dashboard.project.progress")).setAutoWidth(true);
        grid.addColumn(value -> percent(value.progressPercent()))
                .setHeader(I18n.t("schedule.dashboard.project.completion")).setAutoWidth(true);
        grid.addColumn(ScheduleProductionProjectDto::lateOrderCount)
                .setHeader(I18n.t("schedule.dashboard.project.lateOrders")).setAutoWidth(true);
        grid.addColumn(value -> amount(value.estimatedCost()))
                .setHeader(I18n.t("schedule.dashboard.kpi.estimatedCost")).setAutoWidth(true);
        grid.addColumn(value -> amount(value.estimatedWorkCost()))
                .setHeader(I18n.t("schedule.dashboard.project.cost.work")).setAutoWidth(true);
        grid.addColumn(value -> amount(value.estimatedMachineCost()))
                .setHeader(I18n.t("schedule.dashboard.project.cost.machine")).setAutoWidth(true);
        grid.addColumn(value -> amount(value.estimatedSetupCost()))
                .setHeader(I18n.t("schedule.dashboard.project.cost.setup")).setAutoWidth(true);
        grid.addColumn(value -> amount(value.estimatedMaterialCost()))
                .setHeader(I18n.t("schedule.dashboard.project.cost.material")).setAutoWidth(true);
        SchedulePaging.paginate(grid, projects);
        section.add(grid);
        return section;
    }

    private Component alerts(List<ScheduleFindingDto> findings, Long scheduleId) {
        Div section = section(I18n.t("schedule.dashboard.alerts"));
        List<ScheduleFindingDto> alerts = findings == null ? List.of() : findings.stream()
                .sorted(Comparator.comparingInt(this::severityOrder)
                        .thenComparing(ScheduleFindingDto::code, Comparator.nullsLast(String::compareTo)))
                .toList();
        Checkbox includeInfo = new Checkbox(I18n.t("schedule.dashboard.alerts.includeInfo"), true);
        Div list = new Div();
        list.addClassName("schedule-production-dashboard__alerts");
        Runnable refresh = () -> {
            list.removeAll();
            List<ScheduleFindingDto> visible = alerts.stream()
                            .filter(finding -> includeInfo.getValue()
                                    || finding.severity() != eu.isygoit.enums.ScheduleFindingSeverity.INFO)
                            .toList();
            if (visible.isEmpty()) {
                        list.add(callout(VaadinIcon.CHECK_CIRCLE_O, "ok", I18n.t("schedule.dashboard.alerts.empty")));
            } else {
                        visible.forEach(finding -> list.add(alert(finding, scheduleId)));
            }
        };
        includeInfo.addValueChangeListener(event -> refresh.run());
        refresh.run();
        section.add(includeInfo, list);
        return section;
    }

    private int severityOrder(ScheduleFindingDto finding) {
        if (finding.severity() == null) {
            return 2;
        }
        return switch (finding.severity()) {
            case BLOCKING -> 0;
            case WARNING -> 1;
            case INFO -> 2;
        };
    }

    private Div alert(ScheduleFindingDto finding, Long scheduleId) {
        Div item = new Div();
        item.addClassName("schedule-production-dashboard__alert");
        String severity = finding.severity() == null ? "INFO"
                : finding.severity().name().toLowerCase(Locale.ROOT);
        Span badge = new Span(I18n.t("schedule.dashboard.alert.severity." + severity));
        badge.addClassName("schedule-production-dashboard__severity");
        badge.addClassName("schedule-production-dashboard__severity--" + severity);
        Span text = new Span(explanationText(
                Objects.toString(finding.message(), Objects.toString(finding.code(), ""))));
        Span object = new Span(objectLabel(finding));
        object.addClassName("schedule-production-dashboard__object");
        Button open = new Button(I18n.t("schedule.dashboard.alert.open"), VaadinIcon.ARROW_RIGHT.create(),
                event -> openFinding(finding, scheduleId));
        Span correction = new Span(I18n.t("schedule.finding.correction") + " : " + FindingCorrections.of(finding));
        item.add(badge, text, correction, object, open);
        return item;
    }

    private String objectLabel(ScheduleFindingDto finding) {
        if (StringUtils.hasText(finding.objectLabel())) {
            return finding.objectLabel();
        }
        String type = Objects.toString(finding.objectType(), "");
        String id = Objects.toString(finding.objectId(), "");
        return type.isBlank() && id.isBlank() ? "" : type + (id.isBlank() ? "" : " · " + id);
    }

    private void openFinding(ScheduleFindingDto finding, Long scheduleId) {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle(I18n.t("schedule.dashboard.alert.details"));
        dialog.add(new Span(explanationText(
                        Objects.toString(finding.message(), Objects.toString(finding.code(), "")))),
                new Span(objectLabel(finding)));
        String destination = destination(finding, scheduleId);
        Button open = new Button(I18n.t("schedule.dashboard.alert.open"), VaadinIcon.ARROW_RIGHT.create(),
                event -> getUI().ifPresent(ui -> ui.navigate(destination)));
        dialog.getFooter().add(open,
                new Button(I18n.t("common.close"), event -> dialog.close()));
        dialog.open();
    }

    private static String explanationText(String value) {
        if (value == null || !value.startsWith("@")) {
            return value;
        }
        // "@key" or "@key|arg0|arg1..."
        String[] parts = value.substring(1).split("\\|", -1);
        return parts.length == 1 ? I18n.t(parts[0])
                : I18n.t(parts[0], (Object[]) java.util.Arrays.copyOfRange(parts, 1, parts.length));
    }

    private String destination(ScheduleFindingDto finding, Long scheduleId) {
        String id = Objects.toString(finding.objectId(), "");
        String objectType = Objects.toString(finding.objectType(), "");
        if ("ProductionLine".equals(objectType)) {
            return "aps/production-lines" + (id.isBlank() ? "" : "?id=" + id);
        }
        if ("ProductionOrder".equals(objectType)) {
            return "aps/production-orders" + (id.isBlank() ? "" : "?id=" + id);
        }
        if ("Machine".equals(objectType)) {
            return "workforce/machines" + (id.isBlank() ? "" : "?id=" + id);
        }
        return "workforce/schedules" + (scheduleId == null ? "" : "?id=" + scheduleId);
    }

    private Component checklist(List<ScheduleSetupChecklistDto> items) {
        Div section = section(I18n.t("schedule.dashboard.checklist"));
        if (items == null || items.isEmpty()) {
            section.add(callout(VaadinIcon.INFO_CIRCLE_O, "info",
                    I18n.t("schedule.dashboard.checklist.empty")));
            return section;
        }
        List<ScheduleSetupChecklistDto> ordered = items.stream()
                .sorted(Comparator.comparingInt(item -> checklistOrder(item.key())))
                .toList();
        Div list = new Div();
        list.addClassName("schedule-production-dashboard__checklist");
        ordered.forEach(item -> list.add(checklistItem(item)));
        section.add(list);
        return section;
    }

    private int checklistOrder(String key) {
        return switch (Objects.toString(key, "")) {
            case "projects" -> 0;
            case "lines" -> 1;
            case "dependencies" -> 2;
            case "orders" -> 3;
            case "materials" -> 4;
            default -> 5;
        };
    }

    private Div checklistItem(ScheduleSetupChecklistDto item) {
        Div row = new Div();
        row.addClassName("schedule-production-dashboard__checklist-item");
        Span status = new Span(item.complete() ? "✓" : "○");
        status.addClassName("schedule-production-dashboard__check");
        status.addClassName(item.complete() ? "schedule-production-dashboard__check--complete"
                : "schedule-production-dashboard__check--pending");
        String key = Objects.toString(item.key(), "unknown");
        Span label = new Span(I18n.t("schedule.dashboard.checklist." + key));
        Anchor go = new Anchor(Objects.toString(item.href(), "#"), I18n.t("schedule.dashboard.checklist.go"));
        go.addClassName("schedule-production-dashboard__go");
        Button help = new Button(VaadinIcon.QUESTION_CIRCLE_O.create(), event -> showChecklistHelp(key));
        help.setAriaLabel(I18n.t("schedule.dashboard.checklist.help"));
        help.setTooltipText(I18n.t("schedule.dashboard.checklist.help"));
        row.add(status, label, go, help);
        return row;
    }

    private void showChecklistHelp(String key) {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle(I18n.t("schedule.dashboard.checklist." + key));
        dialog.add(new Span(I18n.t("schedule.dashboard.checklist." + key + ".help")));
        dialog.getFooter().add(new Button(I18n.t("common.close"), event -> dialog.close()));
        dialog.open();
    }

    private Div section(String title) {
        Div section = new Div();
        section.addClassName("schedule-production-dashboard__section");
        section.add(new H3(title));
        return section;
    }

    private Div callout(VaadinIcon icon, String tone, String text) {
        Div message = new Div(icon.create(), new Span(text));
        message.addClassName("schedule-callout");
        message.addClassName("schedule-callout--" + tone);
        return message;
    }

    private static String percent(double value) {
        return String.format(Locale.ROOT, "%.1f%%", value);
    }

    private static String amount(double value) {
        NumberFormat format = NumberFormat.getNumberInstance();
        format.setMinimumFractionDigits(2);
        format.setMaximumFractionDigits(2);
        return format.format(value);
    }

    @Override
    public String getPageTitle() {
        return I18n.t("plan.workforce.nav.production-dashboard");
    }
}
