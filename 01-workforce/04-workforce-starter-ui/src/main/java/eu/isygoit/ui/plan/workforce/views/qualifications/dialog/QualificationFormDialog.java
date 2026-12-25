package eu.isygoit.ui.plan.workforce.views.qualifications.dialog;

import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.textfield.TextField;
import eu.isygoit.dto.data.QualificationDto;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.workforce.QualificationFeignService;
import eu.isygoit.ui.common.dialog.AbstractEditionDialog;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceDialogLayout;
import eu.isygoit.ui.plan.workforce.views.qualifications.QualificationView;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;

@Slf4j
public final class QualificationFormDialog extends AbstractEditionDialog {

    private final QualificationView parentView;
    private final QualificationFeignService service;
    private final QualificationDto original;
    private final TextField nameField = new TextField();
    private final Checkbox regulatedField = new Checkbox();
    private final IntegerField validityDaysField = new IntegerField();
    private final Checkbox activeField = new Checkbox();

    public QualificationFormDialog(QualificationView parentView, QualificationFeignService service,
                            QualificationDto original, Runnable onSuccess) {
        super(I18n.t(original == null ? "qualification.dialog.create.title" : "qualification.dialog.update.title"),
                onSuccess);
        this.parentView = parentView;
        this.service = service;
        this.original = original;
        setOkButtonText(I18n.t("qualification.dialog.save.button"));
        WorkforceDialogLayout.size(this, WorkforceDialogLayout.WIDTH_S);
        addContent(buildForm());
        fillForm();
    }

    private FormLayout buildForm() {
        nameField.setLabel(I18n.t("qualification.field.name"));
        nameField.setTooltipText(I18n.t("workforce.dialog.tooltip.name"));
        nameField.setRequired(true);
        regulatedField.setLabel(I18n.t("qualification.field.regulated"));
        regulatedField.setTooltipText(I18n.t("qualification.dialog.tooltip.regulated"));
        validityDaysField.setLabel(I18n.t("qualification.field.validity.days"));
        validityDaysField.setTooltipText(I18n.t("qualification.dialog.tooltip.validityDays"));
        validityDaysField.setMin(1);
        validityDaysField.setStepButtonsVisible(true);
        activeField.setLabel(I18n.t("qualification.field.active"));
        activeField.setTooltipText(I18n.t("workforce.dialog.tooltip.active"));
        regulatedField.addValueChangeListener(event -> validityDaysField.setEnabled(event.getValue()));

        FormLayout form = WorkforceDialogLayout.responsiveForm();
        form.add(nameField, regulatedField);
        form.add(validityDaysField, activeField);
        return form;
    }

    private void fillForm() {
        if (original == null) {
            regulatedField.setValue(false);
            validityDaysField.setEnabled(false);
            activeField.setValue(true);
            return;
        }
        nameField.setValue(nvl(original.getName()));
        regulatedField.setValue(Boolean.TRUE.equals(original.getRegulated()));
        validityDaysField.setValue(original.getValidityDays());
        validityDaysField.setEnabled(Boolean.TRUE.equals(original.getRegulated()));
        activeField.setValue(Boolean.TRUE.equals(original.getActive()));
    }

    @Override
    protected boolean onOk() {
        String name = nvl(nameField.getValue()).trim();
        if (!StringUtils.hasText(name)) {
            append(I18n.t("qualification.error.required"));
            return false;
        }
        Integer days = validityDaysField.getValue();
        if (Boolean.TRUE.equals(regulatedField.getValue()) && days != null && days <= 0) {
            append(I18n.t("qualification.error.validity.invalid"));
            return false;
        }

        QualificationDto dto = original == null ? new QualificationDto() : original;
        dto.setName(name);
        dto.setRegulated(regulatedField.getValue());
        dto.setValidityDays(Boolean.TRUE.equals(regulatedField.getValue()) ? days : null);
        dto.setActive(activeField.getValue());
        parentView.showLoading(true);
        try {
            ResponseEntity<QualificationDto> response = original == null
                    ? service.create(dto)
                    : service.update(dto.getId(), dto);
            if (response == null || !response.getStatusCode().is2xxSuccessful()) {
                append(I18n.t("qualification.dialog.save.error",
                        eu.isygoit.ui.plan.workforce.views.common.ServiceErrors.responseMessage(response)));
                return false;
            }
            append(I18n.t(original == null
                    ? "qualification.dialog.create.success" : "qualification.dialog.update.success"));
            return true;
        } catch (Exception ex) {
            log.error("Failed to save qualification", ex);
            append(I18n.t("qualification.dialog.save.error",
                    eu.isygoit.ui.plan.workforce.views.common.ServiceErrors.message(ex)));
            return false;
        } finally {
            parentView.showLoading(false);
        }
    }

    private static String nvl(String value) {
        return value == null ? "" : value;
    }
}
