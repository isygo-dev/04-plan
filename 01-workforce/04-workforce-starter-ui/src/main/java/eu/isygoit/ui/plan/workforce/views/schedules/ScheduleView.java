package eu.isygoit.ui.plan.workforce.views.schedules;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.checkbox.CheckboxGroup;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.confirmdialog.ConfirmDialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.contextmenu.MenuItem;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.menubar.MenuBar;
import com.vaadin.flow.component.menubar.MenuBarVariant;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.progressbar.ProgressBar;
import com.vaadin.flow.component.tabs.Tab;
import com.vaadin.flow.component.tabs.TabSheet;
import eu.isygoit.ui.plan.workforce.views.schedules.dialog.ScheduleImportFailureDialog;
import eu.isygoit.ui.plan.workforce.views.schedules.dialog.ScheduleCalculationHistoryDialog;
import com.vaadin.flow.component.details.Details;
import com.vaadin.flow.data.renderer.ComponentRenderer;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.server.StreamResource;
import com.vaadin.flow.spring.annotation.RouteScope;
import com.vaadin.flow.spring.annotation.SpringComponent;
import eu.isygoit.dto.data.*;
import eu.isygoit.dto.common.PaginatedResponseDto;
import eu.isygoit.dto.data.SiteDto;
import eu.isygoit.enums.ScheduleAssignmentOrigin;
import eu.isygoit.enums.ScheduleFindingSeverity;
import eu.isygoit.enums.ScheduleStatus;
import eu.isygoit.enums.WorkforceRuleType;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.aps.ApsProductionModelFeignService;
import eu.isygoit.plan.feign.aps.ApsProductionLineDependencyFeignService;
import eu.isygoit.plan.feign.workforce.*;
import eu.isygoit.ui.common.component.PageHeader;
import eu.isygoit.ui.common.filters.FilterBar;
import eu.isygoit.ui.common.notification.AppNotifications;
import eu.isygoit.ui.plan.workforce.layout.WorkforceMainLayout;
import eu.isygoit.ui.plan.workforce.views.common.BackgroundActions;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceCardActions;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceEnumTag;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceListCard;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceCriteriaSupport;
import eu.isygoit.dto.response.ScenarioComparison;
import eu.isygoit.ui.plan.workforce.views.schedules.dialog.ScheduleAssignmentEditDialog;
import eu.isygoit.ui.plan.workforce.views.schedules.dialog.ScheduleAssignmentSwapDialog;
import eu.isygoit.ui.plan.workforce.views.schedules.dialog.ScheduleCreateDialog;
import eu.isygoit.ui.plan.workforce.views.schedules.dialog.ScheduleOptionsDialog;
import eu.isygoit.ui.plan.workforce.views.schedules.dialog.SchedulePublishedVersionDialog;
import jakarta.annotation.security.PermitAll;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@SpringComponent
@RouteScope
@Route(value = "workforce/schedules", layout = WorkforceMainLayout.class)
@PermitAll
@Slf4j
public class ScheduleView extends Div {
    private final ScheduleFeignService service;
    private final SiteFeignService sites;
    private final RuleSetFeignService ruleSets;
    private final OptimizationProfileFeignService optimizationProfiles;
    private final EmployeeFeignService employees;
    private final ApsProductionModelFeignService productionModels;
    private final ApsProductionLineDependencyFeignService productionLineDependencies;
    private final Div scheduleList = WorkforceListCard.collection();
    private final ComboBox<SiteDto> siteFilter = new ComboBox<>();
    private final FilterBar filterBar;
    private final Button previousPage = new Button(VaadinIcon.CHEVRON_LEFT.create());
    private final Button nextPage = new Button(VaadinIcon.CHEVRON_RIGHT.create());
    private final Span pageLabel = new Span();
    private final Div detail = new Div();
    private final Span scheduleCount = new Span();
    private boolean analyticsFiltersOpened;
    private final BackgroundActions background;
    private final List<com.vaadin.flow.shared.Registration> registrations = new ArrayList<>();
    private boolean attachedBefore;
    private long lastJobRefresh;
    private static final String JOB_POLL_KEY = "schedule-jobs";
    /** What the user was looking at, restored when the details are rebuilt. */
    private String selectedTabKey;
    private final java.util.Map<String, Tab> renderedTabs = new java.util.HashMap<>();
    private int ganttSubTab;
    private int productionSubTab;
    /** Schedules whose failed automatic import has already been explained, so polling does not repeat it. */
    private final java.util.Set<Long> explainedImportFailures = new java.util.HashSet<>();
    private List<ScheduleDto> scheduleItems = new ArrayList<>();
    private String criteria = "";
    private int page;
    private int totalPages = 1;
    private static final int PAGE_SIZE = 20;
    private ScheduleDto selectedSchedule;
    private ScheduleProductionGlobalDto productionGlobalForSelectedSchedule;

    private record ProductionAnalyticsViews(ScheduleProductionGlobalDto global,
                                            ScheduleProductionFilterState filters,
                                            ScheduleAnalyticsFilterBar filterBar,
                                            ScheduleProductionGanttChart gantt,
                                            ScheduleProductionMachineGrid machines,
                                            ScheduleMachineCapacityWeekGrid capacity,
                                            ScheduleProductionEmployeeGrid employees,
                                            ScheduleDependencyGraphDto dependencies) {
    }

    @Autowired
    public ScheduleView(ScheduleFeignService service, SiteFeignService sites,
                        RuleSetFeignService ruleSets, EmployeeFeignService employees,
                        ApsProductionModelFeignService productionModels,
                        ApsProductionLineDependencyFeignService productionLineDependencies,
                        OptimizationProfileFeignService optimizationProfiles,
                        BackgroundActions background) {
        this.background = background;
        this.service = service;
        this.sites = sites;
        this.ruleSets = ruleSets;
        this.optimizationProfiles = optimizationProfiles;
        this.employees = employees;
        this.productionModels = productionModels;
        this.productionLineDependencies = productionLineDependencies;
        addClassNames("management-view", "administration-view", "schedule-view");
        filterBar = new FilterBar(WorkforceCriteriaSupport.fetchMetadata(service::getAnnotatedCriteria),
                List.of(), Map.of("status", ScheduleStatus.class));
        filterBar.setEnumLabelPrefix("status", "schedule.status");
        filterBar.addClassName("management-filter-bar");
        filterBar.setOnApply(value -> {
            criteria = value;
            page = 0;
            refresh();
        });
        filterBar.setOnClear(() -> {
            criteria = "";
            page = 0;
            refresh();
        });
        siteFilter.setPlaceholder(I18n.t("schedule.field.site"));
        siteFilter.getElement().setProperty("accessibleName", I18n.t("schedule.field.site"));
        siteFilter.setPrefixComponent(VaadinIcon.MAP_MARKER.create());
        siteFilter.addClassName("schedule-toolbar__site");
        siteFilter.setItemLabelGenerator(SiteDto::getName);
        siteFilter.setClearButtonVisible(true);
        siteFilter.addValueChangeListener(event -> {
            page = 0;
            refresh();
        });
        previousPage.addClickListener(event -> {
            if (page > 0) {
                page--;
                refresh();
            }
        });
        nextPage.addClickListener(event -> {
            if (page + 1 < totalPages) {
                page++;
                refresh();
            }
        });
        Div pagination = new Div(previousPage, pageLabel, nextPage);
        pagination.addClassName("workforce-pagination");
        Button create = new Button(I18n.t("schedule.view.create"), VaadinIcon.PLUS.create(),
                event -> createDialog().open());
        create.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        Button refresh = new Button(I18n.t("schedule.view.refresh"), VaadinIcon.REFRESH.create(),
                event -> refresh());
        refresh.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
        Div headerActions = ScheduleWidgets.box("schedule-actions__group");
        headerActions.add(create, refresh);
        add(new PageHeader("schedule.view.title", "schedule.view.subtitle").withAction(headerActions));

        // Toolbar over the whole width (list toggle, site, criteria), then the workspace: the schedules to choose
        // from on the side (a swipeable strip on small screens) and the selected schedule in the main area.
        Span sidebarTitle = new Span(I18n.t("schedule.view.sidebar"));
        sidebarTitle.addClassName("schedule-sidebar__title");
        scheduleCount.addClassName("schedule-tab__count");
        Div sidebarHeader = ScheduleWidgets.box("schedule-sidebar__header");
        sidebarHeader.add(sidebarTitle, scheduleCount);
        Div sidebarList = ScheduleWidgets.box("schedule-sidebar__list");
        sidebarList.add(scheduleList, pagination);
        Div sidebar = ScheduleWidgets.box("schedule-sidebar");
        sidebar.add(sidebarHeader, sidebarList);
        detail.addClassName("schedule-main");
        Div workspace = ScheduleWidgets.box("schedule-workspace");
        workspace.add(sidebar, detail);
        Button toggleList = new Button(VaadinIcon.LIST.create(),
                event -> workspace.getElement().getClassList().set("schedule-workspace--focus",
                        !workspace.getElement().getClassList().contains("schedule-workspace--focus")));
        toggleList.addThemeVariants(ButtonVariant.LUMO_ICON);
        toggleList.addClassName("schedule-toolbar__toggle");
        toggleList.setTooltipText(I18n.t("schedule.view.toggleList"));
        toggleList.setAriaLabel(I18n.t("schedule.view.toggleList"));
        Div toolbar = ScheduleWidgets.box("schedule-toolbar");
        toolbar.add(toggleList, siteFilter, filterBar);
        add(toolbar, workspace);
        loadSites();
        refresh();
    }

    private void refresh() {
        try {
            ResponseEntity<PaginatedResponseDto<ScheduleDto>> response =
                    service.findAllFilteredByCriteria(criteria, page, PAGE_SIZE,
                            siteFilter.getValue() == null ? null : siteFilter.getValue().getId());
            PaginatedResponseDto<ScheduleDto> result = response == null ? null : response.getBody();
            scheduleItems = result == null || result.getContent() == null
                    ? new ArrayList<>() : new ArrayList<>(result.getContent());
            totalPages = result == null ? 1 : Math.max(1, result.getTotalPages());
            if (page >= totalPages) {
                page = totalPages - 1;
            }

            scheduleCount.setText(String.valueOf(result == null ? 0 : result.getTotalElements()));
            updatePagination();
            Object selectedId = selectedSchedule == null ? null : selectedSchedule.id();
            selectedSchedule = selectedId == null ? null : scheduleItems.stream()
                    .filter(value -> Objects.equals(value.id(), selectedId)).findFirst().orElse(null);
            renderScheduleList();
            if (selectedSchedule == null) {
                detail.removeAll();
                detail.add(WorkforceListCard.state(VaadinIcon.INFO_CIRCLE_O,
                        I18n.t("schedule.view.select.title"), I18n.t("schedule.view.select.description"), false));
            } else {
                showDetails(selectedSchedule);
            }

            getUI().ifPresent(this::applyPolling);
        } catch (RuntimeException exception) {
            log.error("Failed to load Workforce schedules", exception);
            scheduleItems = new ArrayList<>();
            selectedSchedule = null;
            scheduleList.removeAll();
            scheduleList.add(errorState("schedule.view.load.error"));
            detail.removeAll();
        }
    }

    /** Reloads the screen only if a status, a calculation or a result of the listed schedules has changed. */
    private void refreshIfChanged() {
        try {
            ResponseEntity<PaginatedResponseDto<ScheduleDto>> response =
                    service.findAllFilteredByCriteria(criteria, page, PAGE_SIZE,
                            siteFilter.getValue() == null ? null : siteFilter.getValue().getId());
            PaginatedResponseDto<ScheduleDto> result = response == null ? null : response.getBody();
            if (result != null && result.getContent() != null
                    && !states(result.getContent()).equals(states(scheduleItems))) {
                refresh();
            }
        } catch (RuntimeException exception) {
            log.warn("Failed to check the Workforce schedules; the next poll will retry", exception);
        }
    }

    private static List<String> states(List<ScheduleDto> schedules) {
        return schedules.stream()
                .map(value -> value.id() + "|" + value.status() + "|" + value.planJobStatus() + "|"
                        + value.rollingWindowIndex() + "|" + value.assignments().size())
                .toList();
    }

    /** Selects the tab the user was on, then remembers the next choices. */
    private void restoreTab(TabSheet tabs) {
        Tab wanted = renderedTabs.get(selectedTabKey);
        if (wanted != null) {
            tabs.setSelectedTab(wanted);
        }
        tabs.addSelectedChangeListener(event -> selectedTabKey =
                event.getSelectedTab().getElement().getAttribute("data-key"));
    }

    private void loadSites() {
        try {
            ResponseEntity<PaginatedResponseDto<SiteDto>> response = sites.findAll(0, 1000);
            PaginatedResponseDto<SiteDto> result = response == null ? null : response.getBody();
            siteFilter.setItems(result == null || result.getContent() == null ? List.of() : result.getContent());
        } catch (RuntimeException exception) {
            log.warn("Failed to load sites for schedule filtering", exception);
        }
    }

    private void updatePagination() {
        previousPage.setEnabled(page > 0);
        nextPage.setEnabled(page + 1 < totalPages);
        pageLabel.setText((page + 1) + " / " + totalPages);
        previousPage.getParent().ifPresent(pagination -> pagination.setVisible(totalPages > 1));
    }

    private void renderScheduleList() {
        scheduleList.removeAll();
        if (scheduleItems.isEmpty()) {
            scheduleList.add(WorkforceListCard.state(VaadinIcon.CALENDAR,
                    I18n.t("workforce.common.empty.title"), I18n.t("workforce.common.empty.description"), false));
            return;
        }
        for (ScheduleDto schedule : scheduleItems) {
            String title = StringUtils.hasText(schedule.code()) ? schedule.code() : I18n.t("schedule.view.untitled");
            WorkforceListCard card = new WorkforceListCard(title)
                    .addDetail(VaadinIcon.MAP_MARKER, I18n.t("schedule.field.site"), schedule.siteName())
                    .addDetail(VaadinIcon.CALENDAR, I18n.t("schedule.field.period"),
                            schedule.startDate() + " – " + schedule.endDate());
            if (schedule.status() != null) {
                card.addTag(WorkforceEnumTag.of(schedule.status(), "schedule.status"));
            }
            if (StringUtils.hasText(schedule.planJobStatus())) {
                card.addTag(WorkforceListCard.badge(WorkforceEnumTag.jobStatus(schedule.planJobStatus()),
                        WorkforceListCard.Tone.INFO));
            }
            boolean selected = selectedSchedule != null
                    && Objects.equals(selectedSchedule.id(), schedule.id());
            if (selected) {
                card.addClassName("workforce-list-card--selected");
            }
            scheduleList.add(WorkforceListCard.selectButton(card, () -> showDetails(schedule), selected));
        }
    }

    private Div errorState(String key) {
        Div state = WorkforceListCard.state(VaadinIcon.WARNING, I18n.t(key),
                I18n.t("workforce.common.error.retry"), true);
        Button retry = new Button(I18n.t("workforce.common.retry"), VaadinIcon.REFRESH.create(),
                event -> refresh());
        retry.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
        state.add(retry);
        return state;
    }

    @Override
    protected void onAttach(AttachEvent event) {
        super.onAttach(event);
        registrations.add(event.getUI().addPollListener(poll -> refreshRunningJobs()));
        registrations.add(background.addCompletionListener(event.getUI(), completed -> {
            if (JOB_POLL_KEY.equals(completed.key())) {
                // the periodic status check rebuilds the screen only when it found something new
                refreshIfChanged();
            } else {
                refresh();
            }
        }));
        if (attachedBefore) {
            refresh();
        } else {
            attachedBefore = true;
            applyPolling(event.getUI());
        }
    }

    @Override
    protected void onDetach(com.vaadin.flow.component.DetachEvent event) {
        registrations.forEach(com.vaadin.flow.shared.Registration::remove);
        registrations.clear();
        background.viewPollInterval(event.getUI(), -1);
        super.onDetach(event);
    }

    private void applyPolling(com.vaadin.flow.component.UI ui) {
        background.viewPollInterval(ui, scheduleItems.stream()
                .anyMatch(value -> value.status() == ScheduleStatus.GENERATING) ? 5000 : -1);
    }

    private void refreshRunningJobs() {
        List<ScheduleDto> running = scheduleItems.stream()
                .filter(value -> value.status() == ScheduleStatus.GENERATING).toList();
        if (running.isEmpty() || System.currentTimeMillis() - lastJobRefresh < 5000) {
            return;
        }
        lastJobRefresh = System.currentTimeMillis();
        // Refreshing may import a finished result, which is slow: never on the request thread.
        background.submit(JOB_POLL_KEY, null, new String[0], () -> {
            java.util.Map<Long, RuntimeException> failures = new java.util.LinkedHashMap<>();
            running.forEach(value -> {
                try {
                    service.refreshJob(value.id());
                } catch (RuntimeException exception) {
                    log.warn("Failed to refresh the Workforce planning job of schedule {}", value.id(), exception);
                    failures.put(value.id(), exception);
                }
            });
            return failures;
        }, failures -> failures.forEach((id, failure) -> {
            // only a refusal explained by the service: a network hiccup is simply retried by the next poll
            if (eu.isygoit.ui.plan.workforce.views.common.ServiceErrors.detail(failure).isPresent()
                    && explainedImportFailures.add(id)) {
                ScheduleImportFailureDialog.explain(failure);
            }
        }), failure -> log.warn("Failed to refresh a running Workforce planning job; the next poll will retry",
                failure));
    }

    private ScheduleCreateDialog createDialog() {
        return new ScheduleCreateDialog(service, sites, ruleSets, productionModels, optimizationProfiles, this::refresh);
    }

    private void showDetails(ScheduleDto schedule) {
        selectedSchedule = schedule;
        renderScheduleList();
        detail.removeAll();
        renderedTabs.clear();
        boolean hasResult = hasResult(schedule);
        ScheduleMetricsDto metrics = hasMetrics(schedule) ? loadMetrics(schedule) : null;
        ProductionAnalyticsViews analytics = null;
        Component analyticsError = null;
        productionGlobalForSelectedSchedule = null;
        if (schedule.includeProduction()) {
            try {
                analytics = loadProductionAnalytics(schedule);
                productionGlobalForSelectedSchedule = analytics.global();
            } catch (RuntimeException exception) {
                log.error("Failed to load production analytics for schedule {}", schedule.id(), exception);
                analyticsError = ScheduleWidgets.callout(VaadinIcon.WARNING, "warning",
                        I18n.t("schedule.analytics.loadError"));
            }
        }
        Div hero = hero(schedule);
        hero.add(actionBar(schedule));
        detail.add(hero);
        if (analytics != null) {
            detail.add(analyticsFilters(analytics));
        } else if (analyticsError != null) {
            detail.add(analyticsError);
        }
        if (!hasResult && !schedule.includeProduction()) {
            detail.add(overview(schedule, metrics));
            return;
        }
        // The result is organised in tabs: overview (figures and findings), diagram, tables, assignments.
        TabSheet tabs = new TabSheet();
        tabs.addClassName("schedule-tabs");
        long blocking = schedule.findings().stream()
                .filter(value -> value.severity() == ScheduleFindingSeverity.BLOCKING).count();
        tabs.add(tab("schedule.tab.overview", blocking, true), overview(schedule, metrics));
        if (hasResult) {
            tabs.add(tab("schedule.tab.insights", 0, false), new ScheduleInsightsPanel(schedule, metrics));
        }
        if (schedule.includeProduction()) {
            tabs.add(tab("schedule.tab.production",
                            schedule.productionRuns().size() + schedule.productionOrderAllocations().size()
                                    + schedule.productionActuals().size(), false),
                    productionPanel(schedule, metrics));
        }
        if (!hasResult) {
            if (schedule.includeProduction() && analytics != null) {
                Tab ganttTab = tab("schedule.tab.gantt", 0, false);
                tabs.add(ganttTab, analyticsGanttPanel(schedule, analytics));
                tabs.add(tab("schedule.analytics.tab.capacity", 0, false), analytics.capacity());
                tabs.add(tab("schedule.analytics.tab.machines", 0, false),
                        analytics.machines());
                tabs.add(tab("schedule.analytics.tab.dependencies", analytics.dependencies().edges().size(), false),
                        dependencyGraph(schedule.id(), analytics, ganttTab, tabs));
                tabs.add(tab("schedule.analytics.tab.criticalPath", 0, false), criticalPathPanel(schedule.id()));
            }
            restoreTab(tabs);
            detail.add(tabs);
            return;
        }
        Tab ganttTab = tab("schedule.tab.gantt", 0, false);
        tabs.add(ganttTab, analytics == null ? ganttPanel(schedule) : analyticsGanttPanel(schedule, analytics));
        tabs.add(tab("schedule.tab.tables", 0, false), tablesPanel(schedule, analytics));
        if (schedule.includeProduction() && analytics != null) {
            tabs.add(tab("schedule.analytics.tab.capacity", 0, false), analytics.capacity());
            tabs.add(tab("schedule.analytics.tab.machines", 0, false),
                    analytics.machines());
            tabs.add(tab("schedule.analytics.tab.dependencies", analytics.dependencies().edges().size(), false),
                    dependencyGraph(schedule.id(), analytics, ganttTab, tabs));
            tabs.add(tab("schedule.analytics.tab.criticalPath", 0, false), criticalPathPanel(schedule.id()));
        }
        ScheduleStabilityReportDto stability = loadStability(schedule.id());
        if (stability.available()) {
            tabs.add(tab("schedule.tab.stability", stability.movedTasks(), false),
                    new ScheduleStabilityPanel(stability));
        }
        tabs.add(tab("schedule.tab.assignments", schedule.assignments().size(), false),
                ScheduleWidgets.panel(I18n.t("schedule.tab.assignments"), null, assignmentGrid(schedule)));
        restoreTab(tabs);
        detail.add(tabs);
    }

    private ProductionAnalyticsViews loadProductionAnalytics(ScheduleDto schedule) {
        ScheduleProductionGlobalDto global = requireBody(service.productionGlobal(schedule.id()),
                "Production global data is unavailable.");
        List<ScheduleProductionMachineSlotDto> machineSlots = requireBody(
                service.productionMachines(schedule.id()), "Production machine data is unavailable.");
        List<ScheduleMachineCapacityWeekDto> capacityWeeks = requireBody(
                service.productionMachineCapacityWeeks(schedule.id()), "Machine capacity data is unavailable.");
        List<ScheduleProductionEmployeeDto> productionEmployees = requireBody(
                service.productionEmployees(schedule.id()), "Production employee data is unavailable.");
        ScheduleDependencyGraphDto graph = requireBody(
                service.productionDependencyGraph(schedule.id()), "Production dependency graph is unavailable.");
        GanttPreferences preferences = loadGanttPreferences();
        ScheduleProductionFilterState filters = new ScheduleProductionFilterState(
                new ScheduleProductionFilterState.Filters(preferences.projectId(), preferences.lineId(),
                        preferences.machineId(), preferences.fromDate(), preferences.toDate()));
        ScheduleAnalyticsFilterBar filterBar = new ScheduleAnalyticsFilterBar(global, machineSlots, graph,
                preferences, filters, () -> {
                    ResponseEntity<UserPreferenceDto> response = service.myGanttPreferences();
                    return response == null || response.getBody() == null ? null : response.getBody().value();
                }, value -> service.saveMyGanttPreferences(new UserPreferenceDto(value)));
        return new ProductionAnalyticsViews(global, filters, filterBar,
                new ScheduleProductionGanttChart(global, schedule.id(), service, machineSlots,
                        schedule.startDate(), schedule.endDate(), filters),
                new ScheduleProductionMachineGrid(machineSlots, filters),
                new ScheduleMachineCapacityWeekGrid(capacityWeeks, loadBottlenecks(schedule.id()),
                        loadSkillCapacityWeeks(schedule.id())),
                new ScheduleProductionEmployeeGrid(productionEmployees, filters), graph);
    }

    private ScheduleStabilityReportDto loadStability(Long scheduleId) {
        try {
            return requireBody(service.stabilityReport(scheduleId), "Stability report is unavailable.");
        } catch (RuntimeException exception) {
            log.warn("Failed to load the reoptimization stability report", exception);
            return ScheduleStabilityReportDto.unavailable();
        }
    }

    private List<ScheduleSkillCapacityWeekDto> loadSkillCapacityWeeks(Long scheduleId) {
        try {
            return requireBody(service.productionSkillCapacityWeeks(scheduleId),
                    "Skill capacity data is unavailable.");
        } catch (RuntimeException exception) {
            log.warn("Failed to load the staff capacity by skill", exception);
            return List.of();
        }
    }

    private List<ScheduleBottleneckDto> loadBottlenecks(Long scheduleId) {
        try {
            return requireBody(service.productionBottlenecks(scheduleId), "Bottleneck data is unavailable.");
        } catch (RuntimeException exception) {
            log.warn("Failed to load the machine bottlenecks", exception);
            return List.of();
        }
    }

    private GanttPreferences loadGanttPreferences() {
        try {
            ResponseEntity<UserPreferenceDto> response = service.myGanttPreferences();
            return GanttPreferences.decode(response == null || response.getBody() == null
                    ? null : response.getBody().value());
        } catch (RuntimeException exception) {
            log.warn("Failed to load saved Workforce Gantt filters; using defaults", exception);
            return GanttPreferences.empty();
        }
    }

    private <T> T requireBody(ResponseEntity<T> response, String message) {
        if (response == null || !response.getStatusCode().is2xxSuccessful() || response.getBody() == null) {
            throw new IllegalStateException(message);
        }
        return response.getBody();
    }

    private Component analyticsGanttPanel(ScheduleDto schedule, ProductionAnalyticsViews analytics) {
        TabSheet subTabs = new TabSheet();
        subTabs.addClassName("schedule-production-tabs");
        subTabs.add(new Tab(I18n.t("schedule.analytics.globalGantt")), analytics.gantt());
        subTabs.add(new Tab(I18n.t("schedule.analytics.workforceGantt")), ganttPanel(schedule));
        subTabs.setSelectedIndex(ganttSubTab);
        subTabs.addSelectedChangeListener(event -> ganttSubTab = subTabs.getSelectedIndex());
        return subTabs;
    }

    /** The analysis filters, folded away until needed; the header tells how many are active. */
    private Component analyticsFilters(ProductionAnalyticsViews analytics) {
        Span count = new Span();
        count.addClassName("schedule-tab__count");
        Span title = new Span(VaadinIcon.FILTER.create(), new Span(I18n.t("schedule.analytics.filter.title")), count);
        title.addClassName("schedule-analytics-panel__title");
        Details panel = new Details(title, analytics.filterBar());
        panel.addClassName("schedule-analytics-panel");
        java.util.function.Consumer<ScheduleProductionFilterState.Filters> showCount = filters -> {
            long active = java.util.stream.Stream.of(filters.projectId(), filters.lineId(), filters.machineId(),
                    filters.fromDate(), filters.toDate()).filter(Objects::nonNull).count();
            count.setText(String.valueOf(active));
            count.setVisible(active > 0);
        };
        showCount.accept(analytics.filters().get());
        analytics.filters().addListener(showCount);
        panel.setOpened(analyticsFiltersOpened);
        panel.addOpenedChangeListener(event -> analyticsFiltersOpened = event.isOpened());
        return panel;
    }

    private Component criticalPathPanel(Long scheduleId) {
        try {
            return new ScheduleCriticalPathPanel(requireBody(service.productionCriticalPaths(scheduleId, null),
                    "Critical path data is unavailable."));
        } catch (RuntimeException exception) {
            log.warn("Failed to load the critical path", exception);
            return new Span(I18n.t("schedule.analytics.criticalPath.error"));
        }
    }

    private Component dependencyGraph(Long scheduleId, ProductionAnalyticsViews analytics, Tab ganttTab, TabSheet tabs) {
        return new ScheduleDependencyGraphView(analytics.dependencies(), analytics.filters(), lineId -> {
            ScheduleDependencyGraphDto.Node node = analytics.dependencies().nodes().stream()
                    .filter(value -> Objects.equals(lineId, value.lineId())).findFirst().orElse(null);
            ScheduleProductionFilterState.Filters current = analytics.filters().get();
            analytics.filters().set(new ScheduleProductionFilterState.Filters(
                    node == null ? current.projectId() : node.projectId(), lineId, null,
                    current.fromDate(), current.toDate()));
            analytics.gantt().focusLine(lineId);
            tabs.setSelectedTab(ganttTab);
        }, (edge, satisfied) -> updateDependencyCondition(scheduleId, edge, satisfied));
    }

    private void updateDependencyCondition(Long scheduleId, ScheduleDependencyGraphDto.Edge edge,
                                           boolean satisfied) {
        try {
            ResponseEntity<Void> response = productionLineDependencies.updateConditionalDependency(
                    edge.downstreamLineId(), edge.upstreamLineId(), satisfied);
            if (response == null || !response.getStatusCode().is2xxSuccessful()) {
                throw new IllegalStateException("Conditional dependency update was not successful");
            }
            AppNotifications.success(I18n.t("schedule.analytics.dependencies.condition.updated"));
            refresh();
        } catch (RuntimeException exception) {
            log.error("Failed to update conditional dependency for schedule {}", scheduleId, exception);
            AppNotifications.error(I18n.t("schedule.analytics.dependencies.condition.error",
                    eu.isygoit.ui.plan.workforce.views.common.ServiceErrors.message(exception)));
        }
    }

    /** A tab label with an optional counter (red when it counts something to act on). */
    private Tab tab(String labelKey, long count, boolean alert) {
        Tab tab = new Tab(new Span(I18n.t(labelKey)));
        tab.getElement().setAttribute("data-key", labelKey);
        renderedTabs.put(labelKey, tab);
        if (count > 0) {
            Span badge = new Span(String.valueOf(count));
            badge.addClassName("schedule-tab__count");
            if (alert) {
                badge.addClassName("schedule-tab__count--alert");
            }
            tab.add(badge);
        }
        return tab;
    }

    /** Identity of the schedule: code, status, site, period, rule set, engine and lifecycle position. */
    private Div hero(ScheduleDto schedule) {
        String title = StringUtils.hasText(schedule.code()) ? schedule.code() : I18n.t("schedule.view.untitled");
        H2 heading = new H2(title);
        heading.addClassName("schedule-hero__title");
        Div top = ScheduleWidgets.box("schedule-hero__top");
        top.add(heading, ScheduleWidgets.statusPill(schedule.status()));
        Div meta = ScheduleWidgets.box("schedule-hero__meta");
        meta.add(ScheduleWidgets.metaItem(VaadinIcon.MAP_MARKER, Objects.toString(schedule.siteName(), "—")),
                ScheduleWidgets.metaItem(VaadinIcon.CALENDAR, schedule.startDate() + " – " + schedule.endDate()),
                ScheduleWidgets.metaItem(VaadinIcon.SLIDERS, Objects.toString(schedule.ruleSetName(), "—")),
                ScheduleWidgets.metaItem(VaadinIcon.SLIDERS,
                        I18n.t("schedule.options.strategy") + ": "
                                + Objects.toString(schedule.optimizationProfileName(), "—")),
                ScheduleWidgets.metaItem(VaadinIcon.COG, Objects.toString(schedule.engine(), "—")));
        if (StringUtils.hasText(schedule.planJobStatus())) {
            meta.add(ScheduleWidgets.metaItem(VaadinIcon.CLOUD,
                    WorkforceEnumTag.jobStatus(schedule.planJobStatus())));
        }
        jobTiming(schedule).ifPresent(meta::add);
        if (schedule.rollingWindowIndex() != null && schedule.rollingWindowCount() != null
                && schedule.rollingWindowCount() > 1) {
            meta.add(ScheduleWidgets.metaItem(VaadinIcon.CALENDAR,
                    I18n.t("schedule.rolling.progress", String.valueOf(schedule.rollingWindowIndex()),
                            String.valueOf(schedule.rollingWindowCount()))));
        }
        Div hero = ScheduleWidgets.box("schedule-hero");
        hero.add(top, meta, ScheduleWidgets.stepper(schedule.status()));
        return hero;
    }

    /**
     * Calculation timing of the current Plan Core job: a live elapsed counter (ticking in the browser, no server
     * round trip) while it runs, then the finish time and total duration once it has ended.
     */
    private java.util.Optional<Component> jobTiming(ScheduleDto schedule) {
        java.time.Instant submitted = schedule.planJobSubmittedAt();
        if (submitted == null || schedule.planJobId() == null) {
            return java.util.Optional.empty();
        }
        java.time.Instant completed = schedule.planJobCompletedAt();
        if (completed != null) {
            java.time.ZoneId zone = StringUtils.hasText(schedule.siteTimezone())
                    ? java.time.ZoneId.of(schedule.siteTimezone()) : java.time.ZoneId.systemDefault();
            String finishedAt = java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
                    .withZone(zone).format(completed);
            long seconds = Math.max(0, java.time.Duration.between(submitted, completed).getSeconds());
            return java.util.Optional.of(ScheduleWidgets.metaItem(VaadinIcon.TIMER,
                    I18n.t("schedule.job.finished", finishedAt, formatElapsed(seconds))));
        }
        if (schedule.status() != ScheduleStatus.GENERATING) {
            return java.util.Optional.empty();
        }
        String template = I18n.t("schedule.job.running", "{0}"
                + (schedule.maxTimeSeconds() == null ? "" : " / " + formatElapsed(schedule.maxTimeSeconds())));
        Span item = ScheduleWidgets.metaItem(VaadinIcon.TIMER, "");
        Component label = item.getChildren().reduce((first, second) -> second).orElse(item);
        label.getElement().executeJs("""
                const el = this; const tpl = $0; const start = $1;
                const pad = n => String(n).padStart(2, '0');
                const tick = () => {
                  if (!el.isConnected) { clearInterval(el.__jobTimer); return; }
                  const s = Math.max(0, Math.floor((Date.now() - start) / 1000));
                  const h = Math.floor(s / 3600);
                  el.textContent = tpl.replace('{0}', (h > 0 ? h + ':' : '') + pad(Math.floor(s % 3600 / 60)) + ':' + pad(s % 60));
                };
                clearInterval(el.__jobTimer); tick(); el.__jobTimer = setInterval(tick, 1000);
                """, template, (double) submitted.toEpochMilli());
        return java.util.Optional.of(item);
    }

    private static String formatElapsed(long totalSeconds) {
        long hours = totalSeconds / 3600;
        long minutes = totalSeconds % 3600 / 60;
        long seconds = totalSeconds % 60;
        return hours > 0 ? String.format("%d:%02d:%02d", hours, minutes, seconds)
                : String.format("%02d:%02d", minutes, seconds);
    }

    private Button actionButton(String key, VaadinIcon icon, Runnable run) {
        return new Button(I18n.t(key), icon.create(), event -> run.run());
    }

    /**
     * One primary action (the natural next step), a few secondary ones, and the rest in a "more" menu, so the
     * screen never shows more than a handful of buttons at once.
     */
    private Component actionBar(ScheduleDto schedule) {
        Long id = schedule.id();
        boolean hasResult = !schedule.assignments().isEmpty();
        boolean jobDone = schedule.planJobId() != null && "SUCCEEDED".equals(schedule.planJobStatus());
        Button primary = null;
        List<Button> secondary = new ArrayList<>();
        switch (schedule.status()) {
            case DRAFT -> {
                primary = actionButton("schedule.action.generate", VaadinIcon.PLAY,
                        () -> performWithProgress(id, "generate", 5, () -> service.generate(id)));
                secondary.add(actionButton("schedule.action.preflight", VaadinIcon.CLIPBOARD_CHECK,
                        () -> performWithProgress(id, "preflight", 3, () -> service.preflight(id))));
                secondary.add(actionButton("schedule.action.options", VaadinIcon.SLIDERS,
                        () -> optionsDialog(schedule).open()));
            }
            case GENERATING -> {
                primary = actionButton("schedule.action.refreshJob", VaadinIcon.REFRESH,
                        () -> performWithProgress(id, "import", 0, () -> service.refreshJob(id)));
                Button stop = actionButton("schedule.action.stop", VaadinIcon.STOP,
                        () -> perform(() -> service.stop(id)));
                stop.addClassName("schedule-actions__stop");
                secondary.add(stop);
                if ("CREATED".equals(schedule.planJobStatus()) || "ACCEPTED".equals(schedule.planJobStatus())) {
                    secondary.add(actionButton("schedule.action.cancel", VaadinIcon.CLOSE,
                            () -> perform(() -> service.cancel(id))));
                }
            }
            case GENERATED -> {
                if (jobDone && !hasResult) {
                    // A finished Plan Core job must be imported before there is anything to validate.
                    primary = actionButton("schedule.action.import", VaadinIcon.DOWNLOAD,
                            () -> performWithProgress(id, "import", 4, () -> service.importResult(id)));
                } else {
                    primary = actionButton("schedule.action.validate", VaadinIcon.CHECK,
                            () -> perform(() -> service.validate(id)));
                    if (!hasResult) {
                        primary.setEnabled(false);
                        primary.setTooltipText(I18n.t("schedule.action.validate.importFirst"));
                    }
                }
                if (jobDone && hasResult) {
                    secondary.add(actionButton("schedule.action.import", VaadinIcon.DOWNLOAD,
                            () -> performWithProgress(id, "import", 4, () -> service.importResult(id))));
                }
                secondary.add(actionButton("schedule.action.reoptimize", VaadinIcon.REFRESH,
                        () -> reoptimizationDialog(schedule).open()));
                secondary.add(actionButton("schedule.action.scenario", VaadinIcon.COPY,
                        () -> scenarioDialog(schedule).open()));
            }
            case VALIDATED -> {
                primary = actionButton("schedule.action.publish", VaadinIcon.PAPERPLANE,
                        () -> publicationDialog(schedule).open());
                secondary.add(actionButton("schedule.action.reoptimize", VaadinIcon.REFRESH,
                        () -> reoptimizationDialog(schedule).open()));
                secondary.add(actionButton("schedule.action.scenario", VaadinIcon.COPY,
                        () -> scenarioDialog(schedule).open()));
            }
            case PUBLISHED -> {
                primary = actionButton("schedule.action.publicationHistory", VaadinIcon.CLOCK,
                        () -> publicationHistoryDialog(schedule).open());
                secondary.add(actionButton("schedule.action.scenario", VaadinIcon.COPY,
                        () -> scenarioDialog(schedule).open()));
                secondary.add(actionButton("schedule.action.reopen", VaadinIcon.EDIT,
                        () -> perform(() -> service.reopenForRevision(id))));
            }
        }
        Div bar = ScheduleWidgets.box("schedule-actions");
        if (primary != null) {
            primary.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
            primary.addClassName("schedule-actions__primary");
            bar.add(primary);
        }
        Div group = ScheduleWidgets.box("schedule-actions__group");
        for (Button button : secondary) {
            if (button.hasClassName("schedule-actions__stop")) {
                group.add(ScheduleWidgets.generatingLed());
            }
            group.add(button);
        }
        if (!secondary.isEmpty()) {
            bar.add(group);
        }
        bar.add(ScheduleWidgets.box("schedule-actions__spacer"));
        if (hasResult) {
            Anchor export = exportCsvLink(schedule);
            export.addClassName("schedule-actions__export");
            bar.add(export);
        }
        bar.add(moreMenu(schedule, hasResult));
        // No second action on a schedule while one is already running for it.
        bar.setEnabled(!background.isRunning(busyKey(id)));
        return bar;
    }

    /** Rarely used actions: report, audit, explanation, scenario comparison and the destructive reset. */
    private MenuBar moreMenu(ScheduleDto schedule, boolean hasResult) {
        MenuBar menu = new MenuBar();
        menu.addThemeVariants(MenuBarVariant.LUMO_TERTIARY);
        MenuItem root = menu.addItem(VaadinIcon.ELLIPSIS_DOTS_V.create());
        root.getElement().setAttribute("aria-label", I18n.t("schedule.action.more"));
        root.getElement().setAttribute("title", I18n.t("schedule.action.more"));
        root.getSubMenu().addItem(I18n.t("schedule.action.report"), event -> reportDialog(schedule).open());
        root.getSubMenu().addItem(I18n.t("schedule.history.title"), event -> openCalculationHistory(schedule));
        if (hasResult) {
            root.getSubMenu().addItem(I18n.t("schedule.action.audit"),
                    event -> assignmentAuditDialog(schedule).open());
        }
        if (schedule.planJobId() != null && Set.of("INFEASIBLE", "FAILED", "UNKNOWN")
                .contains(Objects.toString(schedule.planJobStatus(), "").toUpperCase(Locale.ROOT))) {
            root.getSubMenu().addItem(I18n.t("schedule.action.explain"),
                    event -> explanationDialog(schedule).open());
        }
        if (schedule.planJobId() != null && schedule.scenarioJobIds() != null
                && schedule.scenarioJobIds().stream()
                .anyMatch(jobId -> !Objects.equals(jobId, schedule.planJobId()))) {
            root.getSubMenu().addItem(I18n.t("schedule.action.compareScenario"),
                    event -> compareScenariosDialog(schedule).open());
        }
        if (schedule.status() == ScheduleStatus.GENERATED || schedule.status() == ScheduleStatus.VALIDATED) {
            // After a modification the published versions stay available, read only.
            root.getSubMenu().addItem(I18n.t("schedule.action.publicationHistory"),
                    event -> publicationHistoryDialog(schedule).open());
        }
        if (schedule.status() == ScheduleStatus.PUBLISHED) {
            MenuItem archive = root.getSubMenu().addItem(I18n.t("schedule.action.archive"),
                    event -> confirmArchive(schedule));
            archive.addClassName("schedule-menu__danger");
        }
        if (schedule.status() == ScheduleStatus.GENERATED || schedule.status() == ScheduleStatus.VALIDATED) {
            MenuItem reset = root.getSubMenu().addItem(I18n.t("schedule.action.resetToDraft"),
                    event -> confirmResetToDraft(schedule));
            reset.addClassName("schedule-menu__danger");
        }
        return menu;
    }

    private void openCalculationHistory(ScheduleDto schedule) {
        try {
            new ScheduleCalculationHistoryDialog(requireBody(service.calculations(schedule.id()),
                    "Calculation history is unavailable."),
                    jobId -> performWithProgress(schedule.id(), "import", 4,
                            () -> service.importCalculation(schedule.id(), jobId))).open();
        } catch (RuntimeException exception) {
            log.error("Failed to load the calculation history of schedule {}", schedule.id(), exception);
            AppNotifications.error(I18n.t("schedule.action.failed"));
        }
    }

    /** Next-step guidance, the key figures and the findings. */
    private Component overview(ScheduleDto schedule, ScheduleMetricsDto metrics) {
        Div overview = ScheduleWidgets.box("schedule-main");
        overview.add(nextStepHint(schedule));
        if (schedule.status() == ScheduleStatus.GENERATED || schedule.status() == ScheduleStatus.VALIDATED
                || schedule.status() == ScheduleStatus.PUBLISHED) {
            Component kpis = kpiPanel(metrics);
            if (kpis != null) {
                overview.add(kpis);
            }
        }
        if (!schedule.findings().isEmpty()) {
            overview.add(findingsPanel(schedule));
        }
        return overview;
    }

    private Component nextStepHint(ScheduleDto schedule) {
        boolean hasResult = hasResult(schedule);
        return switch (schedule.status()) {
            case DRAFT -> ScheduleWidgets.callout(VaadinIcon.INFO_CIRCLE_O, "info", I18n.t("schedule.hint.draft"));
            case GENERATING -> ScheduleWidgets.callout(VaadinIcon.HOURGLASS, "info",
                    I18n.t("schedule.hint.generating"));
            case GENERATED -> hasResult
                    ? ScheduleWidgets.callout(VaadinIcon.INFO_CIRCLE_O, "info", I18n.t("schedule.hint.validate"))
                    : ScheduleWidgets.callout(VaadinIcon.DOWNLOAD, "warning", I18n.t("schedule.hint.import"));
            case VALIDATED -> ScheduleWidgets.callout(VaadinIcon.CHECK_CIRCLE_O, "ok",
                    I18n.t("schedule.hint.publish"));
            case PUBLISHED -> ScheduleWidgets.callout(VaadinIcon.CHECK_CIRCLE_O, "ok",
                    I18n.t("schedule.hint.published"));
        };
    }

    /** Whether the schedule has imported assignments or production results. */
    private boolean hasResult(ScheduleDto schedule) {
        return !schedule.assignments().isEmpty() || !schedule.productionRuns().isEmpty()
                || !schedule.productionOrderAllocations().isEmpty();
    }

    private boolean hasMetrics(ScheduleDto schedule) {
        return schedule.status() == ScheduleStatus.GENERATED || schedule.status() == ScheduleStatus.VALIDATED
                || schedule.status() == ScheduleStatus.PUBLISHED;
    }

    private ScheduleMetricsDto loadMetrics(ScheduleDto schedule) {
        try {
            ResponseEntity<ScheduleMetricsDto> response = service.metrics(schedule.id());
            if (response == null || response.getBody() == null) {
                throw new IllegalStateException("No schedule metrics were returned.");
            }
            return response.getBody();
        } catch (RuntimeException exception) {
            log.error("Failed to calculate metrics for Workforce schedule {}", schedule.id(), exception);
            AppNotifications.error(I18n.t("schedule.metrics.error"));
            return null;
        }
    }

    /** The key figures of the schedule as tiles (null when they cannot be computed). */
    private Component kpiPanel(ScheduleMetricsDto metrics) {
        if (metrics == null) {
            return null;
        }
        Div tiles = ScheduleWidgets.box("schedule-kpis");
        // Without any coverage need there is nothing to cover: a 0 % tile would read as a failure.
        if (metrics.requiredCoverageSlots() > 0) {
            tiles.add(ScheduleWidgets.kpi(I18n.t("schedule.kpi.coverage"),
                    String.format(Locale.ROOT, "%.1f %%", metrics.coveragePercent()),
                    ScheduleWidgets.coverageTone(metrics.coveragePercent())));
        }
        if (metrics.requiredMachineOperatorSlots() > 0) {
            tiles.add(ScheduleWidgets.kpi(I18n.t("schedule.kpi.machineCoverage"),
                    String.format(Locale.ROOT, "%.1f %%", metrics.machineCoveragePercent()),
                    ScheduleWidgets.coverageTone(metrics.machineCoveragePercent())));
            tiles.add(ScheduleWidgets.kpi(I18n.t("schedule.kpi.machineSlots"),
                    metrics.filledMachineOperatorSlots() + " / " + metrics.requiredMachineOperatorSlots(),
                    ScheduleWidgets.Tone.INFO));
        }
        tiles.add(ScheduleWidgets.kpi(I18n.t("schedule.kpi.plannedHours"),
                String.format(Locale.ROOT, "%.1f h", metrics.plannedHours()), ScheduleWidgets.Tone.NEUTRAL));
        tiles.add(ScheduleWidgets.kpi(I18n.t("schedule.kpi.overtime"),
                String.format(Locale.ROOT, "%.1f h", metrics.contractOvertimeHours()),
                metrics.contractOvertimeHours() > 0 ? ScheduleWidgets.Tone.WARN : ScheduleWidgets.Tone.GOOD));
        tiles.add(ScheduleWidgets.kpi(I18n.t("schedule.kpi.employees"),
                String.valueOf(metrics.employeeCount()), ScheduleWidgets.Tone.NEUTRAL));
        tiles.add(ScheduleWidgets.kpi(I18n.t("schedule.kpi.nightShifts"),
                String.valueOf(metrics.nightShifts()), ScheduleWidgets.Tone.NEUTRAL));
        tiles.add(ScheduleWidgets.kpi(I18n.t("schedule.kpi.weekendShifts"),
                String.valueOf(metrics.weekendShifts()), ScheduleWidgets.Tone.NEUTRAL));
        tiles.add(ScheduleWidgets.kpi(I18n.t("schedule.kpi.cost"),
                String.format(Locale.ROOT, "%.0f", metrics.estimatedCost()), ScheduleWidgets.Tone.NEUTRAL));
        return ScheduleWidgets.panel(I18n.t("schedule.panel.kpis"), null, tiles);
    }

    /** The findings of the preflight check or the validation, blocking ones first. */
    private Component findingsPanel(ScheduleDto schedule) {
        Grid<ScheduleFindingDto> findingGrid = new Grid<>(ScheduleFindingDto.class, false);
        findingGrid.addClassName("schedule-grid");
        findingGrid.addThemeVariants(com.vaadin.flow.component.grid.GridVariant.LUMO_WRAP_CELL_CONTENT);
        findingGrid.addComponentColumn(value -> {
                    Span badge = new Span(I18n.t("schedule.finding.severity."
                            + value.severity().name().toLowerCase(Locale.ROOT)));
                    badge.getElement().getThemeList().add(value.severity() == ScheduleFindingSeverity.BLOCKING
                            ? "badge error" : "badge warning");
                    return badge;
                })
                .setHeader(I18n.t("schedule.finding.severity")).setAutoWidth(true).setFlexGrow(0)
                .setComparator(value -> value.severity());
        findingGrid.addColumn(ScheduleFindingDto::code).setHeader(I18n.t("schedule.finding.code"))
                .setAutoWidth(true).setFlexGrow(0).setResizable(true);
        // The message may be cut by the column width: the full text is always available as a tooltip.
        findingGrid.addColumn(value -> explanationText(value.message()))
                .setHeader(I18n.t("schedule.finding.message"))
                .setTooltipGenerator(value -> explanationText(value.message())).setFlexGrow(4).setResizable(true);
        findingGrid.addColumn(FindingCorrections::of)
                .setHeader(I18n.t("schedule.finding.correction"))
                .setTooltipGenerator(FindingCorrections::of).setFlexGrow(4).setResizable(true);
        findingGrid.addColumn(value -> findingObjectTypeLabel(value.objectType()))
                .setHeader(I18n.t("schedule.finding.objectType"))
                .setTooltipGenerator(value -> findingObjectTypeLabel(value.objectType()))
                .setAutoWidth(true).setFlexGrow(0).setResizable(true);
        findingGrid.addColumn(value -> Objects.toString(value.objectLabel(), value.objectId()))
                .setHeader(I18n.t("schedule.finding.objectId"))
                .setTooltipGenerator(value -> Objects.toString(value.objectLabel(), value.objectId()))
                .setFlexGrow(2).setResizable(true);
        SchedulePaging.paginate(findingGrid, schedule.findings().stream()
                .sorted(Comparator.comparing(ScheduleFindingDto::severity)
                        .thenComparing(ScheduleFindingDto::code, Comparator.nullsLast(String::compareTo)))
                .toList());
        long blockingCount = schedule.findings().stream()
                .filter(value -> value.severity() == ScheduleFindingSeverity.BLOCKING).count();
        Div summary = blockingCount > 0
                ? ScheduleWidgets.callout(VaadinIcon.WARNING, "blocking",
                I18n.t("schedule.finding.summary", String.valueOf(blockingCount)))
                : ScheduleWidgets.callout(VaadinIcon.INFO_CIRCLE_O, "warning",
                I18n.t("schedule.finding.summary.noBlocking"));
        return ScheduleWidgets.panel(I18n.t("schedule.section.findings"), null, summary, findingGrid);
    }

    private Component ganttPanel(ScheduleDto schedule) {
        return ScheduleWidgets.panel(I18n.t("schedule.section.gantt"), null, new ScheduleGanttChart(schedule,
                () -> {
                    ResponseEntity<UserPreferenceDto> response = service.myGanttPreferences();
                    return response == null || response.getBody() == null ? null : response.getBody().value();
                },
                value -> service.saveMyGanttPreferences(new UserPreferenceDto(value))));
    }

    private Component productionPanel(ScheduleDto schedule, ScheduleMetricsDto metrics) {
        Div production = ScheduleWidgets.box("schedule-production");
        if (metrics != null) {
            long lateOrders = metrics.productionOrders().stream()
                    .filter(ScheduleProductionOrderMetricDto::late).count();
            long onTimeOrders = metrics.productionOrders().size() - lateOrders;
            long overproducingLines = metrics.productionLines().stream()
                    .filter(value -> Objects.requireNonNullElse(value.overproductionQuantity(), 0L) > 0).count();
            production.add(ScheduleWidgets.callout(VaadinIcon.INFO_CIRCLE_O, "info",
                    I18n.t("schedule.production.outcomeSummary", String.valueOf(onTimeOrders),
                            String.valueOf(lateOrders), String.valueOf(overproducingLines))));
        }
        TabSheet subTabs = new TabSheet();
        subTabs.addClassName("schedule-production-tabs");
        subTabs.add(new Tab(I18n.t("schedule.production.tab.lines")),
                productionLinesPanel(schedule, metrics));
        subTabs.add(new Tab(I18n.t("schedule.production.tab.orders")), productionOrdersPanel(schedule));
        subTabs.add(new Tab(I18n.t("schedule.production.tab.stocks")), productionStocksPanel(schedule));
        subTabs.setSelectedIndex(productionSubTab);
        subTabs.addSelectedChangeListener(event -> productionSubTab = subTabs.getSelectedIndex());
        production.add(subTabs);
        return production;
    }

    private Component productionStocksPanel(ScheduleDto schedule) {
        Div content = ScheduleWidgets.box("schedule-stock-panel");
        try {
            List<ScheduleProductionStockSeriesDto> stocks = requireBody(service.productionStocks(schedule.id()),
                    "Production stock metrics are unavailable.");
            content.add(new ScheduleProductionStockChart(stocks));
        } catch (RuntimeException exception) {
            log.warn("Failed to load production stock metrics for schedule {}", schedule.id(), exception);
            content.add(ScheduleWidgets.callout(VaadinIcon.WARNING, "warning",
                    I18n.t("schedule.production.stocks.loadError")));
        }
        content.add(new ScheduleMaterialReservationEditor(schedule, service, productionModels));
        return ScheduleWidgets.panel(I18n.t("schedule.production.tab.stocks"), null, content);
    }

    private Component productionLinesPanel(ScheduleDto schedule, ScheduleMetricsDto metrics) {
        Div lines = ScheduleWidgets.box("schedule-main");
        if (metrics == null || metrics.productionLines().isEmpty()) {
            lines.add(ScheduleWidgets.callout(VaadinIcon.INFO_CIRCLE_O, "info",
                    I18n.t("schedule.production.lines.empty")));
        } else {
            lines.add(productionLineMetricsGrid(metrics.productionLines()));
        }
        lines.add(productionRunsPanel(schedule));
        lines.add(productionActualsPanel(schedule));
        return lines;
    }

    private Component productionActualsPanel(ScheduleDto schedule) {
        List<ScheduleProductionActualDto> actuals = productionActuals(schedule);
        if (actuals.isEmpty()) {
            return ScheduleWidgets.panel(I18n.t("schedule.production.actuals.title"), null,
                    ScheduleWidgets.callout(VaadinIcon.INFO_CIRCLE_O, "info",
                            I18n.t("schedule.production.actuals.empty")));
        }
        Grid<ScheduleProductionActualDto> grid = new Grid<>(ScheduleProductionActualDto.class, false);
        grid.addClassName("schedule-grid");
        grid.addColumn(value -> value.workDate() == null ? "—" : value.workDate().toString())
                .setHeader(I18n.t("schedule.production.actuals.date")).setAutoWidth(true);
        grid.addColumn(value -> productionLineLabel(value.lineName(), null, value.lineId()))
                .setHeader(I18n.t("schedule.production.line")).setAutoWidth(true).setFlexGrow(2);
        grid.addColumn(value -> StringUtils.hasText(value.shiftName()) ? value.shiftName()
                        : Objects.toString(value.shiftTemplateId(), "—"))
                .setHeader(I18n.t("schedule.production.shift")).setAutoWidth(true);
        grid.addColumn(value -> Objects.toString(value.producedQuantity(), "—"))
                .setHeader(I18n.t("schedule.production.actuals.produced")).setAutoWidth(true);
        grid.addColumn(value -> Objects.toString(value.scrapQuantity(), "—"))
                .setHeader(I18n.t("schedule.production.actuals.scrap")).setAutoWidth(true);
        SchedulePaging.paginate(grid, actuals);
        return ScheduleWidgets.panel(I18n.t("schedule.production.actuals.title"), null, grid);
    }

    private List<ScheduleProductionActualDto> productionActuals(ScheduleDto schedule) {
        try {
            ResponseEntity<ProductionModelDto> response = productionModels.getModel(schedule.siteId());
            if (response == null || !response.getStatusCode().is2xxSuccessful() || response.getBody() == null) {
                throw new IllegalStateException("APS returned no production model.");
            }
            List<ProductionActualDto> recordedActuals = response.getBody().getActuals();
            if (recordedActuals == null) {
                return List.of();
            }
            return recordedActuals.stream()
                    .filter(actual -> actual.getWorkDate() != null
                            && !actual.getWorkDate().isBefore(schedule.startDate())
                            && !actual.getWorkDate().isAfter(schedule.endDate()))
                    .sorted(Comparator.comparing(ProductionActualDto::getWorkDate).reversed())
                    .limit(20)
                    .map(actual -> new ScheduleProductionActualDto(actual.getId(), actual.getLineId(),
                            actual.getLineName(), actual.getWorkDate(), actual.getShiftTemplateId(),
                            actual.getShiftName(), actual.getProducedQuantity(), actual.getScrapQuantity()))
                    .toList();
        } catch (RuntimeException exception) {
            log.warn("Failed to load live production actuals for schedule {}; using its imported snapshot",
                    schedule.id(), exception);
            return schedule.productionActuals().stream()
                    .sorted(Comparator.comparing(ScheduleProductionActualDto::workDate).reversed())
                    .limit(20).toList();
        }
    }

    private Component productionLineMetricsGrid(List<ScheduleProductionLineMetricDto> metrics) {
        Grid<ScheduleProductionLineMetricDto> grid = new Grid<>(ScheduleProductionLineMetricDto.class, false);
        grid.addClassName("schedule-grid");
        grid.addColumn(value -> productionLineLabel(value.lineName(), value.lineCode(), value.lineId()))
                .setHeader(I18n.t("schedule.production.line")).setAutoWidth(true).setFlexGrow(2);
        grid.addColumn(value -> formatProductionQuantity(value.targetQuantity(), value.unit()))
                .setHeader(I18n.t("schedule.production.target")).setAutoWidth(true).setFlexGrow(1);
        grid.addColumn(value -> formatProductionQuantity(value.plannedQuantity(), value.unit()))
                .setHeader(I18n.t("schedule.production.planned")).setAutoWidth(true).setFlexGrow(1);
        grid.addComponentColumn(this::productionVariance)
                .setHeader(I18n.t("schedule.production.variance")).setAutoWidth(true).setFlexGrow(2);
        SchedulePaging.paginate(grid, metrics);
        return ScheduleWidgets.panel(I18n.t("schedule.production.lineObjectives"), null, grid);
    }

    private Component productionVariance(ScheduleProductionLineMetricDto metric) {
        long target = Objects.requireNonNullElse(metric.targetQuantity(), 0L);
        long planned = Objects.requireNonNullElse(metric.plannedQuantity(), 0L);
        long difference = planned - target;
        Span delta = new Span((difference > 0 ? "+" : "") + difference);
        delta.getElement().getThemeList().add("badge "
                + (difference > 0 ? "warning" : difference < 0 ? "error" : "success"));
        ProgressBar progress = new ProgressBar();
        progress.setValue(target <= 0 ? (planned > 0 ? 1 : 0) : Math.min(1, planned / (double) target));
        progress.setWidth("9rem");
        HorizontalLayout result = new HorizontalLayout(delta, progress);
        result.setAlignItems(HorizontalLayout.Alignment.CENTER);
        result.setPadding(false);
        result.setSpacing(true);
        return result;
    }

    private String formatProductionQuantity(Long quantity, String unit) {
        if (quantity == null) {
            return "—";
        }
        return quantity + (StringUtils.hasText(unit) ? " " + unit : "");
    }

    private Component productionRunsPanel(ScheduleDto schedule) {
        List<ProductionRow> rows = new ArrayList<>();
        Map<Long, List<ScheduleLineRunDto>> runsByLine = schedule.productionRuns().stream()
                .collect(Collectors.groupingBy(ScheduleLineRunDto::lineId, TreeMap::new, Collectors.toList()));
        Map<ProductionSlotKey, ScheduleLineRunDto> runsBySlot = new HashMap<>();
        schedule.productionRuns().forEach(run -> runsBySlot.putIfAbsent(
                new ProductionSlotKey(run.lineId(), run.workDate(), run.shiftTemplateId()), run));
        runsByLine.forEach((lineId, lineRuns) -> {
            ScheduleLineRunDto firstRun = lineRuns.get(0);
            List<ProductionShift> lineShifts = lineRuns.stream()
                    .map(run -> new ProductionShift(run.shiftTemplateId(), run.shiftName()))
                    .distinct().sorted(Comparator.comparing(ProductionShift::name,
                            Comparator.nullsLast(String::compareTo))).toList();
            for (LocalDate day = schedule.startDate(); !day.isAfter(schedule.endDate()); day = day.plusDays(1)) {
                for (ProductionShift shift : lineShifts) {
                    ScheduleLineRunDto run = runsBySlot.get(new ProductionSlotKey(lineId, day, shift.id()));
                    rows.add(new ProductionRow(
                            productionLineLabel(firstRun.lineName(), firstRun.lineCode(), lineId), day,
                            shift.name(), run == null ? "schedule.production.status.inactive"
                            : "schedule.production.status.active",
                            run == null ? null : run.guaranteedQuantity(), null));
                }
            }
        });
        schedule.findings().stream()
                .filter(value -> "ProductionLine".equals(value.objectType()))
                .filter(value -> value.code() != null)
                .filter(value -> Set.of("LINE_WITHOUT_MACHINE_NEED", "MACHINE_WITHOUT_OPERATOR_PROFILE",
                        "ALTERNATIVE_MACHINES_PROFILE_MISMATCH", "DEPENDENCY_ON_INACTIVE_LINE",
                        "QUANTITY_DEPENDENCY_MATERIAL_MISSING", "LINE_SHIFT_NOT_OPERABLE",
                        "LINE_NO_QUALIFIED_OPERATOR", "LINE_NO_QUALIFIED_SUPERVISOR").contains(value.code()))
                .forEach(value -> rows.add(new ProductionRow(
                        Objects.toString(value.objectLabel(), value.objectId()), null, null,
                        "schedule.production.status.blocked", null, value.message())));
        if (rows.isEmpty()) {
            return ScheduleWidgets.panel(I18n.t("schedule.production.runDetails"), null,
                    ScheduleWidgets.callout(VaadinIcon.INFO_CIRCLE_O, "info",
                            I18n.t("schedule.production.empty")));
        }
        Grid<ProductionRow> grid = new Grid<>(ProductionRow.class, false);
        grid.addClassName("schedule-grid");
        grid.addColumn(ProductionRow::line).setHeader(I18n.t("schedule.production.line"))
                .setAutoWidth(true).setFlexGrow(2).setResizable(true);
        grid.addColumn(value -> value.day() == null ? "—" : value.day().toString())
                .setHeader(I18n.t("schedule.production.day")).setAutoWidth(true).setFlexGrow(0);
        grid.addColumn(value -> Objects.toString(value.shift(), "—"))
                .setHeader(I18n.t("schedule.production.shift")).setAutoWidth(true).setFlexGrow(1);
        grid.addComponentColumn(value -> {
                    Span status = new Span(I18n.t(value.statusKey()));
                    boolean active = "schedule.production.status.active".equals(value.statusKey());
                    boolean blocked = "schedule.production.status.blocked".equals(value.statusKey());
                    status.getElement().getThemeList().add(active ? "badge success"
                            : blocked ? "badge error" : "badge contrast");
                    if (value.reason() != null) {
                        status.getElement().setProperty("title", explanationText(value.reason()));
                    }
                    return status;
                })
                .setHeader(I18n.t("schedule.production.status")).setAutoWidth(true).setFlexGrow(0);
        grid.addColumn(value -> value.quantity() == null ? "—" : value.quantity().toString())
                .setHeader(I18n.t("schedule.production.quantity")).setAutoWidth(true).setFlexGrow(0);
        SchedulePaging.paginate(grid, rows);
        return ScheduleWidgets.panel(I18n.t("schedule.production.runDetails"), null, grid);
    }

    private Component productionOrdersPanel(ScheduleDto schedule) {
        List<ScheduleOrderAllocationDto> orders = schedule.productionOrderAllocations();
        if (orders.isEmpty()) {
            return ScheduleWidgets.panel(I18n.t("schedule.production.tab.orders"), null,
                    ScheduleWidgets.callout(VaadinIcon.INFO_CIRCLE_O, "info",
                            I18n.t("schedule.production.orders.empty")));
        }
        Grid<ScheduleOrderAllocationDto> grid = new Grid<>(ScheduleOrderAllocationDto.class, false);
        grid.addClassName("schedule-grid");
        grid.addComponentColumn(order -> {
                    Span reference = new Span(StringUtils.hasText(order.orderReference())
                            ? order.orderReference() : Objects.toString(order.orderCode(),
                            Objects.toString(order.orderId(), "—")));
                    if (StringUtils.hasText(order.lineName())) {
                        reference.getElement().setProperty("title", order.lineName());
                    }
                    return reference;
                })
                .setHeader(I18n.t("schedule.production.order.reference")).setAutoWidth(true).setFlexGrow(2);
        grid.addColumn(order -> Objects.toString(order.requestedQuantity(), "—"))
                .setHeader(I18n.t("schedule.production.order.requested")).setAutoWidth(true).setFlexGrow(1);
        grid.addColumn(order -> Objects.toString(order.plannedQuantity(), "—"))
                .setHeader(I18n.t("schedule.production.order.planned")).setAutoWidth(true).setFlexGrow(1);
        grid.addColumn(order -> order.plannedFinishDate() == null ? "—" : order.plannedFinishDate().toString())
                .setHeader(I18n.t("schedule.production.order.finish")).setAutoWidth(true).setFlexGrow(1);
        grid.addComponentColumn(this::productionOrderStatus)
                .setHeader(I18n.t("schedule.production.order.delay")).setAutoWidth(true).setFlexGrow(1);
        grid.addComponentColumn(order -> {
                    if (Objects.requireNonNullElse(order.lateDays(), 0L) < 1
                            && Objects.requireNonNullElse(order.plannedQuantity(), 0L)
                            >= Objects.requireNonNullElse(order.requestedQuantity(), 0L)) {
                        return new Span("—");
                    }
                    Button explain = new Button(I18n.t("schedule.production.order.explanation.button"));
                    explain.addClickListener(event -> showOrderExplanation(schedule.id(), order));
                    return explain;
                })
                .setHeader(I18n.t("schedule.production.order.explanation.button")).setAutoWidth(true).setFlexGrow(0);
        SchedulePaging.paginate(grid, orders);
        return ScheduleWidgets.panel(I18n.t("schedule.production.tab.orders"), null, grid);
    }

    private void showOrderExplanation(Long scheduleId, ScheduleOrderAllocationDto order) {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle(I18n.t("schedule.production.order.explanation.title"));
        try {
            ResponseEntity<ScheduleOrderExplanationDto> response =
                    service.explainProductionOrder(scheduleId, order.orderId());
            if (response == null || response.getBody() == null) {
                throw new IllegalStateException("No production-order explanation was returned.");
            }
            ScheduleOrderExplanationDto explanation = response.getBody();
            dialog.add(new Span(I18n.t("schedule.production.order.explanation.reference",
                    Objects.toString(explanation.orderReference(), String.valueOf(explanation.orderId())))));
            dialog.add(new Span(I18n.t("schedule.production.order.explanation.rootCause",
                    Objects.toString(explanation.rootCause(), "—"))));
            if ("CAUSE_NOT_IDENTIFIED".equals(explanation.summaryCode())) {
                dialog.add(new Span(I18n.t("schedule.production.order.explanation.unattributed")));
            }
            if (!explanation.causes().isEmpty()) {
                dialog.add(new Span(I18n.t("schedule.production.order.explanation.causeCount",
                        String.valueOf(explanation.causes().size()))));
                Grid<ScheduleLineSlotExplanationDto.Cause> causes =
                        new Grid<>(ScheduleLineSlotExplanationDto.Cause.class, false);
                causes.addColumn(ScheduleLineSlotExplanationDto.Cause::code)
                        .setHeader(I18n.t("schedule.production.explanation.code"));
                causes.addColumn(cause -> explanationText(cause.message()))
                        .setHeader(I18n.t("schedule.production.explanation.message"));
                causes.addColumn(ScheduleLineSlotExplanationDto.Cause::objectLabel)
                        .setHeader(I18n.t("schedule.production.explanation.object"));
                causes.addColumn(cause -> explanationText(cause.suggestedAction()))
                        .setHeader(I18n.t("schedule.production.explanation.action"));
                SchedulePaging.paginate(causes, explanation.causes());
                causes.addClassNames("schedule-grid", "schedule-grid--dialog");
                causes.addThemeVariants(com.vaadin.flow.component.grid.GridVariant.LUMO_WRAP_CELL_CONTENT);
                dialog.add(causes);
            }
            Grid<ScheduleOrderExplanationDto.RunPegging> runs =
                    new Grid<>(ScheduleOrderExplanationDto.RunPegging.class, false);
            runs.addColumn(value -> Objects.toString(value.workDate(), "—"))
                    .setHeader(I18n.t("schedule.production.day"));
            runs.addColumn(value -> Objects.toString(value.shiftName(), "—"))
                    .setHeader(I18n.t("schedule.production.shift"));
            runs.addColumn(value -> Objects.toString(value.quantity(), "0"))
                    .setHeader(I18n.t("schedule.production.quantity"));
            runs.addColumn(value -> String.join(", ", value.machineNames()))
                    .setHeader(I18n.t("schedule.analytics.machine"));
            runs.addColumn(value -> String.join(", ", value.teamNames()))
                    .setHeader(I18n.t("schedule.production.order.explanation.team"));
            runs.addColumn(value -> value.materials().stream()
                            .map(material -> Objects.toString(material.materialName(), material.materialCode())
                                    + " (" + material.direction() + ", "
                                    + material.allocatedQuantity().toPlainString() + ")")
                            .collect(Collectors.joining("; ")))
                    .setHeader(I18n.t("schedule.production.order.explanation.materials"));
            SchedulePaging.paginate(runs, explanation.runs());
            runs.addClassNames("schedule-grid", "schedule-grid--dialog");
            dialog.add(runs);
        } catch (RuntimeException exception) {
            log.error("Failed to load explanation for schedule {} order {}", scheduleId, order.orderId(), exception);
            dialog.add(new Span(I18n.t("schedule.production.order.explanation.error")));
        }
        dialog.getFooter().add(new Button(I18n.t("schedule.assignment.delete.cancel"), event -> dialog.close()));
        dialog.open();
    }

    private static String explanationText(String value) {
        if (value == null) {
            return value;
        }
        if (!value.startsWith("@")) {
            return localizedSolverMessage(value);
        }
        // "@key" or "@key|arg0|arg1..."
        String[] parts = value.substring(1).split("\\|", -1);
        return parts.length == 1 ? I18n.t(parts[0])
                : I18n.t(parts[0], (Object[]) java.util.Arrays.copyOfRange(parts, 1, parts.length));
    }

    private static String localizedSolverMessage(String value) {
        String retrySuffix = " (retried with Timefold after CP-SAT returned UNKNOWN without a solution)";
        if (value.endsWith(retrySuffix)) {
            String original = value.substring(0, value.length() - retrySuffix.length());
            return I18n.t("schedule.explanation.message.retriedWithTimefold", explanationText(original));
        }
        String hardScorePrefix = "Timefold ended with hard score ";
        String hardScoreSuffix = " (hard violations remain; infeasibility is not proven)";
        if (value.startsWith(hardScorePrefix) && value.endsWith(hardScoreSuffix)) {
            String score = value.substring(hardScorePrefix.length(), value.length() - hardScoreSuffix.length());
            return I18n.t("schedule.explanation.message.timefoldHardScore", score);
        }
        String requiredTasksPrefix = "Timefold terminated before assigning required task(s): ";
        String requiredTasksSuffix = " (the incomplete solution is not usable)";
        if (value.startsWith(requiredTasksPrefix) && value.endsWith(requiredTasksSuffix)) {
            String tasks = value.substring(requiredTasksPrefix.length(),
                    value.length() - requiredTasksSuffix.length());
            return I18n.t("schedule.explanation.message.timefoldRequiredTasks", tasks);
        }
        String solveFinishedPrefix = "Solve finished: ";
        if (value.startsWith(solveFinishedPrefix)) {
            String status = solverStatusText(value.substring(solveFinishedPrefix.length()));
            return I18n.t("schedule.explanation.message.solveFinished", status);
        }
        return switch (value) {
            case "No solution found within the time limit", "Solver time limit was reached" ->
                    I18n.t("schedule.explanation.message.noSolutionWithinTimeLimit");
            case "Solver stop was requested" ->
                    I18n.t("schedule.explanation.message.solverStopRequested");
            case "The solver found no solution within the time limit; a constructive heuristic plan is returned "
                    + "(valid but not optimised)" ->
                    I18n.t("schedule.explanation.message.constructiveFallback");
            case "Timefold is a heuristic engine: the plan is feasible, optimality is not proven" ->
                    I18n.t("schedule.explanation.message.timefoldHeuristic");
            case "Timefold terminated before the solution was fully initialized" ->
                    I18n.t("schedule.explanation.message.timefoldUninitialized");
            case "Timefold returned no score" ->
                    I18n.t("schedule.explanation.message.timefoldNoScore");
            case "No feasible assignment satisfies the active hard constraints" ->
                    I18n.t("schedule.explanation.message.noFeasibleAssignment");
            case "Timefold result after CP-SAT returned UNKNOWN without a solution" ->
                    I18n.t("schedule.explanation.message.timefoldAfterCpSatUnknown");
            default -> value;
        };
    }

    private static String solverStatusText(String status) {
        String key = switch (status) {
            case "OPTIMAL" -> "schedule.explanation.solverStatus.optimal";
            case "FEASIBLE" -> "schedule.explanation.solverStatus.feasible";
            case "INFEASIBLE" -> "schedule.explanation.solverStatus.infeasible";
            case "UNKNOWN" -> "schedule.explanation.solverStatus.unknown";
            case "STOPPED_FEASIBLE" -> "schedule.explanation.solverStatus.stoppedFeasible";
            default -> null;
        };
        return key == null ? status : I18n.t(key);
    }

    private Span productionOrderStatus(ScheduleOrderAllocationDto order) {
        long planned = Objects.requireNonNullElse(order.plannedQuantity(), 0L);
        long requested = Objects.requireNonNullElse(order.requestedQuantity(), 0L);
        long lateDays = Objects.requireNonNullElse(order.lateDays(), 0L);
        Span status;
        if (planned < requested) {
            status = new Span(I18n.t("schedule.production.order.status.incomplete",
                    String.valueOf(planned), String.valueOf(requested)));
            status.getElement().getThemeList().add("badge error");
        } else if (lateDays > 0) {
            status = new Span(I18n.t("schedule.production.order.status.late", String.valueOf(lateDays)));
            status.getElement().getThemeList().add("badge warning");
        } else {
            status = new Span(I18n.t("schedule.production.order.status.onTime"));
            status.getElement().getThemeList().add("badge success");
        }
        return status;
    }

    private String productionLineLabel(String name, String code, Long id) {
        if (StringUtils.hasText(name)) {
            return name;
        }
        if (StringUtils.hasText(code)) {
            return code;
        }
        return Objects.toString(id, "—");
    }

    /** The grids: machine operations, employees per day and positions per day. */
    private Component tablesPanel(ScheduleDto schedule, ProductionAnalyticsViews analytics) {
        Div tables = ScheduleWidgets.box("schedule-main");
        if (schedule.assignments().stream().anyMatch(value -> value.machineId() != null)) {
            tables.add(ScheduleWidgets.panel(I18n.t("schedule.section.machineGrid"), null,
                    machineScheduleGrid(schedule)));
        }
        if (analytics != null) {
            tables.add(ScheduleWidgets.panel(I18n.t("schedule.analytics.employees.title"), null,
                    analytics.employees()));
        }
        tables.add(ScheduleWidgets.panel(I18n.t("schedule.section.grid"), null, employeeDayGrid(schedule)));
        if (schedule.assignments().stream().anyMatch(value -> value.positionId() != null)) {
            tables.add(ScheduleWidgets.panel(I18n.t("schedule.section.positionGrid"), null,
                    positionDayGrid(schedule)));
        }
        return tables;
    }

    /** Localised name of the kind of object a finding refers to; unknown kinds are shown as received. */
    private String findingObjectTypeLabel(String objectType) {
        if (objectType == null || objectType.isBlank()) {
            return "";
        }
        return switch (objectType) {
            case "Schedule", "ScheduleAssignment", "Employee", "EmployeeContract", "Machine",
                 "MachineShiftRequirement", "CoverageRequirement", "PlanningInput", "ProductionLine",
                 "ProductionOrder" ->
                    I18n.t("schedule.finding.objectType." + objectType.toLowerCase(Locale.ROOT));
            default -> objectType;
        };
    }

    private Component employeeDayGrid(ScheduleDto schedule) {
        Map<Long, EmployeeScheduleRow> grouped = new LinkedHashMap<>();
        for (ScheduleAssignmentDto assignment : schedule.assignments()) {
            grouped.computeIfAbsent(assignment.employeeId(), ignored -> new EmployeeScheduleRow(assignment))
                    .add(assignment);
        }
        Grid<EmployeeScheduleRow> grid = new Grid<>(EmployeeScheduleRow.class, false);
        grid.addClassName("schedule-grid");
        grid.addColumn(EmployeeScheduleRow::label).setHeader(I18n.t("schedule.grid.employee")).setFrozen(true);
        for (LocalDate day = schedule.startDate(); !day.isAfter(schedule.endDate()); day = day.plusDays(1)) {
            LocalDate columnDate = day;
            grid.addColumn(row -> row.text(columnDate)).setHeader(day.toString()).setAutoWidth(true);
        }
        grid.addColumn(EmployeeScheduleRow::totalHours)
                .setHeader(I18n.t("schedule.grid.totalHours")).setAutoWidth(true).setFrozenToEnd(true);
        SchedulePaging.paginate(grid, grouped.values());
        return grid;
    }

    private Component machineScheduleGrid(ScheduleDto schedule) {
        Map<MachineShiftKey, MachineScheduleRow> grouped = new LinkedHashMap<>();
        schedule.assignments().stream()
                .filter(value -> value.machineId() != null)
                .sorted(Comparator.comparing(ScheduleAssignmentDto::workDate)
                        .thenComparing(ScheduleAssignmentDto::shiftName,
                                Comparator.nullsFirst(String::compareTo))
                        .thenComparing(ScheduleAssignmentDto::machineName,
                                Comparator.nullsFirst(String::compareTo))
                        .thenComparing(ScheduleAssignmentDto::startAt))
                .forEach(assignment -> grouped.computeIfAbsent(new MachineShiftKey(
                                assignment.workDate(), assignment.shiftTemplateId(), assignment.machineId()),
                        ignored -> new MachineScheduleRow(assignment)).add(assignment));

        Grid<MachineScheduleRow> grid = new Grid<>(MachineScheduleRow.class, false);
        grid.addClassName("schedule-grid");
        grid.addColumn(MachineScheduleRow::date).setHeader(I18n.t("schedule.assignment.date")).setAutoWidth(true);
        grid.addColumn(MachineScheduleRow::shift).setHeader(I18n.t("schedule.assignment.shift")).setAutoWidth(true);
        grid.addColumn(MachineScheduleRow::machine).setHeader(I18n.t("schedule.assignment.machine")).setAutoWidth(true);
        grid.addColumn(MachineScheduleRow::teams).setHeader(I18n.t("schedule.assignment.team")).setAutoWidth(true);
        grid.addColumn(MachineScheduleRow::operators)
                .setHeader(I18n.t("schedule.machineGrid.operators")).setAutoWidth(true);
        grid.addColumn(MachineScheduleRow::timeRange)
                .setHeader(I18n.t("schedule.assignment.time")).setAutoWidth(true);
        SchedulePaging.paginate(grid, grouped.values());
        return grid;
    }

    private Anchor exportCsvLink(ScheduleDto schedule) {
        String fileName = "workforce-" + schedule.code().replaceAll("[^A-Za-z0-9._-]", "_") + ".csv";
        String csv = buildCsv(schedule);
        StreamResource resource = new StreamResource(fileName,
                () -> new ByteArrayInputStream(csv.getBytes(StandardCharsets.UTF_8)));
        Anchor link = new Anchor(resource, "");
        link.add(new Button(I18n.t("schedule.export.csv"), VaadinIcon.DOWNLOAD.create()));
        link.getElement().setAttribute("download", true);
        return link;
    }

    private String buildCsv(ScheduleDto schedule) {
        StringBuilder csv = new StringBuilder("\uFEFF");
        appendCsvRow(csv, I18n.t("schedule.export.employeeCode"), I18n.t("schedule.grid.employee"),
                I18n.t("schedule.grid.position"), I18n.t("schedule.assignment.shift"),
                I18n.t("schedule.assignment.machine"), I18n.t("schedule.assignment.team"),
                I18n.t("schedule.assignment.date"), I18n.t("schedule.assignment.time"),
                I18n.t("schedule.export.paidMinutes"), I18n.t("schedule.assignment.lock"),
                I18n.t("schedule.export.origin"));
        schedule.assignments().stream()
                .sorted(Comparator.comparing(ScheduleAssignmentDto::workDate)
                        .thenComparing(ScheduleAssignmentDto::startAt))
                .forEach(assignment -> appendCsvRow(csv, assignment.employeeCode(),
                        assignment.firstName() + " " + assignment.lastName(), assignment.positionName(),
                        assignment.shiftName(), assignment.machineName(), assignment.teamName(),
                        assignment.workDate(), assignment.startAt() + " – "
                                + assignment.endAt(), assignment.paidMinutes(), assignment.locked(),
                        assignmentOriginLabel(assignment.origin())));

        appendCsvRow(csv);
        appendCsvRow(csv, I18n.t("schedule.export.metric"), I18n.t("schedule.export.value"));
        appendCsvRow(csv, I18n.t("schedule.export.assignmentCount"), schedule.assignments().size());
        appendCsvRow(csv, I18n.t("schedule.export.employeeCount"),
                schedule.assignments().stream().map(ScheduleAssignmentDto::employeeId).distinct().count());
        int totalPaidMinutes = schedule.assignments().stream().mapToInt(ScheduleAssignmentDto::paidMinutes).sum();
        appendCsvRow(csv, I18n.t("schedule.export.plannedHours"), String.format(Locale.ROOT, "%.2f",
                totalPaidMinutes / 60.0));
        if (schedule.includeProduction()) {
            appendProductionCsv(csv, schedule);
        }
        return csv.toString();
    }

    private void appendProductionCsv(StringBuilder csv, ScheduleDto schedule) {
        appendCsvRow(csv);
        appendCsvRow(csv, I18n.t("schedule.export.productionRuns"));
        appendCsvRow(csv, I18n.t("schedule.production.line"), I18n.t("schedule.production.project"),
                I18n.t("schedule.assignment.date"), I18n.t("schedule.production.shift"),
                I18n.t("schedule.production.planned"), I18n.t("schedule.production.machines"),
                I18n.t("schedule.production.teams"));
        if (productionGlobalForSelectedSchedule != null) {
            productionGlobalForSelectedSchedule.runs().stream()
                    .sorted(Comparator.comparing(ScheduleProductionRunDto::workDate,
                                    Comparator.nullsLast(LocalDate::compareTo))
                            .thenComparing(ScheduleProductionRunDto::lineName,
                                    Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)))
                    .forEach(run -> appendCsvRow(csv, productionLineLabel(run.lineName(), run.lineCode(),
                                    run.lineId()), run.projectName(), run.workDate(), run.shiftName(),
                            run.plannedQuantity(), String.join(", ", run.machineNames()),
                            String.join(", ", run.teamNames())));
        } else {
            appendCsvRow(csv, I18n.t("schedule.export.productionAnalyticsUnavailable"));
        }
        appendCsvRow(csv);
        appendCsvRow(csv, I18n.t("schedule.export.productionOrders"));
        appendCsvRow(csv, I18n.t("schedule.production.order.reference"), I18n.t("schedule.production.project"),
                I18n.t("schedule.production.line"), I18n.t("schedule.production.order.priority"),
                I18n.t("schedule.production.order.requested"), I18n.t("schedule.production.order.planned"),
                I18n.t("schedule.production.order.due"), I18n.t("schedule.production.order.finish"),
                I18n.t("schedule.production.order.delay"));
        schedule.productionOrderAllocations().forEach(order -> appendCsvRow(csv,
                StringUtils.hasText(order.orderReference()) ? order.orderReference() : order.orderCode(),
                order.projectName(), productionLineLabel(order.lineName(), order.lineCode(), order.lineId()),
                order.priority(), order.requestedQuantity(), order.plannedQuantity(), order.dueDate(),
                order.plannedFinishDate(), order.lateDays()));
        appendCsvRow(csv);
        appendCsvRow(csv, I18n.t("schedule.export.project"), I18n.t("schedule.dashboard.project.cost.work"),
                I18n.t("schedule.dashboard.project.cost.machine"), I18n.t("schedule.dashboard.project.cost.setup"),
                I18n.t("schedule.dashboard.project.cost.material"), I18n.t("schedule.export.projectCost"));
        if (productionGlobalForSelectedSchedule != null) {
            productionGlobalForSelectedSchedule.projects().forEach(project -> appendCsvRow(csv,
                    project.projectName(), String.format(Locale.ROOT, "%.2f", project.estimatedWorkCost()),
                    String.format(Locale.ROOT, "%.2f", project.estimatedMachineCost()),
                    String.format(Locale.ROOT, "%.2f", project.estimatedSetupCost()),
                    String.format(Locale.ROOT, "%.2f", project.estimatedMaterialCost()),
                    String.format(Locale.ROOT, "%.2f", project.estimatedCost())));
        } else {
            appendCsvRow(csv, I18n.t("schedule.export.productionAnalyticsUnavailable"));
        }
    }

    private String assignmentOriginLabel(ScheduleAssignmentOrigin origin) {
        return origin == null ? "" : I18n.t("schedule.assignment.origin."
                + origin.name().toLowerCase(Locale.ROOT));
    }

    private void appendCsvRow(StringBuilder csv, Object... values) {
        for (int index = 0; index < values.length; index++) {
            if (index > 0) {
                csv.append(',');
            }
            String value = Objects.toString(values[index], "");
            String formulaCheck = value.stripLeading();
            if (!formulaCheck.isEmpty() && "=+-@".indexOf(formulaCheck.charAt(0)) >= 0) {
                value = "'" + value;
            }
            csv.append('"').append(value.replace("\"", "\"\"")).append('"');
        }
        csv.append("\r\n");
    }

    private Component positionDayGrid(ScheduleDto schedule) {
        Map<Long, PositionScheduleRow> grouped = new LinkedHashMap<>();
        for (ScheduleAssignmentDto assignment : schedule.assignments()) {
            if (assignment.positionId() == null) {
                continue;
            }
            grouped.computeIfAbsent(assignment.positionId(), ignored -> new PositionScheduleRow(assignment))
                    .add(assignment);
        }
        Grid<PositionScheduleRow> grid = new Grid<>(PositionScheduleRow.class, false);
        grid.addClassName("schedule-grid");
        grid.addColumn(PositionScheduleRow::label).setHeader(I18n.t("schedule.grid.position")).setFrozen(true);
        for (LocalDate day = schedule.startDate(); !day.isAfter(schedule.endDate()); day = day.plusDays(1)) {
            LocalDate columnDate = day;
            grid.addColumn(row -> row.text(columnDate)).setHeader(day.toString()).setAutoWidth(true);
        }
        SchedulePaging.paginate(grid, grouped.values());
        return grid;
    }

    private Component assignmentGrid(ScheduleDto schedule) {
        Div list = WorkforceListCard.collection();
        if (schedule.assignments().isEmpty()) {
            list.add(WorkforceListCard.state(VaadinIcon.CALENDAR,
                    I18n.t("workforce.common.empty.title"), I18n.t("workforce.common.empty.description"), false));
            return list;
        }
        return SchedulePaging.cards(list, schedule.assignments(), assignment -> {
            String employeeName = (Objects.toString(assignment.firstName(), "") + " "
                    + Objects.toString(assignment.lastName(), "")).trim();
            WorkforceListCard card = new WorkforceListCard(employeeName)
                    .addDetail(VaadinIcon.CALENDAR, I18n.t("schedule.assignment.date"),
                            String.valueOf(assignment.workDate()))
                    .addDetail(VaadinIcon.USER, I18n.t("schedule.grid.position"),
                            assignment.positionName())
                    .addDetail(VaadinIcon.CLOCK, I18n.t("schedule.assignment.shift"),
                            assignment.shiftName())
                    .addDetail(VaadinIcon.CLOCK, I18n.t("schedule.assignment.time"),
                            assignment.startAt() + " – " + assignment.endAt());
            if (assignment.machineName() != null) {
                card.addDetail(VaadinIcon.COG, I18n.t("schedule.assignment.machine"),
                        assignment.machineName());
            }
            if (assignment.teamName() != null) {
                card.addDetail(VaadinIcon.USERS, I18n.t("schedule.assignment.team"),
                        assignment.teamName());
            }
            boolean locked = assignment.locked();
            card.addTag(WorkforceListCard.badge(
                    I18n.t(locked ? "schedule.assignment.locked" : "schedule.assignment.unlocked"),
                    locked ? WorkforceListCard.Tone.WARNING : WorkforceListCard.Tone.NEUTRAL));
            boolean canLock = schedule.status() == ScheduleStatus.GENERATED
                    || schedule.status() == ScheduleStatus.VALIDATED;
            Button edit = WorkforceCardActions.icon(VaadinIcon.EDIT,
                    "workforce.card.action.edit.assignment.tooltip",
                    () -> new ScheduleAssignmentEditDialog(service, employees,
                            schedule, assignment, this::refresh).open());
            edit.setEnabled(canLock && !locked);
            Button swap = WorkforceCardActions.icon(VaadinIcon.EXCHANGE,
                    "workforce.card.action.swap.assignment.tooltip",
                    () -> new ScheduleAssignmentSwapDialog(service, schedule, assignment, this::refresh).open());
            swap.setEnabled(canLock && !locked && schedule.assignments().stream()
                    .anyMatch(value -> !Objects.equals(value.id(), assignment.id())
                            && !value.locked()));
            Button delete = WorkforceCardActions.danger(VaadinIcon.TRASH,
                    "workforce.card.action.delete.assignment.tooltip",
                    () -> confirmDeleteAssignment(schedule, assignment));
            delete.setEnabled(canLock && !locked);
            Button toggle = WorkforceCardActions.icon(locked ? VaadinIcon.UNLOCK : VaadinIcon.LOCK,
                    locked ? "workforce.card.action.unlock.assignment.tooltip"
                            : "workforce.card.action.lock.assignment.tooltip",
                    () -> perform(() -> service.updateAssignmentLock(schedule.id(), assignment.id(),
                            new ScheduleAssignmentLockRequest(!locked))));
            toggle.setEnabled(canLock);
            card.addActions(edit, swap, delete, toggle);
            return card;
        });
    }

    private void confirmDeleteAssignment(ScheduleDto schedule, ScheduleAssignmentDto assignment) {
        ConfirmDialog dialog = new ConfirmDialog();
        dialog.setHeader(I18n.t("schedule.assignment.delete.title"));
        dialog.setText(I18n.t("schedule.assignment.delete.confirm"));
        dialog.setCancelable(true);
        dialog.setCancelText(I18n.t("schedule.assignment.delete.cancel"));
        dialog.setConfirmText(I18n.t("schedule.assignment.delete.confirm.action"));
        dialog.setConfirmButtonTheme("error primary");
        dialog.addConfirmListener(event -> {
            try {
                service.deleteAssignment(schedule.id(), assignment.id());
                refresh();
                AppNotifications.success(I18n.t("schedule.assignment.delete.success"));
            } catch (RuntimeException exception) {
                log.error("Failed to delete Workforce schedule {} assignment {}",
                        schedule.id(), assignment.id(), exception);
                AppNotifications.error(I18n.t("schedule.assignment.delete.error",
                        eu.isygoit.ui.plan.workforce.views.common.ServiceErrors.message(exception)));
            }
        });
        dialog.open();
    }

    /** Asks for confirmation, then archives the published schedule and deletes it from the active plannings. */
    private void confirmArchive(ScheduleDto schedule) {
        ConfirmDialog dialog = new ConfirmDialog();
        dialog.setHeader(I18n.t("schedule.archive.title"));
        dialog.setText(I18n.t("schedule.archive.confirm", Objects.toString(schedule.code(), ""),
                String.valueOf(schedule.assignments().size())));
        dialog.setCancelable(true);
        dialog.setCancelText(I18n.t("schedule.assignment.delete.cancel"));
        dialog.setConfirmText(I18n.t("schedule.archive.action"));
        dialog.setConfirmButtonTheme("error primary");
        dialog.addConfirmListener(event -> {
            try {
                service.archiveAndDelete(schedule.id());
                selectedSchedule = null;
                refresh();
                AppNotifications.success(I18n.t("schedule.archive.success", Objects.toString(schedule.code(), "")));
            } catch (RuntimeException exception) {
                log.error("Failed to archive Workforce schedule {}", schedule.id(), exception);
                AppNotifications.error(I18n.t("schedule.archive.failed",
                        eu.isygoit.ui.plan.workforce.views.common.ServiceErrors.message(exception)));
            }
        });
        dialog.open();
    }

    /** Asks for confirmation, then sends the schedule back to draft (all its assignments are deleted). */
    private void confirmResetToDraft(ScheduleDto schedule) {
        ConfirmDialog dialog = new ConfirmDialog();
        dialog.setHeader(I18n.t("schedule.reset.title"));
        dialog.setText(I18n.t("schedule.reset.confirm", String.valueOf(schedule.assignments().size())));
        dialog.setCancelable(true);
        dialog.setCancelText(I18n.t("schedule.assignment.delete.cancel"));
        dialog.setConfirmText(I18n.t("schedule.reset.action"));
        dialog.setConfirmButtonTheme("error primary");
        dialog.addConfirmListener(event -> perform(() -> service.resetToDraft(schedule.id())));
        dialog.open();
    }

    private ScheduleOptionsDialog optionsDialog(ScheduleDto schedule) {
        return new ScheduleOptionsDialog(service, schedule, optimizationProfiles, this::refresh);
    }

    private Dialog publicationDialog(ScheduleDto schedule) {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle(I18n.t("schedule.publication.title"));
        TextArea comment = new TextArea(I18n.t("schedule.publication.comment"));
        comment.setMaxLength(1000);
        comment.addClassName("schedule-comment");
        Button publish = new Button(I18n.t("schedule.action.publish"), event -> {
            try {
                service.publish(schedule.id(), new SchedulePublishRequest(comment.getValue()));
                dialog.close();
                refresh();
                AppNotifications.success(I18n.t("schedule.publication.success"));
            } catch (RuntimeException exception) {
                log.error("Failed to publish Workforce schedule {}", schedule.id(), exception);
                AppNotifications.error(I18n.t("schedule.publication.error",
                        eu.isygoit.ui.plan.workforce.views.common.ServiceErrors.message(exception)));
            }
        });
        dialog.add(comment);
        dialog.getFooter().add(new Button(I18n.t("schedule.assignment.delete.cancel"), event -> dialog.close()), publish);
        return dialog;
    }

    private Dialog publicationHistoryDialog(ScheduleDto schedule) {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle(I18n.t("schedule.publication.history.title"));
        Grid<SchedulePublicationDto> grid = new Grid<>(SchedulePublicationDto.class, false);
        grid.addColumn(SchedulePublicationDto::version).setHeader(I18n.t("schedule.publication.version"));
        grid.addColumn(SchedulePublicationDto::publishedAt).setHeader(I18n.t("schedule.publication.date"));
        grid.addColumn(SchedulePublicationDto::comment).setHeader(I18n.t("schedule.publication.comment"));
        grid.addColumn(value -> I18n.t("schedule.publication.diff",
                String.valueOf(value.addedCount()), String.valueOf(value.removedCount()),
                String.valueOf(value.changedCount())))
                .setHeader(I18n.t("schedule.publication.changes"));
        // A published version is consulted read only, as it was published, even after the schedule was modified.
        grid.addComponentColumn(value -> {
            Button open = new Button(I18n.t("schedule.version.view"), VaadinIcon.EYE.create(),
                    event -> new SchedulePublishedVersionDialog(service, schedule, value).open());
            open.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
            return open;
        }).setHeader(I18n.t("schedule.version.view")).setAutoWidth(true).setFlexGrow(0);
        grid.addItemDoubleClickListener(event -> new SchedulePublishedVersionDialog(service, schedule,
                event.getItem()).open());
        try {
            ResponseEntity<List<SchedulePublicationDto>> response = service.publicationHistory(schedule.id());
            SchedulePaging.paginate(grid, response == null || response.getBody() == null ? List.of() : response.getBody());
        } catch (RuntimeException exception) {
            log.error("Failed to load publication history for schedule {}", schedule.id(), exception);
            AppNotifications.error(I18n.t("schedule.publication.history.error"));
        }
        grid.addClassNames("schedule-grid", "schedule-grid--dialog-small");
        dialog.add(grid);
        dialog.getFooter().add(new Button(I18n.t("schedule.assignment.delete.cancel"), event -> dialog.close()));
        return dialog;
    }

    private Dialog assignmentAuditDialog(ScheduleDto schedule) {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle(I18n.t("schedule.audit.title"));
        Grid<ScheduleAssignmentAuditDto> grid = new Grid<>(ScheduleAssignmentAuditDto.class, false);
        grid.addColumn(ScheduleAssignmentAuditDto::changedAt).setHeader(I18n.t("schedule.audit.date"));
        grid.addColumn(ScheduleAssignmentAuditDto::action).setHeader(I18n.t("schedule.audit.action"));
        grid.addColumn(ScheduleAssignmentAuditDto::assignmentId).setHeader(I18n.t("schedule.audit.assignment"));
        grid.addColumn(ScheduleAssignmentAuditDto::beforeState).setHeader(I18n.t("schedule.audit.before"));
        grid.addColumn(ScheduleAssignmentAuditDto::afterState).setHeader(I18n.t("schedule.audit.after"));
        try {
            ResponseEntity<List<ScheduleAssignmentAuditDto>> response = service.assignmentAudit(schedule.id());
            SchedulePaging.paginate(grid, response == null || response.getBody() == null ? List.of() : response.getBody());
        } catch (RuntimeException exception) {
            log.error("Failed to load assignment audit for schedule {}", schedule.id(), exception);
            AppNotifications.error(I18n.t("schedule.audit.error"));
        }
        grid.addClassNames("schedule-grid", "schedule-grid--dialog");
        dialog.add(grid);
        dialog.getFooter().add(new Button(I18n.t("schedule.assignment.delete.cancel"), event -> dialog.close()));
        return dialog;
    }

    private Dialog reoptimizationDialog(ScheduleDto schedule) {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle(I18n.t("schedule.reoptimization.title"));
        DatePicker start = new DatePicker(I18n.t("schedule.reoptimization.start"));
        DatePicker end = new DatePicker(I18n.t("schedule.reoptimization.end"));
        start.setValue(schedule.startDate());
        end.setValue(schedule.endDate());
        ScheduleProductionGlobalDto global = Boolean.TRUE.equals(schedule.includeProduction())
                ? requireBody(service.productionGlobal(schedule.id()), "Production filters are unavailable.")
                : null;
        Map<Long, String> projectLabels = global == null ? Map.of() : global.projects().stream()
                .filter(value -> value.projectId() != null)
                .collect(Collectors.toMap(ScheduleProductionProjectDto::projectId,
                        value -> Objects.toString(value.projectName(), String.valueOf(value.projectId())),
                        (left, right) -> left));
        Map<Long, String> lineLabels = global == null ? Map.of() : global.lines().stream()
                .filter(value -> value.lineId() != null)
                .collect(Collectors.toMap(ScheduleProductionLineDto::lineId,
                        value -> Objects.toString(value.lineName(), Objects.toString(value.lineCode(),
                                String.valueOf(value.lineId()))), (left, right) -> left));
        Map<Long, String> machineLabels = schedule.assignments().stream()
                .filter(value -> value.machineId() != null)
                .collect(Collectors.toMap(ScheduleAssignmentDto::machineId,
                        value -> Objects.toString(value.machineName(), Objects.toString(value.machineCode(),
                                String.valueOf(value.machineId()))), (left, right) -> left));
        Map<Long, String> orderLabels = schedule.productionOrderAllocations().stream()
                .filter(value -> value.orderId() != null)
                .collect(Collectors.toMap(ScheduleOrderAllocationDto::orderId,
                        value -> Objects.toString(value.orderReference(), Objects.toString(value.orderCode(),
                                String.valueOf(value.orderId()))), (left, right) -> left));
        Map<Long, String> employeeLabels = schedule.assignments().stream()
                .filter(value -> value.employeeId() != null)
                .collect(Collectors.toMap(ScheduleAssignmentDto::employeeId,
                        value -> (Objects.toString(value.firstName(), "") + " "
                                + Objects.toString(value.lastName(), "")).trim(),
                        (left, right) -> left.isBlank() ? right : left));
        ComboBox<Long> project = reoptimizationFilter("schedule.reoptimization.project",
                projectLabels, global == null ? List.of() : global.projects().stream()
                        .map(ScheduleProductionProjectDto::projectId).filter(Objects::nonNull).distinct().toList());
        ComboBox<Long> line = reoptimizationFilter("schedule.reoptimization.line",
                lineLabels, global == null ? List.of() : global.lines().stream()
                        .map(ScheduleProductionLineDto::lineId).filter(Objects::nonNull).distinct().toList());
        ComboBox<Long> machine = reoptimizationFilter("schedule.reoptimization.machine",
                machineLabels, List.copyOf(machineLabels.keySet()));
        ComboBox<Long> order = reoptimizationFilter("schedule.reoptimization.order",
                orderLabels, List.copyOf(orderLabels.keySet()));
        ComboBox<Long> employee = reoptimizationFilter("schedule.reoptimization.employee",
                employeeLabels, List.copyOf(employeeLabels.keySet()));
        Checkbox confirmFrozenHorizon = new Checkbox(
                I18n.t("schedule.reoptimization.confirmFrozenHorizon"));
        confirmFrozenHorizon.setTooltipText(I18n.t("schedule.reoptimization.confirmFrozenHorizon.help"));
        Button submit = new Button(I18n.t("schedule.action.reoptimize"), event -> {
            ScheduleReoptimizationRequest request = new ScheduleReoptimizationRequest(
                    start.getValue(), end.getValue(), employee.getValue(), confirmFrozenHorizon.getValue(),
                    project.getValue(), line.getValue(), machine.getValue(), order.getValue());
            boolean started = runInBackground(schedule.id(), "generate", 0,
                    () -> service.reoptimize(schedule.id(), request),
                    response -> AppNotifications.success(I18n.t("schedule.reoptimization.success")),
                    exception -> {
                        String detail = "FROZEN_HORIZON_CONFIRMATION_REQUIRED".equals(exception.getMessage())
                                ? I18n.t("schedule.reoptimization.frozenHorizon.required")
                                : eu.isygoit.ui.plan.workforce.views.common.ServiceErrors.message(exception);
                        AppNotifications.error(I18n.t("schedule.reoptimization.error", detail));
                        // Give the entries back so the user can correct them, if they are still on this page.
                        if (getUI().isPresent()) {
                            dialog.open();
                        }
                    });
            if (started) {
                dialog.close();
            }
        });
        dialog.add(new HorizontalLayout(start, end), confirmFrozenHorizon,
                new HorizontalLayout(project, line, machine), new HorizontalLayout(order, employee));
        dialog.getFooter().add(new Button(I18n.t("schedule.assignment.delete.cancel"), event -> dialog.close()), submit);
        return dialog;
    }

    private static ComboBox<Long> reoptimizationFilter(String labelKey, Map<Long, String> labels, List<Long> ids) {
        ComboBox<Long> filter = new ComboBox<>(I18n.t(labelKey));
        filter.setItems(ids);
        filter.setItemLabelGenerator(id -> labels.getOrDefault(id, String.valueOf(id)));
        filter.setClearButtonVisible(true);
        filter.setPlaceholder(I18n.t("schedule.reoptimization.filter.any"));
        filter.setWidth("16rem");
        return filter;
    }

    private Dialog scenarioDialog(ScheduleDto schedule) {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle(I18n.t("schedule.scenario.title"));
        TextField name = new TextField(I18n.t("schedule.scenario.name"));
        name.setMaxLength(100);
        TextField seed = new TextField(I18n.t("schedule.scenario.seed"));
        IntegerField preferenceWeight = scenarioWeightField("schedule.scenario.preferenceWeight");
        IntegerField loadBalanceWeight = scenarioWeightField("schedule.scenario.loadBalanceWeight");
        IntegerField planStabilityWeight = scenarioWeightField("schedule.scenario.stabilityWeight");
        IntegerField overtimeWeight = scenarioWeightField("schedule.scenario.overtimeWeight");
        CheckboxGroup<WorkforceRuleType> relaxedRules = new CheckboxGroup<>();
        relaxedRules.setLabel(I18n.t("schedule.scenario.relaxedRules"));
        relaxedRules.setItems(WorkforceRuleType.H05_MIN_REST_HOURS,
                WorkforceRuleType.H06_MAX_DAILY_HOURS, WorkforceRuleType.H06_MAX_WEEKLY_HOURS,
                WorkforceRuleType.H07_MAX_CONSECUTIVE_DAYS, WorkforceRuleType.H09_MIN_CONTRACT_HOURS,
                WorkforceRuleType.H09_MAX_CONTRACT_HOURS);
        relaxedRules.setItemLabelGenerator(value -> I18n.t(
                "schedule.scenario.rule." + value.name().toLowerCase(Locale.ROOT)));
        IntegerField relaxationPenalty = scenarioWeightField("schedule.scenario.relaxationPenalty");
        relaxationPenalty.setValue(1000);
        ScheduleWhatIfFields whatIf = new ScheduleWhatIfFields(scenarioMachineLabels(schedule),
                scenarioEmployeeLabels(schedule), schedule.startDate(), schedule.endDate(),
                Boolean.TRUE.equals(schedule.includeProduction()));
        Button create = new Button(I18n.t("schedule.action.scenario"), event -> {
            try {
                Long seedValue = seed.getValue() == null || seed.getValue().isBlank()
                        ? null : Long.valueOf(seed.getValue().trim());
                ScheduleScenarioRequest request = new ScheduleScenarioRequest(name.getValue(),
                        schedule.maxTimeSeconds(), seedValue, preferenceWeight.getValue(),
                        loadBalanceWeight.getValue(), planStabilityWeight.getValue(),
                        relaxedRules.getValue().stream().toList(), relaxationPenalty.getValue(),
                        overtimeWeight.getValue(), whatIf.value());
                boolean started = runInBackground(schedule.id(), "generate", 0, () -> {
                    ResponseEntity<ScheduleScenarioDto> response = service.createScenario(schedule.id(), request);
                    if (response == null || response.getBody() == null) {
                        throw new IllegalStateException("Plan Core returned no scenario job.");
                    }
                    return response.getBody();
                }, scenario -> AppNotifications.success(
                        I18n.t("schedule.scenario.created", String.valueOf(scenario.jobId()))), exception -> {
                    AppNotifications.error(I18n.t("schedule.scenario.error",
                            eu.isygoit.ui.plan.workforce.views.common.ServiceErrors.message(exception)));
                    if (getUI().isPresent()) {
                        dialog.open();
                    }
                });
                if (started) {
                    dialog.close();
                }
            } catch (RuntimeException exception) {
                log.error("Failed to create a Workforce scenario for schedule {}", schedule.id(), exception);
                AppNotifications.error(I18n.t("schedule.scenario.error",
                        eu.isygoit.ui.plan.workforce.views.common.ServiceErrors.message(exception)));
            }
        });
        dialog.addClassName("schedule-dialog--form");
        dialog.add(name, seed, preferenceWeight, loadBalanceWeight, planStabilityWeight, overtimeWeight,
                relaxedRules, relaxationPenalty, whatIf);
        dialog.getFooter().add(new Button(I18n.t("schedule.assignment.delete.cancel"), event -> dialog.close()), create);
        return dialog;
    }

    private static Map<Long, String> scenarioMachineLabels(ScheduleDto schedule) {
        return schedule.assignments().stream().filter(value -> value.machineId() != null)
                .collect(Collectors.toMap(ScheduleAssignmentDto::machineId,
                        value -> Objects.toString(value.machineName(), Objects.toString(value.machineCode(),
                                String.valueOf(value.machineId()))), (left, right) -> left, java.util.LinkedHashMap::new));
    }

    private static Map<Long, String> scenarioEmployeeLabels(ScheduleDto schedule) {
        return schedule.assignments().stream().filter(value -> value.employeeId() != null)
                .collect(Collectors.toMap(ScheduleAssignmentDto::employeeId,
                        value -> (Objects.toString(value.firstName(), "") + " "
                                + Objects.toString(value.lastName(), "")).trim(),
                        (left, right) -> left, java.util.LinkedHashMap::new));
    }

    private IntegerField scenarioWeightField(String labelKey) {
        IntegerField field = new IntegerField(I18n.t(labelKey));
        field.setMin(0);
        field.setMax(100_000);
        field.setStepButtonsVisible(true);
        field.setHelperText(I18n.t("schedule.scenario.weight.optional"));
        return field;
    }

    private Dialog explanationDialog(ScheduleDto schedule) {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle(I18n.t("schedule.explanation.title"));
        try {
            ResponseEntity<ScheduleExplanationDto> response = service.explainJob(schedule.id());
            if (response == null || response.getBody() == null) {
                throw new IllegalStateException("No planning explanation was returned.");
            }
            ScheduleExplanationDto explanation = response.getBody();
            dialog.add(new Span(explanationText(explanation.summary())));
            Grid<ScheduleExplanationDto.Item> grid = new Grid<>(ScheduleExplanationDto.Item.class, false);
            grid.addColumn(ScheduleExplanationDto.Item::kind).setHeader(I18n.t("schedule.explanation.kind"));
            grid.addColumn(ScheduleExplanationDto.Item::code).setHeader(I18n.t("schedule.explanation.code"));
            grid.addColumn(item -> explanationText(item.message()))
                    .setHeader(I18n.t("schedule.explanation.message"));
            grid.addColumn(item -> explanationText(item.suggestedAction()))
                    .setHeader(I18n.t("schedule.explanation.suggestion"));
            SchedulePaging.paginate(grid, explanation.items());
            grid.addClassNames("schedule-grid", "schedule-grid--dialog");
            dialog.add(grid);
        } catch (RuntimeException exception) {
            log.error("Failed to load infeasibility explanation for Workforce schedule {}", schedule.id(), exception);
            dialog.add(new Span(I18n.t("schedule.explanation.error")));
        }
        dialog.getFooter().add(new Button(I18n.t("schedule.assignment.delete.cancel"), event -> dialog.close()));
        return dialog;
    }

    private Dialog compareScenariosDialog(ScheduleDto schedule) {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle(I18n.t("schedule.compare.title"));
        List<ScenarioJobOption> options = new ArrayList<>();
        options.add(new ScenarioJobOption(schedule.planJobId(),
                I18n.t("schedule.compare.baseline", String.valueOf(schedule.planJobId()))));
        schedule.scenarioJobIds().stream().filter(value -> !Objects.equals(value, schedule.planJobId()))
                .sorted().forEach(id -> options.add(new ScenarioJobOption(id,
                        I18n.t("schedule.compare.scenario", String.valueOf(id)))));
        ComboBox<ScenarioJobOption> left = new ComboBox<>(I18n.t("schedule.compare.left"));
        ComboBox<ScenarioJobOption> right = new ComboBox<>(I18n.t("schedule.compare.right"));
        ComboBox<ScenarioJobOption> applySelection = new ComboBox<>(I18n.t("schedule.compare.apply.selection"));
        left.setItems(options);
        right.setItems(options);
        left.setItemLabelGenerator(ScenarioJobOption::label);
        right.setItemLabelGenerator(ScenarioJobOption::label);
        left.setValue(options.get(0));
        right.setValue(options.size() > 1 ? options.get(1) : null);
        List<ScenarioJobOption> scenarios = options.stream()
                .filter(option -> !Objects.equals(option.jobId(), schedule.planJobId()))
                .toList();
        applySelection.setItems(scenarios);
        applySelection.setItemLabelGenerator(ScenarioJobOption::label);
        applySelection.setValue(scenarios.isEmpty() ? null : scenarios.get(0));
        VerticalLayout results = new VerticalLayout();
        Button compare = new Button(I18n.t("schedule.compare.run"), event -> {
            if (left.getValue() == null || right.getValue() == null
                    || Objects.equals(left.getValue().jobId(), right.getValue().jobId())) {
                AppNotifications.warning(I18n.t("schedule.compare.selectDifferent"));
                return;
            }
            try {
                ResponseEntity<ScheduleScenarioComparisonDto> response = service.compareScenariosDetailed(schedule.id(),
                        left.getValue().jobId(), right.getValue().jobId());
                if (response == null || response.getBody() == null) {
                    throw new IllegalStateException("No scenario comparison was returned.");
                }
                ScheduleScenarioComparisonDto comparison = response.getBody();
                ScheduleScenarioComparisonDto.ScenarioMetrics leftMetrics = comparison.left();
                ScheduleScenarioComparisonDto.ScenarioMetrics rightMetrics = comparison.right();
                Grid<ScheduleScenarioComparisonDto.ScenarioMetrics> metrics =
                        new Grid<>(ScheduleScenarioComparisonDto.ScenarioMetrics.class, false);
                metrics.addColumn(value -> options.stream()
                                .filter(option -> Objects.equals(option.jobId(), value.jobId()))
                                .map(ScenarioJobOption::label).findFirst().orElse(String.valueOf(value.jobId())))
                        .setHeader(I18n.t("schedule.compare.scenario.column"));
                metrics.addColumn(new ComponentRenderer<Span, ScheduleScenarioComparisonDto.ScenarioMetrics>(
                        value -> scenarioMetric(
                                NumberFormat.getNumberInstance(Locale.getDefault())
                                        .format(value.estimatedCost()),
                                value.estimatedCost() <= Math.min(leftMetrics.estimatedCost(),
                                        rightMetrics.estimatedCost()))))
                        .setHeader(I18n.t("schedule.compare.cost"));
                metrics.addColumn(new ComponentRenderer<Span, ScheduleScenarioComparisonDto.ScenarioMetrics>(
                        value -> scenarioMetric(String.valueOf(value.lateOrders()),
                                value.lateOrders()
                                        <= Math.min(leftMetrics.lateOrders(), rightMetrics.lateOrders()))))
                        .setHeader(I18n.t("schedule.compare.lateOrders"));
                metrics.addColumn(new ComponentRenderer<Span, ScheduleScenarioComparisonDto.ScenarioMetrics>(
                        value -> scenarioMetric(String.valueOf(value.cumulativeLateDays()),
                                value.cumulativeLateDays() <= Math.min(leftMetrics.cumulativeLateDays(),
                                        rightMetrics.cumulativeLateDays()))))
                        .setHeader(I18n.t("schedule.compare.lateDays"));
                metrics.addColumn(new ComponentRenderer<Span, ScheduleScenarioComparisonDto.ScenarioMetrics>(
                        value -> scenarioMetric(value.objectivesAchieved() + "/" + value.objectivesTotal(),
                                objectiveRate(value) >= Math.max(objectiveRate(leftMetrics),
                                        objectiveRate(rightMetrics)))))
                        .setHeader(I18n.t("schedule.compare.objectives"));
                metrics.addColumn(new ComponentRenderer<Span, ScheduleScenarioComparisonDto.ScenarioMetrics>(
                        value -> scenarioMetric(String.valueOf(value.assignmentChanges()),
                                value.assignmentChanges() <= Math.min(leftMetrics.assignmentChanges(),
                                        rightMetrics.assignmentChanges()))))
                        .setHeader(I18n.t("schedule.compare.changes"));
                metrics.setItems(leftMetrics, rightMetrics);
                ScenarioComparison assignmentComparison = comparison.assignmentComparison();
                results.removeAll();
                results.add(new H3(I18n.t("schedule.compare.metrics")), metrics,
                        new Span(I18n.t("schedule.compare.added",
                                String.valueOf(assignmentComparison.added().size()))),
                        new Span(I18n.t("schedule.compare.removed",
                                String.valueOf(assignmentComparison.removed().size()))),
                        new Span(I18n.t("schedule.compare.moved",
                                String.valueOf(assignmentComparison.moved().size()))),
                        new Span(I18n.t("schedule.compare.unplanned",
                                String.valueOf(assignmentComparison.unplannedTaskDelta()))),
                        new Span(I18n.t("schedule.compare.violations",
                                String.valueOf(assignmentComparison.constraintViolationDelta()))));
                Grid<ScenarioComparison.TierDelta> tiers = new Grid<>(ScenarioComparison.TierDelta.class, false);
                tiers.addColumn(ScenarioComparison.TierDelta::tier).setHeader(I18n.t("schedule.compare.tier"));
                tiers.addColumn(ScenarioComparison.TierDelta::leftValue)
                        .setHeader(I18n.t("schedule.compare.leftValue"));
                tiers.addColumn(ScenarioComparison.TierDelta::rightValue)
                        .setHeader(I18n.t("schedule.compare.rightValue"));
                tiers.addColumn(ScenarioComparison.TierDelta::delta)
                        .setHeader(I18n.t("schedule.compare.delta"));
                SchedulePaging.paginate(tiers, comparison.assignmentComparison().tierDeltas());
                results.add(tiers);
            } catch (RuntimeException exception) {
                log.error("Failed to compare Workforce scenarios for schedule {}", schedule.id(), exception);
                AppNotifications.error(I18n.t("schedule.compare.error"));
            }
        });
        compare.setEnabled(options.size() > 1);
        Button apply = new Button(I18n.t("schedule.compare.apply"), event -> {
            ScenarioJobOption selected = applySelection.getValue();
            if (selected == null) {
                AppNotifications.warning(I18n.t("schedule.compare.selectDifferent"));
                return;
            }
            ConfirmDialog confirmation = new ConfirmDialog();
            confirmation.setHeader(I18n.t("schedule.compare.apply"));
            confirmation.setText(I18n.t("schedule.compare.apply.confirm", selected.label()));
            confirmation.setCancelable(true);
            confirmation.setCancelText(I18n.t("schedule.assignment.delete.cancel"));
            confirmation.setConfirmText(I18n.t("schedule.compare.apply"));
            confirmation.addConfirmListener(confirmEvent -> {
                boolean started = runInBackground(schedule.id(), "import", 0,
                        () -> service.applyScenario(schedule.id(), selected.jobId()),
                        response -> AppNotifications.success(I18n.t("schedule.compare.apply.success")),
                        ScheduleImportFailureDialog::explain);
                if (started) {
                    dialog.close();
                }
            });
            confirmation.open();
        });
        apply.setEnabled(!scenarios.isEmpty());
        dialog.add(new HorizontalLayout(left, right), results,
                new HorizontalLayout(applySelection, apply));
        dialog.getFooter().add(new Button(I18n.t("schedule.assignment.delete.cancel"), event -> dialog.close()), compare);
        return dialog;
    }

    private Span scenarioMetric(String value, boolean best) {
        Span metric = new Span(value);
        if (best) {
            metric.getStyle().set("font-weight", "700");
        }
        return metric;
    }

    private double objectiveRate(ScheduleScenarioComparisonDto.ScenarioMetrics metrics) {
        return metrics.objectivesTotal() == 0 ? 1
                : (double) metrics.objectivesAchieved() / metrics.objectivesTotal();
    }

    private Dialog reportDialog(ScheduleDto schedule) {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle(I18n.t("schedule.report.title"));
        try {
            ResponseEntity<ScheduleMetricsDto> metricsResponse = service.metrics(schedule.id());
            ResponseEntity<List<ScheduleQualificationAlertDto>> alertsResponse =
                    service.qualificationAlerts(schedule.id());
            if (metricsResponse == null || metricsResponse.getBody() == null
                    || alertsResponse == null || alertsResponse.getBody() == null) {
                throw new IllegalStateException("The schedule report is incomplete.");
            }
            ScheduleMetricsDto metrics = metricsResponse.getBody();
            List<ScheduleQualificationAlertDto> alerts = alertsResponse.getBody();
            Grid<ReportMetric> metricGrid = new Grid<>(ReportMetric.class, false);
            metricGrid.addColumn(ReportMetric::name).setHeader(I18n.t("schedule.export.metric"));
            metricGrid.addColumn(ReportMetric::value).setHeader(I18n.t("schedule.export.value"));
            SchedulePaging.paginate(metricGrid, reportMetrics(metrics));
            Grid<ScheduleQualificationAlertDto> alertGrid =
                    new Grid<>(ScheduleQualificationAlertDto.class, false);
            alertGrid.addColumn(ScheduleQualificationAlertDto::employeeName)
                    .setHeader(I18n.t("schedule.report.employee"));
            alertGrid.addColumn(ScheduleQualificationAlertDto::qualificationName)
                    .setHeader(I18n.t("schedule.report.qualification"));
            alertGrid.addColumn(ScheduleQualificationAlertDto::expiresOn)
                    .setHeader(I18n.t("schedule.report.expires"));
            alertGrid.addColumn(value -> I18n.t("schedule.report.status."
                            + value.status().toLowerCase(Locale.ROOT)))
                    .setHeader(I18n.t("schedule.report.status"));
            alertGrid.addColumn(ScheduleQualificationAlertDto::daysUntilExpiry)
                    .setHeader(I18n.t("schedule.report.daysRemaining"));
            SchedulePaging.paginate(alertGrid, alerts);
            alertGrid.addClassNames("schedule-grid", "schedule-grid--alerts");
            String filename = "workforce-report-" + schedule.code().replaceAll("[^A-Za-z0-9._-]", "_") + ".csv";
            StreamResource resource = new StreamResource(filename, () -> new ByteArrayInputStream(
                    buildReportCsv(schedule, metrics, alerts).getBytes(StandardCharsets.UTF_8)));
            Anchor export = new Anchor(resource, I18n.t("schedule.report.export"));
            export.getElement().setAttribute("download", true);
            dialog.add(new H3(I18n.t("schedule.report.metrics")), metricGrid,
                    new H3(I18n.t("schedule.report.qualificationAlerts")), alertGrid, export);
            if (alerts.isEmpty()) {
                dialog.add(new Span(I18n.t("schedule.report.noQualificationAlerts")));
            }
        } catch (RuntimeException exception) {
            log.error("Failed to build Workforce report for schedule {}", schedule.id(), exception);
            dialog.add(new Span(I18n.t("schedule.report.error")));
        }
        dialog.addClassName("schedule-dialog--wide");
        dialog.getFooter().add(new Button(I18n.t("schedule.assignment.delete.cancel"), event -> dialog.close()));
        return dialog;
    }

    private List<ReportMetric> reportMetrics(ScheduleMetricsDto metrics) {
        return List.of(
                new ReportMetric(I18n.t("schedule.metrics.coverage",
                        String.format(Locale.ROOT, "%.1f", metrics.coveragePercent())),
                        metrics.filledCoverageSlots() + " / " + metrics.requiredCoverageSlots()),
                new ReportMetric(I18n.t("schedule.metrics.machineCoverage",
                        String.format(Locale.ROOT, "%.1f", metrics.machineCoveragePercent())),
                        metrics.filledMachineOperatorSlots() + " / " + metrics.requiredMachineOperatorSlots()),
                new ReportMetric(I18n.t("schedule.metrics.plannedHours",
                        String.format(Locale.ROOT, "%.2f", metrics.plannedHours())),
                        String.format(Locale.ROOT, "%.2f", metrics.plannedHours())),
                new ReportMetric(I18n.t("schedule.metrics.employeeCount",
                        String.valueOf(metrics.employeeCount())), String.valueOf(metrics.employeeCount())),
                new ReportMetric(I18n.t("schedule.metrics.overtime",
                        String.format(Locale.ROOT, "%.2f", metrics.contractOvertimeHours())),
                        String.format(Locale.ROOT, "%.2f", metrics.contractOvertimeHours())),
                new ReportMetric(I18n.t("schedule.metrics.cost",
                        String.format(Locale.ROOT, "%.2f", metrics.estimatedCost())),
                        String.format(Locale.ROOT, "%.2f", metrics.estimatedCost())),
                new ReportMetric(I18n.t("schedule.metrics.nightShifts",
                        String.valueOf(metrics.nightShifts())), String.valueOf(metrics.nightShifts())),
                new ReportMetric(I18n.t("schedule.metrics.weekendShifts",
                        String.valueOf(metrics.weekendShifts())), String.valueOf(metrics.weekendShifts())),
                new ReportMetric(I18n.t("schedule.report.weeklyHoursDeviation"),
                        String.format(Locale.ROOT, "%.2f", metrics.weeklyHoursStandardDeviation())),
                new ReportMetric(I18n.t("schedule.report.blockingFindings"),
                        String.valueOf(metrics.blockingFindings())));
    }

    private String buildReportCsv(ScheduleDto schedule, ScheduleMetricsDto metrics,
                                  List<ScheduleQualificationAlertDto> alerts) {
        StringBuilder csv = new StringBuilder(buildCsv(schedule));
        appendCsvRow(csv);
        appendCsvRow(csv, I18n.t("schedule.report.metrics"));
        for (ReportMetric metric : reportMetrics(metrics)) {
            appendCsvRow(csv, metric.name(), metric.value());
        }
        appendCsvRow(csv);
        appendCsvRow(csv, I18n.t("schedule.report.employee"),
                I18n.t("schedule.report.qualification"), I18n.t("schedule.report.expires"),
                I18n.t("schedule.report.status"), I18n.t("schedule.report.daysRemaining"));
        for (ScheduleQualificationAlertDto alert : alerts) {
            appendCsvRow(csv, alert.employeeName(), alert.qualificationName(), alert.expiresOn(),
                    I18n.t("schedule.report.status." + alert.status().toLowerCase(Locale.ROOT)),
                    alert.daysUntilExpiry());
        }
        return csv.toString();
    }

    /**
     * Runs a slow action in the background with a non blocking progress notification, so the user keeps navigating.
     * The view reloads itself on completion, see {@link #onAttach}.
     */
    private <T> boolean runInBackground(Long scheduleId, String kind, int steps,
                                        java.util.function.Supplier<T> action,
                                        java.util.function.Consumer<T> onSuccess,
                                        java.util.function.Consumer<RuntimeException> onFailure) {
        String[] messages = new String[steps];
        for (int i = 0; i < steps; i++) {
            messages[i] = I18n.t("schedule.busy." + kind + "." + (i + 1));
        }
        String code = scheduleItems.stream().filter(value -> Objects.equals(value.id(), scheduleId))
                .map(ScheduleDto::code).filter(StringUtils::hasText).findFirst().orElse("");
        String title = (I18n.t("schedule.busy.title") + " " + code).trim();
        boolean started = background.submit(busyKey(scheduleId), title, messages, action, onSuccess, onFailure);
        if (!started) {
            AppNotifications.warning(title);
        }
        return started;
    }

    private void performWithProgress(Long scheduleId, String kind, int steps,
                                     java.util.function.Supplier<ResponseEntity<ScheduleDto>> action) {
        runInBackground(scheduleId, kind, steps, action,
                response -> AppNotifications.success(I18n.t("schedule.action.success")),
                failure -> {
                    if ("import".equals(kind)) {
                        ScheduleImportFailureDialog.explain(failure);
                    } else {
                        AppNotifications.error(I18n.t("schedule.action.failed"));
                    }
                });
    }

    private static String busyKey(Long scheduleId) {
        return "schedule:" + scheduleId;
    }

    private void perform(java.util.function.Supplier<ResponseEntity<ScheduleDto>> action) {
        try {
            action.get();
            refresh();
            AppNotifications.success(I18n.t("schedule.action.success"));
        } catch (RuntimeException exception) {
            log.error("Workforce schedule action failed", exception);
            AppNotifications.error(I18n.t("schedule.action.failed"));
        }
    }

    public String getPageTitle() {
        return I18n.t("schedule.view.title");
    }

    private record ReportMetric(String name, String value) {
    }

    private record ProductionRow(String line, LocalDate day, String shift, String statusKey,
                                 Long quantity, String reason) {
    }

    private record ProductionShift(Long id, String name) {
    }

    private record ProductionSlotKey(Long lineId, LocalDate day, Long shiftId) {
    }

    private record ScenarioJobOption(Long jobId, String label) {
    }

    private static final class EmployeeScheduleRow {
        private final Long employeeId;
        private final String label;
        private final Map<LocalDate, List<ScheduleAssignmentDto>> days = new HashMap<>();

        private EmployeeScheduleRow(ScheduleAssignmentDto assignment) {
            employeeId = assignment.employeeId();
            label = assignment.firstName() + " " + assignment.lastName();
        }

        private String label() {
            return label;
        }

        private void add(ScheduleAssignmentDto assignment) {
            days.computeIfAbsent(assignment.workDate(), ignored -> new ArrayList<>()).add(assignment);
        }

        private String text(LocalDate date) {
            return days.getOrDefault(date, List.of()).stream()
                    .sorted(Comparator.comparing(ScheduleAssignmentDto::startAt))
                    .map(value -> value.shiftName() + " · "
                            + Objects.toString(value.positionName(), value.machineName()))
                    .collect(Collectors.joining("\n"));
        }

        private String totalHours() {
            int minutes = days.values().stream().flatMap(List::stream)
                    .mapToInt(ScheduleAssignmentDto::paidMinutes).sum();
            return String.format(Locale.ROOT, "%.2f", minutes / 60.0);
        }
    }

    private record MachineShiftKey(LocalDate workDate, Long shiftTemplateId, Long machineId) {
    }

    private static final class MachineScheduleRow {
        private final LocalDate workDate;
        private final String shiftName;
        private final String machineName;
        private final List<ScheduleAssignmentDto> assignments = new ArrayList<>();

        private MachineScheduleRow(ScheduleAssignmentDto assignment) {
            workDate = assignment.workDate();
            shiftName = assignment.shiftName();
            machineName = assignment.machineName();
        }

        private void add(ScheduleAssignmentDto assignment) {
            assignments.add(assignment);
        }

        private String date() {
            return String.valueOf(workDate);
        }

        private String shift() {
            return Objects.toString(shiftName, "");
        }

        private String machine() {
            return Objects.toString(machineName, "");
        }

        private String teams() {
            return assignments.stream().map(ScheduleAssignmentDto::teamName)
                    .filter(Objects::nonNull).distinct().collect(Collectors.joining(", "));
        }

        private String operators() {
            return assignments.stream().map(value -> (Objects.toString(value.firstName(), "") + " "
                            + Objects.toString(value.lastName(), "")).trim())
                    .filter(value -> !value.isBlank()).distinct().collect(Collectors.joining(", "))
                    + " (" + assignments.stream().map(ScheduleAssignmentDto::employeeId).distinct().count() + ")";
        }

        private String timeRange() {
            ScheduleAssignmentDto first = assignments.stream()
                    .min(Comparator.comparing(ScheduleAssignmentDto::startAt)).orElseThrow();
            ScheduleAssignmentDto last = assignments.stream()
                    .max(Comparator.comparing(ScheduleAssignmentDto::endAt)).orElseThrow();
            return first.startAt() + " – " + last.endAt();
        }
    }

    private static final class PositionScheduleRow {
        private final String label;
        private final Map<LocalDate, List<ScheduleAssignmentDto>> days = new HashMap<>();

        private PositionScheduleRow(ScheduleAssignmentDto assignment) {
            label = assignment.positionName();
        }

        private String label() {
            return label;
        }

        private void add(ScheduleAssignmentDto assignment) {
            days.computeIfAbsent(assignment.workDate(), ignored -> new ArrayList<>()).add(assignment);
        }

        private String text(LocalDate date) {
            return days.getOrDefault(date, List.of()).stream()
                    .sorted(Comparator.comparing(ScheduleAssignmentDto::startAt))
                    .map(value -> value.firstName() + " " + value.lastName() + " · " + value.shiftName())
                    .collect(Collectors.joining("\n"));
        }
    }
}
