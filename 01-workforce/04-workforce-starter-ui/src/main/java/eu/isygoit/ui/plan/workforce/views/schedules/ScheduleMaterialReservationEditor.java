package eu.isygoit.ui.plan.workforce.views.schedules;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.confirmdialog.ConfirmDialog;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.grid.Grid;
import eu.isygoit.ui.common.component.GridPager;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.BigDecimalField;
import eu.isygoit.dto.data.ScheduleDto;
import eu.isygoit.dto.data.ScheduleMaterialReservationDto;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.aps.ApsProductionModelFeignService;
import eu.isygoit.plan.feign.workforce.ScheduleFeignService;
import eu.isygoit.ui.common.notification.AppNotifications;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import eu.isygoit.dto.data.MaterialDto;
import eu.isygoit.dto.data.ProductionModelDto;
import eu.isygoit.dto.data.ProjectDto;

@Slf4j
final class ScheduleMaterialReservationEditor extends Div {

    private final ScheduleDto schedule;
    private final ScheduleFeignService service;
    private final ApsProductionModelFeignService productionModels;
    private final Grid<ScheduleMaterialReservationDto> grid = new Grid<>(ScheduleMaterialReservationDto.class, false);
    private final GridPager<ScheduleMaterialReservationDto> pager = SchedulePaging.pager(grid);
    private List<ProjectDto> projects = List.of();
    private List<MaterialDto> materials = List.of();

    ScheduleMaterialReservationEditor(ScheduleDto schedule, ScheduleFeignService service,
                                      ApsProductionModelFeignService productionModels) {
        this.schedule = schedule;
        this.service = service;
        this.productionModels = productionModels;
        addClassName("schedule-material-reservations");
        Button create = new Button(I18n.t("schedule.materialReservation.create"), VaadinIcon.PLUS.create(),
                event -> openEditor(null));
        create.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        grid.addColumn(ScheduleMaterialReservationDto::getProjectName)
                .setHeader(I18n.t("schedule.materialReservation.project")).setAutoWidth(true);
        grid.addColumn(ScheduleMaterialReservationDto::getMaterialName)
                .setHeader(I18n.t("schedule.materialReservation.material")).setAutoWidth(true);
        grid.addColumn(ScheduleMaterialReservationDto::getReservationDate)
                .setHeader(I18n.t("schedule.materialReservation.date")).setAutoWidth(true);
        grid.addColumn(value -> value.getQuantity() + " " + Objects.toString(value.getUnit(), ""))
                .setHeader(I18n.t("schedule.materialReservation.quantity")).setAutoWidth(true);
        grid.addComponentColumn(this::actions).setHeader(I18n.t("schedule.audit.action")).setAutoWidth(true);
        grid.addClassName("schedule-grid");
        add(create, grid);
        loadReferenceData();
        refresh();
    }

    private void loadReferenceData() {
        try {
            ResponseEntity<ProductionModelDto> response = productionModels.getModel(schedule.siteId());
            if (response == null || !response.getStatusCode().is2xxSuccessful() || response.getBody() == null) {
                throw new IllegalStateException("APS returned no production model.");
            }
            projects = response.getBody().getProjects() == null ? List.of()
                    : response.getBody().getProjects().stream().filter(Objects::nonNull)
                    .filter(value -> Boolean.TRUE.equals(value.getActive()) && value.getId() != null).toList();
            materials = response.getBody().getMaterials() == null ? List.of()
                    : response.getBody().getMaterials().stream().filter(Objects::nonNull)
                    .filter(value -> Boolean.TRUE.equals(value.getActive()) && value.getId() != null)
                    .filter(value -> Objects.equals(value.getSiteId(), schedule.siteId())).toList();
        } catch (RuntimeException exception) {
            log.error("Failed to load APS material reservation options for schedule {}", schedule.id(), exception);
            AppNotifications.error(I18n.t("schedule.materialReservation.references.error"));
        }
    }

    private void refresh() {
        try {
            ResponseEntity<List<ScheduleMaterialReservationDto>> response = service.materialReservations(schedule.id());
            if (response == null || !response.getStatusCode().is2xxSuccessful() || response.getBody() == null) {
                throw new IllegalStateException("Workforce returned no material reservations.");
            }
            pager.setItems(response.getBody());
        } catch (RuntimeException exception) {
            log.error("Failed to load material reservations for schedule {}", schedule.id(), exception);
            AppNotifications.error(I18n.t("schedule.materialReservation.load.error"));
        }
    }

    private HorizontalLayout actions(ScheduleMaterialReservationDto reservation) {
        Button edit = new Button(VaadinIcon.EDIT.create(), event -> openEditor(reservation));
        edit.addThemeVariants(ButtonVariant.LUMO_TERTIARY_INLINE);
        edit.setAriaLabel(I18n.t("schedule.materialReservation.edit"));
        Button delete = new Button(VaadinIcon.TRASH.create(), event -> confirmDelete(reservation));
        delete.addThemeVariants(ButtonVariant.LUMO_TERTIARY_INLINE, ButtonVariant.LUMO_ERROR);
        delete.setAriaLabel(I18n.t("schedule.materialReservation.delete"));
        return new HorizontalLayout(edit, delete);
    }

    private void openEditor(ScheduleMaterialReservationDto existing) {
        if (projects.isEmpty() || materials.isEmpty()) {
            AppNotifications.warning(I18n.t("schedule.materialReservation.references.empty"));
            return;
        }
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle(I18n.t(existing == null
                ? "schedule.materialReservation.create" : "schedule.materialReservation.edit"));
        dialog.setWidth("min(34rem, 95vw)");
        ComboBox<ProjectDto> project = new ComboBox<>(
                I18n.t("schedule.materialReservation.project"));
        project.setItems(projects);
        project.setItemLabelGenerator(value -> Objects.toString(value.getCode(), "")
                + " — " + Objects.toString(value.getName(), ""));
        project.setRequired(true);
        ComboBox<MaterialDto> material = new ComboBox<>(
                I18n.t("schedule.materialReservation.material"));
        material.setItems(materials);
        material.setItemLabelGenerator(value -> Objects.toString(value.getCode(), "")
                + " — " + Objects.toString(value.getName(), ""));
        material.setRequired(true);
        DatePicker date = new DatePicker(I18n.t("schedule.materialReservation.date"));
        date.setMin(schedule.startDate());
        date.setMax(schedule.endDate());
        date.setRequired(true);
        BigDecimalField quantity = new BigDecimalField(I18n.t("schedule.materialReservation.quantity"));
        quantity.setRequired(true);
        if (existing != null) {
            project.setValue(projects.stream().filter(value -> Objects.equals(value.getId(),
                    existing.getProjectId())).findFirst().orElse(null));
            material.setValue(materials.stream().filter(value -> Objects.equals(value.getId(),
                    existing.getMaterialId())).findFirst().orElse(null));
            date.setValue(existing.getReservationDate());
            quantity.setValue(existing.getQuantity());
        }
        Button cancel = new Button(I18n.t("workforce.common.cancel"), event -> dialog.close());
        Button save = new Button(I18n.t("workforce.common.save"), event -> save(dialog, existing,
                project.getValue(), material.getValue(), date.getValue(), quantity.getValue()));
        save.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        HorizontalLayout actions = new HorizontalLayout(cancel, save);
        actions.setJustifyContentMode(com.vaadin.flow.component.orderedlayout.FlexComponent.JustifyContentMode.END);
        dialog.add(new VerticalLayout(project, material, date, quantity, actions));
        dialog.open();
    }

    private void save(Dialog dialog, ScheduleMaterialReservationDto existing, ProjectDto project,
                      MaterialDto material, java.time.LocalDate date, BigDecimal quantity) {
        if (project == null || material == null || date == null || quantity == null || quantity.signum() <= 0) {
            AppNotifications.warning(I18n.t("schedule.materialReservation.fields.required"));
            return;
        }
        ScheduleMaterialReservationDto request = new ScheduleMaterialReservationDto();
        request.setProjectId(project.getId());
        request.setMaterialId(material.getId());
        request.setReservationDate(date);
        request.setQuantity(quantity);
        try {
            ResponseEntity<ScheduleMaterialReservationDto> response = existing == null
                    ? service.createMaterialReservation(schedule.id(), request)
                    : service.updateMaterialReservation(schedule.id(), existing.getId(), request);
            if (response == null || !response.getStatusCode().is2xxSuccessful() || response.getBody() == null) {
                throw new IllegalStateException("Workforce did not save the material reservation.");
            }
            dialog.close();
            refresh();
            AppNotifications.success(I18n.t("schedule.materialReservation.save.success"));
        } catch (RuntimeException exception) {
            log.error("Failed to save material reservation for schedule {}", schedule.id(), exception);
            AppNotifications.error(I18n.t("schedule.materialReservation.save.error",
                    eu.isygoit.ui.plan.workforce.views.common.ServiceErrors.message(exception)));
        }
    }

    private void confirmDelete(ScheduleMaterialReservationDto reservation) {
        ConfirmDialog dialog = new ConfirmDialog();
        dialog.setHeader(I18n.t("schedule.materialReservation.delete"));
        dialog.setText(I18n.t("schedule.materialReservation.delete.confirm",
                Objects.toString(reservation.getMaterialName(), "")));
        dialog.setCancelable(true);
        dialog.setCancelText(I18n.t("workforce.common.cancel"));
        dialog.setConfirmText(I18n.t("schedule.materialReservation.delete"));
        dialog.setConfirmButtonTheme("error primary");
        dialog.addConfirmListener(event -> {
            try {
                ResponseEntity<Void> response = service.deleteMaterialReservation(schedule.id(), reservation.getId());
                if (response == null || !response.getStatusCode().is2xxSuccessful()) {
                    throw new IllegalStateException("Workforce did not delete the material reservation.");
                }
                refresh();
            } catch (RuntimeException exception) {
                log.error("Failed to delete material reservation {} from schedule {}",
                        reservation.getId(), schedule.id(), exception);
                AppNotifications.error(I18n.t("schedule.materialReservation.delete.error",
                        eu.isygoit.ui.plan.workforce.views.common.ServiceErrors.message(exception)));
            }
        });
        dialog.open();
    }
}
