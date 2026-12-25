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
import eu.isygoit.dto.common.PaginatedResponseDto;
import eu.isygoit.dto.data.ScheduleAssignmentDto;
import eu.isygoit.dto.data.SchedulePublicationDto;
import eu.isygoit.dto.data.UserPreferenceDto;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.workforce.ScheduleArchiveFeignService;
import eu.isygoit.plan.feign.workforce.ScheduleFeignService;
import eu.isygoit.ui.common.component.PageHeader;
import eu.isygoit.ui.common.filters.FilterBar;
import eu.isygoit.ui.plan.workforce.layout.WorkforceMainLayout;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceCriteriaSupport;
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
    private final FilterBar filterBar;
    private final Button previousPage = new Button(VaadinIcon.CHEVRON_LEFT.create());
    private final Button nextPage = new Button(VaadinIcon.CHEVRON_RIGHT.create());
    private final Span pageLabel = new Span();
    private final Div detail = new Div();
    private final Span archiveCount = new Span();
    private List<ScheduleArchiveSummaryDto> items = new ArrayList<>();
    private Long selectedId;
    private String criteria = "";
    private int page;
    private int totalPages = 1;
    private static final int PAGE_SIZE = 20;

    @Autowired
    public ScheduleArchiveView(ScheduleArchiveFeignService archives, ScheduleFeignService schedules) {
        this.archives = archives;
        this.schedules = schedules;
        addClassNames("management-view", "administration-view", "schedule-view");
        filterBar = new FilterBar(WorkforceCriteriaSupport.fetchMetadata(archives::getAnnotatedCriteria));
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
        Button refresh = new Button(I18n.t("schedule.view.refresh"), VaadinIcon.REFRESH.create(),
                event -> refresh());
        refresh.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
        add(new PageHeader("schedule.archive.view.title", "schedule.archive.view.subtitle").withAction(refresh));

        Span sidebarTitle = new Span(I18n.t("schedule.archive.view.sidebar"));
        sidebarTitle.addClassName("schedule-sidebar__title");
        archiveCount.addClassName("schedule-tab__count");
        Div sidebarHeader = ScheduleWidgets.box("schedule-sidebar__header");
        sidebarHeader.add(sidebarTitle, archiveCount);
        Div sidebarList = ScheduleWidgets.box("schedule-sidebar__list");
        sidebarList.add(archiveList, pagination);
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
        toolbar.addClassName("schedule-toolbar--no-site");
        toolbar.add(toggleList, filterBar);
        add(toolbar, workspace);
        refresh();
    }

    private void refresh() {
        try {
            ResponseEntity<PaginatedResponseDto<ScheduleArchiveSummaryDto>> response =
                    archives.findAllFilteredByCriteria(criteria, page, PAGE_SIZE);
            PaginatedResponseDto<ScheduleArchiveSummaryDto> result = response == null ? null : response.getBody();
            items = result == null || result.getContent() == null ? new ArrayList<>()
                    : new ArrayList<>(result.getContent());
            totalPages = result == null ? 1 : Math.max(1, result.getTotalPages());
            if (page >= totalPages) {
                page = totalPages - 1;
            }
            archiveCount.setText(String.valueOf(result == null ? 0 : result.getTotalElements()));
            updatePagination();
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

    private void updatePagination() {
        previousPage.setEnabled(page > 0);
        nextPage.setEnabled(page + 1 < totalPages);
        pageLabel.setText((page + 1) + " / " + totalPages);
        previousPage.getParent().ifPresent(pagination -> pagination.setVisible(totalPages > 1));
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
