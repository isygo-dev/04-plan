package eu.isygoit.ui.plan.aps.views.materials.dialog;

import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.textfield.BigDecimalField;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.textfield.TextField;
import eu.isygoit.dto.data.MaterialDeliveryDto;
import eu.isygoit.dto.data.MaterialDto;
import eu.isygoit.dto.data.ShiftTemplateDto;
import eu.isygoit.enums.MaterialDeliveryStatus;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.aps.MaterialDeliveryFeignService;
import eu.isygoit.plan.feign.workforce.ShiftTemplateFeignService;
import eu.isygoit.ui.common.dialog.AbstractEditionDialog;
import eu.isygoit.ui.plan.aps.views.common.ApsDialogLayout;
import eu.isygoit.ui.plan.aps.views.common.ServiceErrors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;

import java.util.List;
import java.util.Objects;

@Slf4j
final class MaterialDeliveryFormDialog extends AbstractEditionDialog {

    private final MaterialDeliveryFeignService service;
    private final MaterialDto material;
    private final MaterialDeliveryDto original;
    private final TextField reference = new TextField();
    private final DatePicker deliveryDate = new DatePicker();
    private final ComboBox<ShiftTemplateDto> shift = new ComboBox<>();
    private final BigDecimalField quantity = new BigDecimalField();
    private final ComboBox<MaterialDeliveryStatus> status = new ComboBox<>();
    private final IntegerField delayHours = new IntegerField();
    private boolean shiftsLoaded;

    MaterialDeliveryFormDialog(MaterialDeliveryFeignService service,
                               ShiftTemplateFeignService shiftService, MaterialDto material,
                               MaterialDeliveryDto original, Runnable onSuccess) {
        super(I18n.t(original == null ? "aps.material.delivery.dialog.create"
                : "aps.material.delivery.dialog.update"), onSuccess);
        this.service = service;
        this.material = material;
        this.original = original;
        setOkButtonText(I18n.t("aps.material.dialog.save"));
        ApsDialogLayout.size(this, ApsDialogLayout.WIDTH_M);
        addContent(buildForm());
        loadShifts(shiftService);
        fillForm();
    }

    private FormLayout buildForm() {
        reference.setLabel(I18n.t("aps.material.delivery.reference"));
        reference.setMaxLength(100);
        reference.setRequiredIndicatorVisible(true);
        deliveryDate.setLabel(I18n.t("aps.material.delivery.date"));
        deliveryDate.setRequiredIndicatorVisible(true);
        shift.setLabel(I18n.t("aps.material.delivery.shift"));
        shift.setItemLabelGenerator(ShiftTemplateDto::getName);
        quantity.setLabel(I18n.t("aps.material.delivery.quantity"));
        quantity.setRequiredIndicatorVisible(true);
        status.setLabel(I18n.t("aps.material.delivery.status"));
        status.setItems(MaterialDeliveryStatus.values());
        status.setItemLabelGenerator(value -> I18n.t("aps.material.delivery.status." + value.name()));
        status.setRequiredIndicatorVisible(true);
        delayHours.setLabel(I18n.t("aps.material.delivery.delayHours"));
        delayHours.setMin(0);
        delayHours.setStepButtonsVisible(true);
        FormLayout form = ApsDialogLayout.responsiveForm();
        form.add(reference, deliveryDate, shift, quantity, status, delayHours);
        return form;
    }

    private void loadShifts(ShiftTemplateFeignService shiftService) {
        try {
            ResponseEntity<List<ShiftTemplateDto>> response = shiftService.findAllList();
            if (response == null || !response.getStatusCode().is2xxSuccessful() || response.getBody() == null) {
                throw new IllegalStateException("No shift-template response");
            }
            List<ShiftTemplateDto> available = response.getBody().stream()
                    .filter(value -> Boolean.TRUE.equals(value.getActive()))
                    .filter(value -> value.getSite() != null
                            && Objects.equals(value.getSite().getId(), material.getSiteId())).toList();
            if (original != null && original.getShiftTemplateId() != null && available.stream()
                    .noneMatch(value -> Objects.equals(value.getId(), original.getShiftTemplateId()))) {
                available = new java.util.ArrayList<>(available);
                available.add(ShiftTemplateDto.builder()
                        .id(original.getShiftTemplateId())
                        .name(original.getShiftName())
                        .active(false)
                        .site(null)
                        .build());
            }
            shift.setItems(available);
            shiftsLoaded = true;
        } catch (Exception exception) {
            log.error("Failed to load shift templates for material delivery", exception);
            append(I18n.t("aps.references.error",
                    ServiceErrors.detail(exception).orElse(I18n.t("aps.error.noServiceDetails"))));
        }
    }

    private void fillForm() {
        if (original == null) {
            deliveryDate.setValue(java.time.LocalDate.now());
            status.setValue(MaterialDeliveryStatus.EXPECTED);
            delayHours.setValue(0);
            return;
        }
        reference.setValue(original.getReference() == null ? "" : original.getReference());
        deliveryDate.setValue(original.getDeliveryDate());
        quantity.setValue(original.getQuantity());
        status.setValue(original.getStatus());
        delayHours.setValue(original.getDelayHours() == null ? 0 : original.getDelayHours());
        if (shiftsLoaded && original.getShiftTemplateId() != null) {
            shift.getListDataView().getItems()
                    .filter(value -> Objects.equals(value.getId(), original.getShiftTemplateId()))
                    .findFirst().ifPresent(shift::setValue);
        }
    }

    private MaterialDeliveryDto toDto() {
        MaterialDeliveryDto dto = new MaterialDeliveryDto();
        if (original != null) {
            dto.setId(original.getId());
        }
        dto.setReference(reference.getValue().trim());
        dto.setMaterialId(material.getId());
        dto.setMaterialCode(material.getCode());
        dto.setMaterialName(material.getName());
        dto.setSiteId(material.getSiteId());
        dto.setDeliveryDate(deliveryDate.getValue());
        dto.setShiftTemplateId(shift.getValue() == null ? null : shift.getValue().getId());
        dto.setShiftName(shift.getValue() == null ? null : shift.getValue().getName());
        dto.setQuantity(quantity.getValue());
        dto.setStatus(status.getValue());
        dto.setDelayHours(delayHours.getValue());
        return dto;
    }

    @Override
    protected boolean onOk() {
        if (!shiftsLoaded || reference.getValue() == null || reference.getValue().isBlank()
                || deliveryDate.getValue() == null || quantity.getValue() == null
                || quantity.getValue().signum() <= 0 || status.getValue() == null || delayHours.getValue() == null
                || delayHours.getValue() < 0) {
            append(I18n.t("aps.material.delivery.error.required"));
            return false;
        }
        try {
            MaterialDeliveryDto dto = toDto();
            ResponseEntity<MaterialDeliveryDto> response = original == null
                    ? service.create(dto) : service.update(dto.getId(), dto);
            if (response == null || !response.getStatusCode().is2xxSuccessful()) {
                append(I18n.t("aps.material.delivery.dialog.save.error",
                        response == null ? I18n.t("aps.error.noResponse") : response.getStatusCode()));
                return false;
            }
            append(I18n.t("aps.material.delivery.dialog.save.success"));
            return true;
        } catch (Exception exception) {
            log.error("Failed to save material delivery", exception);
            append(I18n.t("aps.material.delivery.dialog.save.error",
                    ServiceErrors.detail(exception).orElse(I18n.t("aps.error.noServiceDetails"))));
            return false;
        }
    }
}
