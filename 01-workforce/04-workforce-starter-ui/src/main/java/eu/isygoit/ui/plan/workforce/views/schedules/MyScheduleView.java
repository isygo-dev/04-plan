package eu.isygoit.ui.plan.workforce.views.schedules;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.notification.Notification;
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
import eu.isygoit.ui.plan.workforce.layout.WorkforceMainLayout;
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
    private final Grid<MyScheduleDto> schedules = new Grid<>(MyScheduleDto.class, false);
    private final Grid<ScheduleAssignmentDto> assignments = new Grid<>(ScheduleAssignmentDto.class, false);
    private final Grid<SchedulePublicationNotificationDto> notifications =
            new Grid<>(SchedulePublicationNotificationDto.class, false);

    @Autowired
    public MyScheduleView(ScheduleFeignService service) {
        this.service = service;
        setSizeFull();
        setPadding(false);
        setSpacing(false);
        addClassName("management-view");
        addClassName("administration-view");
        schedules.addColumn(MyScheduleDto::scheduleCode).setHeader(I18n.t("schedule.field.code"));
        schedules.addColumn(MyScheduleDto::siteName).setHeader(I18n.t("schedule.field.site"));
        schedules.addColumn(value -> value.startDate() + " – " + value.endDate())
                .setHeader(I18n.t("schedule.field.period"));
        schedules.addColumn(value -> String.format(java.util.Locale.ROOT, "%.2f",
                value.totalPaidMinutes() / 60.0)).setHeader(I18n.t("schedule.mine.hours"));
        assignments.addColumn(ScheduleAssignmentDto::workDate).setHeader(I18n.t("schedule.assignment.date"));
        assignments.addColumn(ScheduleAssignmentDto::shiftName).setHeader(I18n.t("schedule.assignment.shift"));
        assignments.addColumn(ScheduleAssignmentDto::positionName).setHeader(I18n.t("schedule.grid.position"));
        assignments.addColumn(value -> value.startAt() + " – " + value.endAt())
                .setHeader(I18n.t("schedule.assignment.time"));
        notifications.addColumn(value -> I18n.t("schedule.notification."
                        + value.message().toLowerCase(java.util.Locale.ROOT)))
                .setHeader(I18n.t("schedule.notification.message"));
        notifications.addColumn(SchedulePublicationNotificationDto::createdAt)
                .setHeader(I18n.t("schedule.notification.date"));
        notifications.addColumn(value -> I18n.t("schedule.publication.version",
                        String.valueOf(value.publicationVersion())))
                .setHeader(I18n.t("schedule.publication.version"));
        notifications.addComponentColumn(value -> {
            Button markRead = new Button(I18n.t("schedule.notification.markRead"), event -> {
                try {
                    service.markMyNotificationRead(value.id());
                    refresh();
                } catch (RuntimeException exception) {
                    log.error("Failed to mark Workforce publication notification {} as read", value.id(), exception);
                    Notification.show(I18n.t("schedule.notification.error"));
                }
            });
            markRead.setEnabled(value.readAt() == null);
            return markRead;
        }).setHeader("");
        schedules.addSelectionListener(event -> event.getFirstSelectedItem()
                .ifPresent(value -> assignments.setItems(value.assignments())));
        StreamResource calendar = new StreamResource("my-workforce-schedule.ics", () -> {
            ResponseEntity<byte[]> response = service.exportMyCalendar();
            if (response == null || response.getBody() == null) {
                throw new IllegalStateException("The schedule calendar export returned no content.");
            }
            return new ByteArrayInputStream(response.getBody());
        });
        Anchor export = new Anchor(calendar, I18n.t("schedule.mine.export"));
        export.getElement().setAttribute("download", true);
        Button refresh = new Button(I18n.t("schedule.view.refresh"), event -> refresh());
        HorizontalLayout headerActions = new HorizontalLayout(refresh, export);
        headerActions.setAlignItems(HorizontalLayout.Alignment.CENTER);
        add(new PageHeader("schedule.mine.title", "schedule.mine.subtitle").withAction(headerActions));
        VerticalLayout panel = new VerticalLayout(schedules, assignments,
                new H3(I18n.t("schedule.notification.title")), notifications);
        panel.setPadding(false);
        panel.setSpacing(false);
        panel.setWidthFull();
        panel.addClassName("admin-panel");
        add(panel);
        refresh();
    }

    private void refresh() {
        try {
            ResponseEntity<List<MyScheduleDto>> response = service.mySchedules();
            schedules.setItems(Objects.requireNonNull(
                    Objects.requireNonNull(response, "Schedule service returned no response.").getBody(),
                    "Schedule service returned no schedule list."));
            assignments.setItems(List.of());
            ResponseEntity<List<SchedulePublicationNotificationDto>> notificationResponse = service.myNotifications();
            notifications.setItems(Objects.requireNonNull(
                    Objects.requireNonNull(notificationResponse, "Notification service returned no response.").getBody(),
                    "Notification service returned no notification list."));
        } catch (RuntimeException exception) {
            log.error("Failed to load employee Workforce schedules", exception);
            Notification.show(I18n.t("schedule.mine.error"));
        }
    }
}
