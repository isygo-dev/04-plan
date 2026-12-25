package eu.isygoit.ui.plan.workforce.views.events;

import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.spring.annotation.RouteScope;
import com.vaadin.flow.spring.annotation.SpringComponent;
import com.vaadin.flow.component.textfield.IntegerField;
import eu.isygoit.dto.data.ProductionEventDto;
import eu.isygoit.dto.data.ScheduleMetricsDto;
import eu.isygoit.dto.data.ScheduleProductionOrderMetricDto;
import eu.isygoit.dto.data.ScheduleDto;
import eu.isygoit.dto.common.PaginatedResponseDto;
import eu.isygoit.enums.ProductionEventStatus;
import eu.isygoit.enums.ProductionEventType;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.aps.ApsProductionModelFeignService;
import eu.isygoit.plan.feign.workforce.EmployeeFeignService;
import eu.isygoit.plan.feign.workforce.MachineFeignService;
import eu.isygoit.plan.feign.workforce.ProductionEventFeignService;
import eu.isygoit.plan.feign.workforce.ScheduleFeignService;
import eu.isygoit.plan.feign.workforce.TeamFeignService;
import eu.isygoit.ui.common.component.PageHeader;
import eu.isygoit.ui.common.filters.FilterBar;
import eu.isygoit.ui.common.notification.AppNotifications;
import eu.isygoit.ui.plan.workforce.layout.WorkforceMainLayout;
import eu.isygoit.ui.plan.workforce.views.common.BackgroundActions;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceListCard;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceCriteriaSupport;
import eu.isygoit.ui.plan.workforce.views.events.dialog.ProductionScenarioBatchDialog;
import jakarta.annotation.security.PermitAll;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

@Slf4j
@SpringComponent
@RouteScope
@Route(value = "workforce/events", layout = WorkforceMainLayout.class)
@PermitAll
public class ProductionEventView extends Div {

    private final ScheduleFeignService schedules;
    private final ProductionEventFeignService events;
    private final EmployeeFeignService employees;
    private final MachineFeignService machines;
    private final TeamFeignService teams;
    private final ApsProductionModelFeignService productionModels;
    private final ComboBox<ScheduleDto> schedule = new ComboBox<>(I18n.t("production.event.field.schedule"));
    private final Div eventCards = WorkforceListCard.collection();
    private final FilterBar filterBar;
    private final Button previousPage = new Button(VaadinIcon.CHEVRON_LEFT.create());
    private final Button nextPage = new Button(VaadinIcon.CHEVRON_RIGHT.create());
    private final Span pageLabel = new Span();
    private final Div simulationResults = new Div();
    private List<ProductionEventDto> loadedEvents = List.of();
    private String criteria = "";
    private int page;
    private int totalPages = 1;
    private static final int PAGE_SIZE = 20;
    private Long pendingScenarioScheduleId;
    private Integer pendingScenarioTimeLimit;
    private final BackgroundActions background;
    private com.vaadin.flow.shared.Registration pollRegistration;
    private long lastJobRefresh;

    public ProductionEventView(ScheduleFeignService schedules, ProductionEventFeignService events,
                               EmployeeFeignService employees, MachineFeignService machines, TeamFeignService teams,
                               ApsProductionModelFeignService productionModels, BackgroundActions background) {
        this.background = background;
        this.schedules = schedules;
        this.events = events;
        this.employees = employees;
        this.machines = machines;
        this.teams = teams;
        this.productionModels = productionModels;
        addClassNames("management-view", "administration-view", "production-event-view");
        filterBar = new FilterBar(WorkforceCriteriaSupport.fetchMetadata(events::getAnnotatedCriteria),
                List.of(), java.util.Map.of(
                "type", ProductionEventType.class,
                "status", ProductionEventStatus.class));
        filterBar.setEnumLabelPrefix("type", "production.event.type");
        filterBar.setEnumLabelPrefix("status", "production.event.status");
        filterBar.addClassName("management-filter-bar");
        filterBar.setOnApply(value -> {
            criteria = value;
            page = 0;
            refreshEvents();
        });
        filterBar.setOnClear(() -> {
            criteria = "";
            page = 0;
            refreshEvents();
        });
        Button create = new Button(I18n.t("production.event.action.report"), VaadinIcon.PLUS.create(),
                click -> createEvent());
        create.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        Button refresh = new Button(I18n.t("schedule.view.refresh"), VaadinIcon.REFRESH.create(),
                click -> refreshEvents());
        add(new PageHeader("plan.workforce.nav.events", "production.event.view.subtitle")
                .withAction(new Div(create, refresh)));
        Div eventZone = new Div();
        eventZone.addClassName("production-event-view__events");
        previousPage.addClickListener(event -> {
            if (page > 0) {
                page--;
                refreshEvents();
            }
        });
        nextPage.addClickListener(event -> {
            if (page + 1 < totalPages) {
                page++;
                refreshEvents();
            }
        });
        Div pagination = new Div(previousPage, pageLabel, nextPage);
        pagination.addClassName("workforce-pagination");
        eventZone.add(new H3(I18n.t("production.event.events.title")), filterBar, eventCards, pagination);
        simulationResults.addClassName("production-event-view__results");
        schedule.setWidthFull();
        schedule.setItemLabelGenerator(value -> value.code() + " · " + value.siteName()
                + " · " + value.startDate() + " – " + value.endDate());
        schedule.addValueChangeListener(event -> {
            page = 0;
            refreshEvents();
        });
        add(schedule, eventZone, simulationResults);
        loadSchedules();
    }

    @Override
    protected void onAttach(AttachEvent event) {
        super.onAttach(event);
        pollRegistration = event.getUI().addPollListener(poll -> {
            Long scheduleId = pendingScenarioScheduleId;
            if (scheduleId == null || System.currentTimeMillis() - lastJobRefresh < 5000) {
                return;
            }
            lastJobRefresh = System.currentTimeMillis();
            background.submit("event-job:" + scheduleId, null, new String[0],
                    () -> schedules.refreshJob(scheduleId),
                    response -> {
                        if (getUI().isPresent()) {
                            refreshEvents();
                        }
                    },
                    failure -> log.warn("Failed to refresh replan job for schedule {}; the next poll will retry",
                            scheduleId, failure));
        });
        background.viewPollInterval(event.getUI(), pendingScenarioScheduleId == null ? -1 : 5000);
    }

    @Override
    protected void onDetach(com.vaadin.flow.component.DetachEvent event) {
        if (pollRegistration != null) {
            pollRegistration.remove();
        }
        background.viewPollInterval(event.getUI(), -1);
        super.onDetach(event);
    }

    private WorkforceListCard eventCard(ProductionEventDto event) {
        String type = event.getType() == null ? "" : I18n.t("production.event.type."
                + event.getType().name().toLowerCase(Locale.ROOT));
        WorkforceListCard card = new WorkforceListCard(type)
                .addDetail(VaadinIcon.CLOCK, I18n.t("production.event.field.occurredAt"),
                        Objects.toString(event.getOccurredAt(), ""))
                .addDetail(VaadinIcon.INFO_CIRCLE, I18n.t("production.event.field.summary"),
                        eventSummary(event));
        if (event.getType() != null) {
            var icon = eventIcon(event.getType()).create();
            icon.getElement().setAttribute("title", type);
            icon.getElement().setAttribute("aria-label", type);
            card.addTag(icon);
        }
        if (event.getStatus() != null) {
            card.addTag(WorkforceListCard.badge(I18n.t("production.event.status."
                            + event.getStatus().name().toLowerCase(Locale.ROOT)),
                    event.getStatus() == ProductionEventStatus.APPLIED
                            ? WorkforceListCard.Tone.SUCCESS : WorkforceListCard.Tone.WARNING));
        }
        if (event.getStatus() == ProductionEventStatus.REPORTED) {
            Button apply = new Button(I18n.t("production.event.action.replan"), VaadinIcon.PLAY.create());
            apply.addThemeVariants(ButtonVariant.LUMO_PRIMARY, ButtonVariant.LUMO_SMALL);
            apply.addClickListener(click -> confirmApply(event));
            card.addActions(apply);
        }
        return card;
    }

    private static VaadinIcon eventIcon(ProductionEventType type) {
        return switch (type) {
            case EMPLOYEE_ABSENCE -> VaadinIcon.USER;
            case MACHINE_BREAKDOWN, UNEXPECTED_MAINTENANCE -> VaadinIcon.TOOLS;
            case SUPPLIER_DELAY -> VaadinIcon.CLOCK;
            case URGENT_ORDER -> VaadinIcon.PAPERPLANE;
            case QUALITY_DEFECT -> VaadinIcon.WARNING;
            case TARGET_MISSED -> VaadinIcon.CHECK;
            case TEAM_UNAVAILABLE -> VaadinIcon.USERS;
        };
    }

    private String eventSummary(ProductionEventDto event) {
        if (event.getComment() != null && !event.getComment().isBlank()) {
            return event.getComment();
        }
        return I18n.t("production.event.summary.default");
    }

    private void loadSchedules() {
        try {
            ResponseEntity<List<ScheduleDto>> response = schedules.list();
            List<ScheduleDto> available = response == null || response.getBody() == null ? List.of()
                    : response.getBody().stream().filter(ScheduleDto::includeProduction).toList();
            schedule.setItems(available);
            if (!available.isEmpty()) {
                schedule.setValue(available.get(0));
            }
        } catch (RuntimeException exception) {
            AppNotifications.error(I18n.t("production.event.error.load"));
        }
    }

    private void refreshEvents() {
        ScheduleDto selected = schedule.getValue();
        eventCards.removeAll();
        if (selected == null) {
            loadedEvents = List.of();
            totalPages = 1;
            updatePagination();
            eventCards.add(WorkforceListCard.state(VaadinIcon.INFO_CIRCLE_O,
                    I18n.t("production.event.empty.title"), I18n.t("production.event.empty.description"), false));
            refreshSimulationResults(null);
            return;
        }
        try {
            ResponseEntity<PaginatedResponseDto<ProductionEventDto>> response =
                    events.findByScheduleFiltered(selected.id(), criteria, page, PAGE_SIZE);
            PaginatedResponseDto<ProductionEventDto> result = response == null ? null : response.getBody();
            List<ProductionEventDto> items = result == null || result.getContent() == null
                    ? List.of() : result.getContent();
            totalPages = result == null ? 1 : Math.max(1, result.getTotalPages());
            if (page >= totalPages) {
                page = totalPages - 1;
            }
            updatePagination();
            loadedEvents = items;
            if (items.isEmpty()) {
                eventCards.add(WorkforceListCard.state(VaadinIcon.INFO_CIRCLE_O,
                        I18n.t("production.event.empty.title"), I18n.t("production.event.empty.description"), false));
            } else {
                items.forEach(item -> eventCards.add(eventCard(item)));
            }
        } catch (RuntimeException exception) {
            loadedEvents = List.of();
            log.error("Failed to load production events for schedule {}", selected.id(), exception);
            AppNotifications.error(I18n.t("production.event.error.load"));
            eventCards.add(WorkforceListCard.state(VaadinIcon.WARNING,
                    I18n.t("production.event.error.load"), I18n.t("workforce.common.error.retry"), true));
        }
        refreshSimulationResults(selected);
    }

    private void updatePagination() {
        previousPage.setEnabled(page > 0);
        nextPage.setEnabled(page + 1 < totalPages);
        pageLabel.setText((page + 1) + " / " + totalPages);
    }

    private void refreshSimulationResults(ScheduleDto selected) {
        simulationResults.removeAll();
        simulationResults.add(new H3(I18n.t("production.event.result.title")));
        if (selected == null) {
            simulationResults.add(WorkforceListCard.state(VaadinIcon.INFO_CIRCLE_O,
                    I18n.t("production.event.empty.title"), I18n.t("production.event.result.selectSchedule"), false));
            return;
        }
        try {
            ResponseEntity<ScheduleDto> scheduleResponse = schedules.get(selected.id());
            ScheduleDto current = scheduleResponse == null ? null : scheduleResponse.getBody();
            if (current == null) {
                throw new IllegalStateException("Workforce returned no schedule status.");
            }
            simulationResults.add(new Span(I18n.t("production.event.result.scheduleStatus",
                    current.status() == null ? "—"
                            : I18n.t("schedule.status." + current.status().name().toLowerCase(Locale.ROOT)))),
                    new Span(I18n.t("production.event.result.jobStatus",
                            eu.isygoit.ui.plan.workforce.views.common.WorkforceEnumTag
                                    .jobStatus(current.planJobStatus()))));
            handlePendingScenarios(current);
            if (current.status() != eu.isygoit.enums.ScheduleStatus.GENERATED
                    && current.status() != eu.isygoit.enums.ScheduleStatus.VALIDATED
                    && current.status() != eu.isygoit.enums.ScheduleStatus.PUBLISHED) {
                simulationResults.add(new Span(I18n.t("production.event.result.waiting")));
                return;
            }
            ResponseEntity<ScheduleMetricsDto> metricsResponse = schedules.metrics(current.id());
            ScheduleMetricsDto metrics = metricsResponse == null ? null : metricsResponse.getBody();
            if (metrics == null) {
                throw new IllegalStateException("Workforce returned no schedule metrics.");
            }
            long lateOrders = metrics.productionOrders().stream()
                    .filter(ScheduleProductionOrderMetricDto::late).count();
            long accumulatedDelay = metrics.productionOrders().stream()
                    .map(ScheduleProductionOrderMetricDto::lateDays)
                    .filter(Objects::nonNull).mapToLong(Long::longValue).sum();
            simulationResults.add(new Span(I18n.t("production.event.result.cost",
                            String.format(Locale.ROOT, "%.2f", metrics.estimatedCost()))),
                    new Span(I18n.t("production.event.result.lateOrders", String.valueOf(lateOrders))),
                    new Span(I18n.t("production.event.result.delayDays", String.valueOf(accumulatedDelay))));
            if (loadedEvents.stream().anyMatch(value -> value.getStatus() == ProductionEventStatus.APPLIED)) {
                Button scenarios = new Button(I18n.t("production.event.action.scenarios"),
                        VaadinIcon.COPY.create());
                scenarios.addClickListener(click -> new ProductionScenarioBatchDialog(
                        current, schedules, background, this::refreshEvents).open());
                simulationResults.add(scenarios);
            }
        } catch (RuntimeException exception) {
            log.error("Failed to load simulation results for schedule {}", selected.id(), exception);
            simulationResults.add(WorkforceListCard.state(VaadinIcon.WARNING,
                    I18n.t("production.event.result.error"), I18n.t("workforce.common.error.retry"), true));
        }
    }

    private void createEvent() {
        if (schedule.getValue() == null) {
            AppNotifications.error(I18n.t("production.event.error.schedule"));
            return;
        }
        new ProductionEventDialog(schedule.getValue(), events, employees, machines, teams, productionModels,
                this::refreshEvents).open();
    }

    private void confirmApply(ProductionEventDto event) {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle(I18n.t("production.event.confirm.title"));
        Checkbox proposeScenarios = new Checkbox(I18n.t("production.event.confirm.scenarios"));
        IntegerField timeLimit = new IntegerField(I18n.t("production.event.scenarios.timeLimit"));
        timeLimit.setMin(1);
        timeLimit.setMax(3600);
        timeLimit.setValue(60);
        timeLimit.setVisible(false);
        proposeScenarios.addValueChangeListener(change -> timeLimit.setVisible(Boolean.TRUE.equals(change.getValue())));
        dialog.add(new VerticalLayout(
                new Span(I18n.t("production.event.confirm.message")),
                new Span(I18n.t("production.event.confirm.preserve")),
                proposeScenarios,
                timeLimit));
        Button cancel = new Button(I18n.t("common.action.cancel"), click -> dialog.close());
        Button confirm = new Button(I18n.t("production.event.action.replan"), click -> {
            if (Boolean.TRUE.equals(proposeScenarios.getValue())
                    && (timeLimit.getValue() == null || timeLimit.getValue() < 1 || timeLimit.getValue() > 3600)) {
                AppNotifications.warning(I18n.t("production.event.scenarios.timeLimit"));
                return;
            }
            Long scenarioScheduleId = Boolean.TRUE.equals(proposeScenarios.getValue())
                    ? schedule.getValue().id() : null;
            Integer scenarioTimeLimit = scenarioScheduleId == null ? null : timeLimit.getValue();
            boolean started = background.submit("event:" + event.getId(), I18n.t("schedule.busy.title"),
                    new String[0], () -> events.apply(event.getId()), response -> {
                        pendingScenarioScheduleId = scenarioScheduleId;
                        pendingScenarioTimeLimit = scenarioTimeLimit;
                        AppNotifications.success(I18n.t("production.event.success.applied"));
                        if (getUI().isPresent()) {
                            schedule.setEnabled(scenarioScheduleId == null);
                            getUI().ifPresent(ui -> background.viewPollInterval(ui,
                                    scenarioScheduleId == null ? -1 : 5000));
                            refreshEvents();
                        }
                    }, exception -> AppNotifications.error(
                            I18n.t("production.event.error.apply",
                                    eu.isygoit.ui.plan.workforce.views.common.ServiceErrors.message(exception))));
            if (started) {
                dialog.close();
            }
        });
        confirm.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        dialog.getFooter().add(cancel, confirm);
        dialog.open();
    }

    private void handlePendingScenarios(ScheduleDto current) {
        if (pendingScenarioScheduleId == null
                || !Objects.equals(pendingScenarioScheduleId, current.id())) {
            return;
        }
        if (current.status() == eu.isygoit.enums.ScheduleStatus.GENERATING) {
            return;
        }
        Integer timeLimit = pendingScenarioTimeLimit;
        pendingScenarioScheduleId = null;
        pendingScenarioTimeLimit = null;
        schedule.setEnabled(true);
        getUI().ifPresent(ui -> background.viewPollInterval(ui, -1));
        if (!"SUCCEEDED".equalsIgnoreCase(Objects.toString(current.planJobStatus(), ""))) {
            AppNotifications.warning(I18n.t("production.event.scenarios.replanFailed"));
            return;
        }
        new ProductionScenarioBatchDialog(current, schedules, background, this::refreshEvents, timeLimit == null ? 60 : timeLimit)
                .open();
    }
}
