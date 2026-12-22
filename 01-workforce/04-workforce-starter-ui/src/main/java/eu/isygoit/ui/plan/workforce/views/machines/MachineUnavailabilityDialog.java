package eu.isygoit.ui.plan.workforce.views.machines;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.datetimepicker.DateTimePicker;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.textfield.TextArea;
import eu.isygoit.dto.common.PaginatedResponseDto;
import eu.isygoit.dto.data.MachineDto;
import eu.isygoit.dto.data.MachineUnavailabilityDto;
import eu.isygoit.enums.MachineUnavailabilityType;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.workforce.MachineFeignService;
import eu.isygoit.plan.feign.workforce.MachineUnavailabilityFeignService;
import eu.isygoit.ui.common.notification.AppNotifications;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;

import java.time.LocalDateTime;
import java.util.Objects;

@Slf4j
final class MachineUnavailabilityDialog extends Dialog {

    private final MachineUnavailabilityFeignService service;
    private final MachineUnavailabilityDto original;
    private final MachineDto defaultMachine;
    private final Runnable onSuccess;
    private final ComboBox<MachineDto> machine = new ComboBox<>();
    private final DateTimePicker startsAt = new DateTimePicker();
    private final DateTimePicker endsAt = new DateTimePicker();
    private final ComboBox<MachineUnavailabilityType> type = new ComboBox<>();
    private final TextArea comment = new TextArea();

    MachineUnavailabilityDialog(MachineUnavailabilityFeignService service, MachineFeignService machines,
                                MachineUnavailabilityDto original, Runnable onSuccess) {
        this(service, machines, original, onSuccess, null);
    }

    MachineUnavailabilityDialog(MachineUnavailabilityFeignService service, MachineFeignService machines,
                                MachineUnavailabilityDto original, Runnable onSuccess, MachineDto defaultMachine) {
        this.service = Objects.requireNonNull(service);
        this.original = original;
        this.defaultMachine = defaultMachine;
        this.onSuccess = Objects.requireNonNull(onSuccess);
        setHeaderTitle(I18n.t(original == null
                ? "machine.unavailability.dialog.create" : "machine.unavailability.dialog.update"));
        setWidth("min(40rem, 95vw)");

        machine.setLabel(I18n.t("machine.unavailability.field.machine"));
        machine.setItemLabelGenerator(value -> value.getCode() + " — " + value.getName());
        startsAt.setLabel(I18n.t("machine.unavailability.field.startsAt"));
        endsAt.setLabel(I18n.t("machine.unavailability.field.endsAt"));
        type.setLabel(I18n.t("machine.unavailability.field.type"));
        type.setItems(MachineUnavailabilityType.values());
        type.setItemLabelGenerator(value -> I18n.t("machine.unavailability.type."
                + value.name().toLowerCase(java.util.Locale.ROOT)));
        comment.setLabel(I18n.t("machine.unavailability.field.comment"));
        comment.setMaxLength(500);

        FormLayout form = new FormLayout(machine, startsAt, endsAt, type, comment);
        form.setResponsiveSteps(new FormLayout.ResponsiveStep("0", 1),
                new FormLayout.ResponsiveStep("32rem", 2));
        Button cancel = new Button(I18n.t("common.action.cancel"), event -> close());
        Button save = new Button(I18n.t("machine.unavailability.action.save"), event -> save());
        getFooter().add(cancel, save);
        add(form);
        loadMachines(machines);
        fillForm();
    }

    private void loadMachines(MachineFeignService machines) {
        try {
            ResponseEntity<PaginatedResponseDto<MachineDto>> response = machines.findAll(0, 1000);
            PaginatedResponseDto<MachineDto> page = response == null ? null : response.getBody();
            if (response == null || !response.getStatusCode().is2xxSuccessful()
                    || page == null || page.getContent() == null) {
                throw new IllegalStateException("Workforce returned no machine list.");
            }
            machine.setItems(page.getContent().stream()
                    .filter(value -> Boolean.TRUE.equals(value.getActive())).toList());
            if (original != null) {
                machine.getListDataView().getItems()
                        .filter(value -> Objects.equals(value.getId(), original.machineId()))
                        .findFirst().ifPresent(machine::setValue);
            }
        } catch (RuntimeException exception) {
            log.error("Failed to load machines for unavailability editor", exception);
            AppNotifications.error(I18n.t("machine.unavailability.error.load"));
        }
    }

    private void fillForm() {
        if (original == null) {
            LocalDateTime now = LocalDateTime.now().withSecond(0).withNano(0);
            startsAt.setValue(now);
            endsAt.setValue(now.plusHours(12));
            type.setValue(MachineUnavailabilityType.BREAKDOWN);
            if (defaultMachine != null) {
                machine.getListDataView().getItems()
                        .filter(value -> Objects.equals(value.getId(), defaultMachine.getId()))
                        .findFirst().ifPresent(machine::setValue);
            }
            return;
        }
        startsAt.setValue(original.startsAt());
        endsAt.setValue(original.endsAt());
        type.setValue(original.type());
        comment.setValue(Objects.toString(original.comment(), ""));
    }

    private void save() {
        MachineDto selectedMachine = machine.getValue();
        if (selectedMachine == null || startsAt.getValue() == null || endsAt.getValue() == null
                || type.getValue() == null || !startsAt.getValue().isBefore(endsAt.getValue())) {
            AppNotifications.error(I18n.t("machine.unavailability.error.required"));
            return;
        }
        MachineUnavailabilityDto request = new MachineUnavailabilityDto(
                original == null ? null : original.id(), selectedMachine.getId(), selectedMachine.getCode(),
                selectedMachine.getName(), startsAt.getValue(), endsAt.getValue(), type.getValue(),
                comment.getValue());
        try {
            ResponseEntity<MachineUnavailabilityDto> response = original == null
                    ? service.create(request) : service.update(original.id(), request);
            if (response == null || !response.getStatusCode().is2xxSuccessful()) {
                throw new IllegalStateException("Workforce did not save the machine unavailability.");
            }
            close();
            onSuccess.run();
        } catch (RuntimeException exception) {
            log.error("Failed to save machine unavailability", exception);
            AppNotifications.error(I18n.t("machine.unavailability.error.save"));
        }
    }
}
