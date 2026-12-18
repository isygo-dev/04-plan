package eu.isygoit.ui.plan.workforce.views.schedules;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.server.StreamResource;
import com.vaadin.flow.spring.annotation.RouteScope;
import com.vaadin.flow.spring.annotation.SpringComponent;
import eu.isygoit.dto.data.MyScheduleDto;
import eu.isygoit.dto.data.ScheduleAssignmentDto;
import eu.isygoit.dto.data.SchedulePublicationNotificationDto;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.workforce.ScheduleFeignService;
import eu.isygoit.ui.common.component.PageHeader;
import eu.isygoit.ui.common.notification.AppNotifications;
import eu.isygoit.ui.plan.workforce.layout.WorkforceMainLayout;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceCardActions;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceListCard;
import jakarta.annotation.security.PermitAll;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;

import java.io.ByteArrayInputStream;
import java.util.List;
import java.util.Objects;

@SpringComponent
@RouteScope
@Route(value = "workforce/my-schedule", layout = WorkforceMainLayout.class)
@PermitAll
@Slf4j
public class MyScheduleView extends VerticalLayout {

    private final ScheduleFeignService service;
    private final Div schedules = WorkforceListCard.collection();
    private final Div assignments = WorkforceListCard.collection();
    private final Div notifications = WorkforceListCard.collection();
    private List<MyScheduleDto> scheduleItems = List.of();
    private Object selectedScheduleId;

    @Autowired
    public MyScheduleView(ScheduleFeignService service) {
        this.service = service;
        setSizeFull();
        setPadding(false);
        setSpacing(false);
        addClassName("management-view");
        addClassName("administration-view");

        StreamResource calendar = new StreamResource("my-workforce-schedule.ics", () -> {
            ResponseEntity<byte[]> response = service.exportMyCalendar();
            if (response == null || response.getBody() == null) {
                throw new IllegalStateException("The schedule calendar export returned no content.");
            }
            return new ByteArrayInputStream(response.getBody());
        });
        Anchor export = new Anchor(calendar, I18n.t("schedule.mine.export"));
        export.getElement().setAttribute("download", true);
        Button refresh = new Button(I18n.t("schedule.view.refresh"), VaadinIcon.REFRESH.create(),
                event -> refresh());
        refresh.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
        HorizontalLayout headerActions = new HorizontalLayout(refresh, export);
        headerActions.setAlignItems(Alignment.CENTER);
        add(new PageHeader("schedule.mine.title", "schedule.mine.subtitle").withAction(headerActions));

        VerticalLayout panel = new VerticalLayout(
                new H3(I18n.t("schedule.mine.schedules")), schedules,
                new H3(I18n.t("schedule.mine.assignments")), assignments,
                new H3(I18n.t("schedule.notification.title")), notifications);
        panel.setPadding(false);
        panel.setSpacing(true);
        panel.setWidthFull();
        panel.addClassName("admin-panel");
        add(panel);
        showSelectionPrompt();
        refresh();
    }

    private void refresh() {
        loadSchedules();
        loadNotifications();
    }

    private void loadSchedules() {
        try {
            ResponseEntity<List<MyScheduleDto>> response = service.mySchedules();
            List<MyScheduleDto> items = Objects.requireNonNull(
                    Objects.requireNonNull(response, "Schedule service returned no response.").getBody(),
                    "Schedule service returned no schedule list.");
            scheduleItems = items;
            MyScheduleDto selected = selectedScheduleId == null ? null : items.stream()
                    .filter(value -> Objects.equals(value.scheduleId(), selectedScheduleId))
                    .findFirst().orElse(null);
            selectedScheduleId = selected == null ? null : selected.scheduleId();
            renderSchedules(items);
            if (selected == null) {
                assignments.removeAll();
                showSelectionPrompt();
            } else {
                renderAssignments(selected.assignments());
            }
        } catch (RuntimeException exception) {
            log.error("Failed to load employee Workforce schedules", exception);
            schedules.removeAll();
            schedules.add(errorState("schedule.mine.error"));
            assignments.removeAll();
            showSelectionPrompt();
        }
    }

    private void loadNotifications() {
        try {
            ResponseEntity<List<SchedulePublicationNotificationDto>> response = service.myNotifications();
            List<SchedulePublicationNotificationDto> items = Objects.requireNonNull(
                    Objects.requireNonNull(response, "Notification service returned no response.").getBody(),
                    "Notification service returned no notification list.");
            renderNotifications(items);
        } catch (RuntimeException exception) {
            log.error("Failed to load Workforce publication notifications", exception);
            notifications.removeAll();
            notifications.add(errorState("schedule.notification.error"));
        }
    }

    private void renderSchedules(List<MyScheduleDto> items) {
        schedules.removeAll();
        if (items.isEmpty()) {
            schedules.add(emptyState());
            return;
        }
        for (MyScheduleDto schedule : items) {
            WorkforceListCard card = new WorkforceListCard(schedule.scheduleCode())
                    .addDetail(VaadinIcon.MAP_MARKER, I18n.t("schedule.field.site"), schedule.siteName())
                    .addDetail(VaadinIcon.CALENDAR, I18n.t("schedule.field.period"),
                            schedule.startDate() + " – " + schedule.endDate())
                    .addDetail(VaadinIcon.CLOCK, I18n.t("schedule.mine.hours"),
                            String.format(java.util.Locale.ROOT, "%.2f", schedule.totalPaidMinutes() / 60.0));
            card.addTag(WorkforceListCard.badge(I18n.t("schedule.status.published"),
                    WorkforceListCard.Tone.SUCCESS));
            if (Objects.equals(schedule.scheduleId(), selectedScheduleId)) {
                card.addClassName("workforce-list-card--selected");
            }
            schedules.add(WorkforceListCard.selectButton(card, () -> selectSchedule(schedule),
                    Objects.equals(schedule.scheduleId(), selectedScheduleId)));
        }
    }

    private void selectSchedule(MyScheduleDto schedule) {
        selectedScheduleId = schedule.scheduleId();
        renderSchedules(scheduleItems);
        renderAssignments(schedule.assignments());
    }

    private void renderAssignments(List<ScheduleAssignmentDto> items) {
        assignments.removeAll();
        if (items == null || items.isEmpty()) {
            assignments.add(emptyState());
            return;
        }
        for (ScheduleAssignmentDto assignment : items) {
            String employee = (Objects.toString(assignment.firstName(), "") + " "
                    + Objects.toString(assignment.lastName(), "")).trim();
            WorkforceListCard card = new WorkforceListCard(employee)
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
            assignments.add(card);
        }
    }

    private void renderNotifications(List<SchedulePublicationNotificationDto> items) {
        notifications.removeAll();
        if (items.isEmpty()) {
            notifications.add(emptyState());
            return;
        }
        for (SchedulePublicationNotificationDto item : items) {
            String messageKey = "schedule.notification." + Objects.toString(item.message(), "")
                    .toLowerCase(java.util.Locale.ROOT);
            WorkforceListCard card = new WorkforceListCard(I18n.t(messageKey))
                    .addDetail(VaadinIcon.CALENDAR, I18n.t("schedule.notification.date"),
                            String.valueOf(item.createdAt()))
                    .addDetail(VaadinIcon.TAG, I18n.t("schedule.publication.version"),
                            String.valueOf(item.publicationVersion()));
            boolean unread = item.readAt() == null;
            card.addTag(WorkforceListCard.badge(I18n.t(unread
                            ? "schedule.notification.unread" : "schedule.notification.read"),
                    unread ? WorkforceListCard.Tone.INFO : WorkforceListCard.Tone.NEUTRAL));
            if (unread) {
                Button markRead = WorkforceCardActions.icon(VaadinIcon.CHECK,
                        "workforce.card.action.mark.notification.read.tooltip", () -> markRead(item));
                card.addActions(markRead);
            }
            notifications.add(card);
        }
    }

    private void markRead(SchedulePublicationNotificationDto notification) {
        try {
            service.markMyNotificationRead(notification.id());
            AppNotifications.success(I18n.t("schedule.notification.markedRead"));
            refresh();
        } catch (RuntimeException exception) {
            log.error("Failed to mark Workforce publication notification {} as read",
                    notification.id(), exception);
            AppNotifications.error(I18n.t("schedule.notification.error"));
        }
    }

    private void showSelectionPrompt() {
        assignments.removeAll();
        assignments.add(WorkforceListCard.state(VaadinIcon.INFO_CIRCLE_O,
                I18n.t("schedule.mine.select.title"), I18n.t("schedule.mine.select.description"), false));
    }

    private Div emptyState() {
        return WorkforceListCard.state(VaadinIcon.INFO_CIRCLE_O,
                I18n.t("workforce.common.empty.title"), I18n.t("workforce.common.empty.description"), false);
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
}
