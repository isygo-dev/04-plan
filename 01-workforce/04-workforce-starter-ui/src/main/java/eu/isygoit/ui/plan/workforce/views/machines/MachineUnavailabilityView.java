package eu.isygoit.ui.plan.workforce.views.machines;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.spring.annotation.RouteScope;
import com.vaadin.flow.spring.annotation.SpringComponent;
import eu.isygoit.dto.common.PaginatedResponseDto;
import eu.isygoit.dto.data.MachineDto;
import eu.isygoit.dto.data.MachineUnavailabilityDto;
import eu.isygoit.enums.MachineUnavailabilityType;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.workforce.MachineFeignService;
import eu.isygoit.plan.feign.workforce.MachineUnavailabilityFeignService;
import eu.isygoit.ui.common.component.PageHeader;
import eu.isygoit.ui.common.notification.AppNotifications;
import eu.isygoit.ui.plan.workforce.layout.WorkforceMainLayout;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceListCard;
import jakarta.annotation.security.PermitAll;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

@Slf4j
@SpringComponent
@RouteScope
@Route(value = "workforce/machine-unavailability", layout = WorkforceMainLayout.class)
@PermitAll
public class MachineUnavailabilityView extends Div {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final MachineFeignService machines;
    private final MachineUnavailabilityFeignService service;
    private final ComboBox<MachineDto> machineFilter = new ComboBox<>();
    private final ComboBox<MachineUnavailabilityType> typeFilter = new ComboBox<>();
    private final DatePicker fromDate = new DatePicker();
    private final DatePicker toDate = new DatePicker();
    private final Div cards = WorkforceListCard.collection();

    public MachineUnavailabilityView(MachineFeignService machines, MachineUnavailabilityFeignService service) {
        this.machines = machines;
        this.service = service;
        addClassNames("management-view", "administration-view");
        Button create = new Button(I18n.t("machine.unavailability.action.create"),
                VaadinIcon.PLUS.create(), event -> openEditor(null));
        create.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        Button refresh = new Button(I18n.t("schedule.view.refresh"), VaadinIcon.REFRESH.create(),
                event -> refresh());
        add(new PageHeader("plan.workforce.nav.machine-unavailability", "machine.unavailability.view.subtitle")
                .withAction(new Div(create, refresh)));

        machineFilter.setLabel(I18n.t("machine.unavailability.field.machine"));
        machineFilter.setItemLabelGenerator(value -> value.getCode() + " — " + value.getName());
        machineFilter.setClearButtonVisible(true);
        machineFilter.addValueChangeListener(event -> refresh());
        typeFilter.setLabel(I18n.t("machine.unavailability.field.type"));
        typeFilter.setItems(MachineUnavailabilityType.values());
        typeFilter.setItemLabelGenerator(value -> I18n.t("machine.unavailability.type."
                + value.name().toLowerCase(Locale.ROOT)));
        typeFilter.setClearButtonVisible(true);
        typeFilter.addValueChangeListener(event -> refresh());
        fromDate.setLabel(I18n.t("machine.unavailability.filter.from"));
        toDate.setLabel(I18n.t("machine.unavailability.filter.to"));
        fromDate.addValueChangeListener(event -> refresh());
        toDate.addValueChangeListener(event -> refresh());
        add(new Div(machineFilter, typeFilter, fromDate, toDate), cards);
        loadMachines();
        refresh();
    }

    private void loadMachines() {
        try {
            ResponseEntity<PaginatedResponseDto<MachineDto>> response = machines.findAll(0, 1000);
            PaginatedResponseDto<MachineDto> page = response == null ? null : response.getBody();
            if (response == null || !response.getStatusCode().is2xxSuccessful()
                    || page == null || page.getContent() == null) {
                throw new IllegalStateException("Workforce returned no machine list.");
            }
            machineFilter.setItems(page.getContent());
        } catch (RuntimeException exception) {
            log.error("Failed to load machines for unavailability view", exception);
            AppNotifications.error(I18n.t("machine.unavailability.error.load"));
        }
    }

    private void refresh() {
        cards.removeAll();
        try {
            MachineDto selectedMachine = machineFilter.getValue();
            ResponseEntity<List<MachineUnavailabilityDto>> response = service.list(null,
                    selectedMachine == null ? null : selectedMachine.getId());
            List<MachineUnavailabilityDto> entries = response == null || response.getBody() == null
                    ? List.of() : response.getBody();
            if (typeFilter.getValue() != null) {
                entries = entries.stream().filter(value -> value.type() == typeFilter.getValue()).toList();
            }
            if (fromDate.getValue() != null) {
                entries = entries.stream().filter(value -> value.endsAt() != null
                        && !value.endsAt().toLocalDate().isBefore(fromDate.getValue())).toList();
            }
            if (toDate.getValue() != null) {
                entries = entries.stream().filter(value -> value.startsAt() != null
                        && !value.startsAt().toLocalDate().isAfter(toDate.getValue())).toList();
            }
            if (entries.isEmpty()) {
                cards.add(WorkforceListCard.state(VaadinIcon.INFO_CIRCLE_O,
                        I18n.t("machine.unavailability.empty.title"),
                        I18n.t("machine.unavailability.empty.description"), false));
                return;
            }
            entries.forEach(entry -> cards.add(card(entry)));
        } catch (RuntimeException exception) {
            log.error("Failed to load machine unavailability list", exception);
            AppNotifications.error(I18n.t("machine.unavailability.error.load"));
            cards.add(WorkforceListCard.state(VaadinIcon.WARNING,
                    I18n.t("machine.unavailability.error.load"),
                    I18n.t("workforce.common.error.retry"), true));
        }
    }

    private WorkforceListCard card(MachineUnavailabilityDto entry) {
        boolean breakdown = entry.type() == MachineUnavailabilityType.BREAKDOWN;
        WorkforceListCard card = new WorkforceListCard(Objects.toString(entry.machineCode(), "")
                + " — " + Objects.toString(entry.machineName(), ""));
        card.addTag(WorkforceListCard.badge(I18n.t("machine.unavailability.type."
                        + entry.type().name().toLowerCase(Locale.ROOT)),
                breakdown ? WorkforceListCard.Tone.DANGER : WorkforceListCard.Tone.INFO));
        card.addDetail(VaadinIcon.CLOCK, I18n.t("machine.unavailability.field.startsAt"),
                        entry.startsAt() == null ? "" : DATE_TIME.format(entry.startsAt()))
                .addDetail(VaadinIcon.CLOCK, I18n.t("machine.unavailability.field.endsAt"),
                        entry.endsAt() == null ? "" : DATE_TIME.format(entry.endsAt()));
        if (entry.comment() != null && !entry.comment().isBlank()) {
            card.addDetail(VaadinIcon.INFO_CIRCLE, I18n.t("machine.unavailability.field.comment"), entry.comment());
        }
        Button edit = new Button(I18n.t("machine.unavailability.action.edit"), VaadinIcon.EDIT.create(),
                event -> openEditor(entry));
        Button delete = new Button(I18n.t("machine.unavailability.action.delete"), VaadinIcon.TRASH.create(),
                event -> delete(entry));
        card.addActions(edit, delete);
        return card;
    }

    private void openEditor(MachineUnavailabilityDto entry) {
        new MachineUnavailabilityDialog(service, machines, entry, this::refresh).open();
    }

    private void delete(MachineUnavailabilityDto entry) {
        try {
            ResponseEntity<Void> response = service.delete(entry.id());
            if (response == null || !response.getStatusCode().is2xxSuccessful()) {
                throw new IllegalStateException("Workforce did not delete the machine unavailability.");
            }
            refresh();
        } catch (RuntimeException exception) {
            log.error("Failed to delete machine unavailability {}", entry.id(), exception);
            AppNotifications.error(I18n.t("machine.unavailability.error.delete"));
        }
    }
}
