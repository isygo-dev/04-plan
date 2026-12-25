package eu.isygoit.ui.plan.workforce.views.schedules.dialog;

import com.vaadin.flow.component.grid.Grid;
import eu.isygoit.ui.plan.workforce.views.schedules.SchedulePaging;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.tabs.Tab;
import com.vaadin.flow.component.tabs.TabSheet;
import eu.isygoit.dto.data.ScheduleAssignmentDto;
import eu.isygoit.dto.data.ScheduleDto;
import eu.isygoit.dto.data.SchedulePublicationDto;
import eu.isygoit.dto.data.UserPreferenceDto;
import eu.isygoit.enums.ScheduleStatus;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.workforce.ScheduleFeignService;
import eu.isygoit.ui.plan.workforce.views.schedules.ScheduleGanttChart;
import eu.isygoit.ui.plan.workforce.views.schedules.ScheduleWidgets;
import eu.isygoit.ui.plan.workforce.views.common.dialog.WorkforceDetailsDialog;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceDialogLayout;
import org.springframework.http.ResponseEntity;

import java.time.DateTimeException;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;

/**
 * Read-only consultation of one published version of a schedule, as it was published (not as it is now): a notice,
 * the diagram and the assignment list. Nothing in this dialog can change the schedule.
 */
public final class SchedulePublishedVersionDialog extends WorkforceDetailsDialog {

    public SchedulePublishedVersionDialog(ScheduleFeignService service, ScheduleDto current, SchedulePublicationDto version) {
        super(I18n.t("schedule.version.title", String.valueOf(version.version())));
        addClassName("schedule-dialog--wide");
        applyWidth(WorkforceDialogLayout.WIDTH_L);
        ScheduleDto view = readOnlySchedule(current, version);
        Div body = ScheduleWidgets.box("schedule-main");
        body.add(ScheduleWidgets.callout(VaadinIcon.LOCK, "info", I18n.t("schedule.version.readOnly",
                String.valueOf(version.version()), Objects.toString(version.publishedAt(), ""),
                version.comment() == null || version.comment().isBlank() ? "" : " « " + version.comment() + " »")));
        TabSheet tabs = new TabSheet();
        tabs.addClassName("schedule-tabs");
        if (!view.assignments().isEmpty()) {
            tabs.add(new Tab(new Span(I18n.t("schedule.tab.gantt"))), new ScheduleGanttChart(view,
                    () -> {
                        ResponseEntity<UserPreferenceDto> response = service.myGanttPreferences();
                        return response == null || response.getBody() == null ? null : response.getBody().value();
                    },
                    value -> service.saveMyGanttPreferences(new UserPreferenceDto(value))));
        }
        tabs.add(new Tab(new Span(I18n.t("schedule.tab.assignments"))), assignmentGrid(view));
        body.add(tabs);
        add(body);
    }

    /**
     * The schedule as it was when this version was published: same identity, period and time zone, the assignments
     * of the version, and none of the working data (findings, scenarios) of the current state.
     */
    static ScheduleDto readOnlySchedule(ScheduleDto current, SchedulePublicationDto version) {
        return new ScheduleDto(current.id(), current.code(), current.siteId(), current.siteName(), current.ruleSetId(),
                current.ruleSetName(), current.startDate(), current.endDate(), ScheduleStatus.PUBLISHED,
                current.engine(), current.maxTimeSeconds(), current.seed(), current.planJobId(),
                current.planJobStatus(), List.of(), version.assignments(), List.of(), current.allowUncoveredNeeds(),
                current.siteTimezone(), current.breakLoadMode(), current.breakCoveragePolicy(),
                current.breakStaggerWindowMinutes(), current.breakMinPresentPercent());
    }

    private static Grid<ScheduleAssignmentDto> assignmentGrid(ScheduleDto view) {
        DateTimeFormatter hours = DateTimeFormatter.ofPattern("HH:mm").withZone(zone(view));
        Grid<ScheduleAssignmentDto> grid = new Grid<>(ScheduleAssignmentDto.class, false);
        grid.addClassNames("schedule-grid", "schedule-grid--dialog");
        grid.addColumn(ScheduleAssignmentDto::workDate).setHeader(I18n.t("schedule.assignment.date"))
                .setAutoWidth(true).setSortable(true);
        grid.addColumn(value -> (Objects.toString(value.firstName(), "") + " "
                        + Objects.toString(value.lastName(), "")).trim())
                .setHeader(I18n.t("schedule.grid.employee")).setAutoWidth(true).setSortable(true);
        grid.addColumn(value -> Objects.toString(value.machineName(), Objects.toString(value.positionName(), "")))
                .setHeader(I18n.t("schedule.assignment.machine")).setAutoWidth(true);
        grid.addColumn(value -> Objects.toString(value.teamName(), "")).setHeader(I18n.t("schedule.assignment.team"))
                .setAutoWidth(true);
        grid.addColumn(value -> Objects.toString(value.shiftName(), "")).setHeader(I18n.t("schedule.assignment.shift"))
                .setAutoWidth(true);
        grid.addColumn(value -> hours.format(value.startAt()) + " – " + hours.format(value.endAt()))
                .setHeader(I18n.t("schedule.assignment.time")).setAutoWidth(true);
        SchedulePaging.paginate(grid, view.assignments());
        return grid;
    }

    private static ZoneId zone(ScheduleDto view) {
        try {
            return view.siteTimezone() == null ? ZoneId.systemDefault() : ZoneId.of(view.siteTimezone());
        } catch (DateTimeException exception) {
            return ZoneId.systemDefault();
        }
    }
}
