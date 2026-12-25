package eu.isygoit.ui.plan.workforce.views.schedules;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.tabs.Tab;
import com.vaadin.flow.component.tabs.TabSheet;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.spring.annotation.RouteScope;
import com.vaadin.flow.spring.annotation.SpringComponent;
import eu.isygoit.dto.data.ScheduleArchiveDto;
import eu.isygoit.dto.data.ScheduleArchiveSummaryDto;
import eu.isygoit.dto.data.ScheduleAssignmentDto;
import eu.isygoit.dto.data.SchedulePublicationDto;
import eu.isygoit.dto.data.UserPreferenceDto;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.workforce.ScheduleArchiveFeignService;
import eu.isygoit.plan.feign.workforce.ScheduleFeignService;
import eu.isygoit.ui.common.component.PageHeader;
import eu.isygoit.ui.plan.workforce.layout.WorkforceMainLayout;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceListCard;
import jakarta.annotation.security.PermitAll;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;

import java.time.DateTimeException;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Read-only consultation of the schedules that were archived after publication: the list of archives and, for the
 * selected one, its identity, publication history, diagram and assignments as they were when it was archived.
 */
@SpringComponent
@RouteScope
@Route(value = "workforce/schedule-archives", layout = WorkforceMainLayout.class)
@PermitAll
@Slf4j
public class ScheduleArchiveView extends Div {
    private final ScheduleArchiveFeignService archives;
    private final ScheduleFeignService schedules;
    private final Div archiveList = WorkforceListCard.collection();
    private final Div detail = new Div();
    private List<ScheduleArchiveSummaryDto> items = new ArrayList<>();
    private Long selectedId;

    @Autowired
    public ScheduleArchiveView(ScheduleArchiveFeignService archives, ScheduleFeignService schedules) {
        this.archives = archives;
        this.schedules = schedules;
        addClassNames("management-view", "administration-view", "schedule-view");
        Button refresh = new Button(I18n.t("schedule.view.refresh"), VaadinIcon.REFRESH.create(),
                event -> refresh());
        refresh.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
        add(new PageHeader("schedule.archive.view.title", "schedule.archive.view.subtitle").withAction(refresh));

        Span sidebarTitle = new Span(I18n.t("schedule.archive.view.sidebar"));
        sidebarTitle.addClassName("schedule-sidebar__title");
        Div sidebarList = ScheduleWidgets.box("schedule-sidebar__list");
        sidebarList.add(archiveList);
        Div sidebar = ScheduleWidgets.box("schedule-sidebar");
        sidebar.add(sidebarTitle, sidebarList);
        detail.addClassName("schedule-main");
        Div workspace = ScheduleWidgets.box("schedule-workspace");
        workspace.add(sidebar, detail);
        add(workspace);
        refresh();
    }

    private void refresh() {
        try {
            ResponseEntity<List<ScheduleArchiveSummaryDto>> response = archives.list();
            items = response == null || response.getBody() == null ? new ArrayList<>()
                    : new ArrayList<>(response.getBody());
            if (selectedId != null && items.stream().noneMatch(value -> Objects.equals(value.id(), selectedId))) {
                selectedId = null;
            }
            renderList();
            if (selectedId == null) {
                detail.removeAll();
                detail.add(WorkforceListCard.state(VaadinIcon.ARCHIVE, I18n.t("schedule.archive.select.title"),
                        I18n.t("schedule.archive.select.description"), false));
            } else {
                show(selectedId);
            }
        } catch (RuntimeException exception) {
            log.error("Failed to load archived Workforce schedules", exception);
            items = new ArrayList<>();
            archiveList.removeAll();
            detail.removeAll();
            archiveList.add(WorkforceListCard.state(VaadinIcon.WARNING, I18n.t("schedule.archive.error"),
                    I18n.t("workforce.common.error.retry"), true));
        }
    }

    private void renderList() {
        archiveList.removeAll();
        if (items.isEmpty()) {
            archiveList.add(WorkforceListCard.state(VaadinIcon.ARCHIVE, I18n.t("schedule.archive.empty.title"),
                    I18n.t("schedule.archive.empty.description"), false));
            return;
        }
        for (ScheduleArchiveSummaryDto archive : items) {
            WorkforceListCard card = new WorkforceListCard(archive.scheduleCode())
                    .addDetail(VaadinIcon.MAP_MARKER, I18n.t("schedule.field.site"), archive.siteName())
                    .addDetail(VaadinIcon.CALENDAR, I18n.t("schedule.field.period"),
                            archive.startDate() + " – " + archive.endDate())
                    .addDetail(VaadinIcon.ARCHIVE, I18n.t("schedule.archive.archivedOn"),
                            Objects.toString(archive.archivedAt(), ""));
            boolean selected = Objects.equals(selectedId, archive.id());
            if (selected) {
                card.addClassName("workforce-list-card--selected");
            }
            archiveList.add(WorkforceListCard.selectButton(card, () -> {
                selectedId = archive.id();
                renderList();
                show(archive.id());
            }, selected));
        }
    }

    private void show(Long id) {
        detail.removeAll();
        try {
            ResponseEntity<ScheduleArchiveDto> response = archives.get(id);
            if (response == null || response.getBody() == null) {
                throw new IllegalStateException("The archive returned no content.");
            }
            ScheduleArchiveDto archive = response.getBody();
            detail.add(hero(archive), content(archive));
        } catch (RuntimeException exception) {
            log.error("Failed to load archived Workforce schedule {}", id, exception);
            detail.add(WorkforceListCard.state(VaadinIcon.WARNING, I18n.t("schedule.archive.error"),
                    I18n.t("workforce.common.error.retry"), true));
        }
    }

    private Component hero(ScheduleArchiveDto archive) {
        ScheduleArchiveSummaryDto summary = archive.summary();
        H2 heading = new H2(summary.scheduleCode());
        heading.addClassName("schedule-hero__title");
        Span pill = new Span(I18n.t("schedule.archive.status"));
        pill.addClassNames("schedule-status", "schedule-status--archived");
        Div top = ScheduleWidgets.box("schedule-hero__top");
        top.add(heading, pill);
        Div meta = ScheduleWidgets.box("schedule-hero__meta");
        meta.add(ScheduleWidgets.metaItem(VaadinIcon.MAP_MARKER, Objects.toString(summary.siteName(), "—")),
                ScheduleWidgets.metaItem(VaadinIcon.CALENDAR, summary.startDate() + " – " + summary.endDate()),
                ScheduleWidgets.metaItem(VaadinIcon.SLIDERS, Objects.toString(summary.ruleSetName(), "—")),
                ScheduleWidgets.metaItem(VaadinIcon.USERS,
                        I18n.t("schedule.archive.assignments", String.valueOf(summary.assignmentCount()))),
                ScheduleWidgets.metaItem(VaadinIcon.ARCHIVE, I18n.t("schedule.archive.archivedBy",
                        Objects.toString(summary.archivedAt(), ""), Objects.toString(summary.archivedBy(), "—"))));
        if (summary.publicationVersion() != null) {
            meta.add(ScheduleWidgets.metaItem(VaadinIcon.PAPERPLANE,
                    I18n.t("schedule.archive.publicationVersion", String.valueOf(summary.publicationVersion()))));
        }
        Div hero = ScheduleWidgets.box("schedule-hero");
        hero.add(top, meta);
        return hero;
    }

    private Component content(ScheduleArchiveDto archive) {
        TabSheet tabs = new TabSheet();
        tabs.addClassName("schedule-tabs");
        if (!archive.schedule().assignments().isEmpty()) {
            tabs.add(new Tab(new Span(I18n.t("schedule.tab.gantt"))), ScheduleWidgets.panel(
                    I18n.t("schedule.section.gantt"), null, new ScheduleGanttChart(archive.schedule(),
                            () -> {
                                ResponseEntity<UserPreferenceDto> response = schedules.myGanttPreferences();
                                return response == null || response.getBody() == null
                                        ? null : response.getBody().value();
                            },
                            value -> schedules.saveMyGanttPreferences(new UserPreferenceDto(value)))));
        }
        tabs.add(new Tab(new Span(I18n.t("schedule.tab.assignments"))), ScheduleWidgets.panel(
                I18n.t("schedule.tab.assignments"), null, assignmentGrid(archive)));
        if (!archive.publications().isEmpty()) {
            tabs.add(new Tab(new Span(I18n.t("schedule.archive.publications"))), ScheduleWidgets.panel(
                    I18n.t("schedule.archive.publications"), null, publicationGrid(archive)));
        }
        return tabs;
    }

    private Grid<ScheduleAssignmentDto> assignmentGrid(ScheduleArchiveDto archive) {
        DateTimeFormatter hours = DateTimeFormatter.ofPattern("HH:mm").withZone(zone(archive));
        Grid<ScheduleAssignmentDto> grid = new Grid<>(ScheduleAssignmentDto.class, false);
        grid.addClassName("schedule-grid");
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
        SchedulePaging.paginate(grid, archive.schedule().assignments());
        return grid;
    }

    private Grid<SchedulePublicationDto> publicationGrid(ScheduleArchiveDto archive) {
        Grid<SchedulePublicationDto> grid = new Grid<>(SchedulePublicationDto.class, false);
        grid.addClassName("schedule-grid");
        grid.addColumn(SchedulePublicationDto::version).setHeader(I18n.t("schedule.publication.version"))
                .setAutoWidth(true);
        grid.addColumn(SchedulePublicationDto::publishedAt).setHeader(I18n.t("schedule.publication.date"))
                .setAutoWidth(true);
        grid.addColumn(value -> Objects.toString(value.comment(), "")).setHeader(I18n.t("schedule.publication.comment"))
                .setFlexGrow(2);
        grid.addColumn(SchedulePublicationDto::assignmentCount).setHeader(I18n.t("schedule.archive.col.assignments"))
                .setAutoWidth(true);
        SchedulePaging.paginate(grid, archive.publications());
        return grid;
    }

    private static ZoneId zone(ScheduleArchiveDto archive) {
        try {
            String timezone = archive.schedule().siteTimezone();
            return timezone == null ? ZoneId.systemDefault() : ZoneId.of(timezone);
        } catch (DateTimeException exception) {
            return ZoneId.systemDefault();
        }
    }
}
