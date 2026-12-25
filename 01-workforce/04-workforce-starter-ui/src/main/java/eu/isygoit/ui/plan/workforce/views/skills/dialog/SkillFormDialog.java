package eu.isygoit.ui.plan.workforce.views.skills.dialog;

import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.textfield.TextField;
import eu.isygoit.dto.data.SkillDto;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.workforce.SkillFeignService;
import eu.isygoit.ui.common.dialog.AbstractEditionDialog;
import eu.isygoit.ui.plan.workforce.views.common.AnnexPickers;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceDialogLayout;
import eu.isygoit.ui.plan.workforce.views.skills.SkillView;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;

@Slf4j
public final class SkillFormDialog extends AbstractEditionDialog {

    private final SkillView parentView;
    private final SkillFeignService service;
    private final SkillDto original;
    private final TextField nameField = new TextField();
    private final com.vaadin.flow.component.combobox.ComboBox<String> categoryField =
            AnnexPickers.picker("skill.field.category", "skill.field.category.placeholder", "SKILL_CATEGORY");
    private final Checkbox activeField = new Checkbox();

    public SkillFormDialog(SkillView parentView, SkillFeignService service, SkillDto original, Runnable onSuccess) {
        super(I18n.t(original == null ? "skill.dialog.create.title" : "skill.dialog.update.title"), onSuccess);
        this.parentView = parentView;
        this.service = service;
        this.original = original;
        setOkButtonText(I18n.t("skill.dialog.save.button"));
        WorkforceDialogLayout.size(this, WorkforceDialogLayout.WIDTH_S);
        addContent(buildForm());
        fillForm();
    }

    private FormLayout buildForm() {
        nameField.setLabel(I18n.t("skill.field.name"));
        nameField.setTooltipText(I18n.t("workforce.dialog.tooltip.name"));
        nameField.setRequired(true);
        categoryField.setTooltipText(I18n.t("skill.dialog.tooltip.category"));
        activeField.setLabel(I18n.t("skill.field.active"));
        activeField.setTooltipText(I18n.t("workforce.dialog.tooltip.active"));
        FormLayout form = WorkforceDialogLayout.responsiveForm();
        form.add(nameField, categoryField);
        form.add(activeField);
        return form;
    }

    private void fillForm() {
        if (original == null) {
            activeField.setValue(true);
            return;
        }
        nameField.setValue(nvl(original.getName()));
        if (StringUtils.hasText(original.getCategory())) {
            AnnexPickers.select(categoryField, original.getCategory());
        }
        activeField.setValue(Boolean.TRUE.equals(original.getActive()));
    }

    @Override
    protected boolean onOk() {
        String name = nvl(nameField.getValue()).trim();
        if (!StringUtils.hasText(name)) {
            append(I18n.t("skill.error.required"));
            return false;
        }
        SkillDto dto = original == null ? new SkillDto() : original;
        dto.setName(name);
        dto.setCategory(blankToNull(categoryField.getValue()));
        dto.setActive(activeField.getValue());
        parentView.showLoading(true);
        try {
            ResponseEntity<SkillDto> response = original == null
                    ? service.create(dto)
                    : service.update(dto.getId(), dto);
            if (response == null || !response.getStatusCode().is2xxSuccessful()) {
                append(I18n.t("skill.dialog.save.error",
                        eu.isygoit.ui.plan.workforce.views.common.ServiceErrors.responseMessage(response)));
                return false;
            }
            append(I18n.t(original == null ? "skill.dialog.create.success" : "skill.dialog.update.success"));
            return true;
        } catch (Exception ex) {
            log.error("Failed to save skill", ex);
            append(I18n.t("skill.dialog.save.error",
                    eu.isygoit.ui.plan.workforce.views.common.ServiceErrors.message(ex)));
            return false;
        } finally {
            parentView.showLoading(false);
        }
    }

    private static String nvl(String value) {
        return value == null ? "" : value;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
