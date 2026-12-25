package eu.isygoit.ui.plan.workforce.views.positions.dialog;

import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.combobox.MultiSelectComboBox;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.textfield.TextField;
import eu.isygoit.dto.common.PaginatedResponseDto;
import eu.isygoit.dto.data.PositionDto;
import eu.isygoit.dto.data.SiteDto;
import eu.isygoit.dto.data.SkillDto;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.workforce.PositionFeignService;
import eu.isygoit.plan.feign.workforce.SiteFeignService;
import eu.isygoit.plan.feign.workforce.SkillFeignService;
import eu.isygoit.ui.common.dialog.AbstractEditionDialog;
import eu.isygoit.ui.common.notification.AppNotifications;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceDialogLayout;
import eu.isygoit.ui.plan.workforce.views.positions.PositionView;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Slf4j
public final class PositionFormDialog extends AbstractEditionDialog {

    private final PositionView parentView;
    private final PositionFeignService service;
    private final PositionDto original;
    private final TextField nameField = new TextField();
    private final TextField colorField = new TextField();
    private final ComboBox<SiteDto> siteField = new ComboBox<>();
    private final MultiSelectComboBox<SkillDto> skillsField = new MultiSelectComboBox<>();
    private final Checkbox activeField = new Checkbox();
    private boolean referencesLoaded;

    public PositionFormDialog(PositionView parentView, PositionFeignService service, SiteFeignService siteService,
                       SkillFeignService skillService, PositionDto original, Runnable onSuccess) {
        super(I18n.t(original == null ? "position.dialog.create.title" : "position.dialog.update.title"),
                onSuccess);
        this.parentView = parentView;
        this.service = service;
        this.original = original;
        setOkButtonText(I18n.t("position.dialog.save.button"));
        WorkforceDialogLayout.size(this, WorkforceDialogLayout.WIDTH_M);
        addContent(buildForm());
        loadReferences(siteService, skillService);
        fillForm();
    }

    private FormLayout buildForm() {
        nameField.setLabel(I18n.t("position.field.name"));
        nameField.setTooltipText(I18n.t("workforce.dialog.tooltip.name"));
        nameField.setRequired(true);
        colorField.setLabel(I18n.t("position.field.color"));
        colorField.setPlaceholder("#336699");
        colorField.setTooltipText(I18n.t("position.dialog.tooltip.color"));
        siteField.setLabel(I18n.t("position.field.site"));
        siteField.setPlaceholder(I18n.t("workforce.site.select.placeholder"));
        siteField.setTooltipText(I18n.t("workforce.dialog.tooltip.site"));
        siteField.setRequired(true);
        siteField.setItemLabelGenerator(site -> site.getCode() + " — " + site.getName());
        skillsField.setLabel(I18n.t("position.field.skills"));
        skillsField.setTooltipText(I18n.t("position.dialog.tooltip.skills"));
        skillsField.setItemLabelGenerator(skill -> skill.getCode() + " — " + skill.getName());
        activeField.setLabel(I18n.t("position.field.active"));
        activeField.setTooltipText(I18n.t("workforce.dialog.tooltip.active"));

        FormLayout form = WorkforceDialogLayout.responsiveForm();
        form.add(nameField, siteField);
        form.add(colorField, skillsField);
        form.add(activeField);
        return form;
    }

    private void loadReferences(SiteFeignService siteService, SkillFeignService skillService) {
        try {
            List<SiteDto> sites = requireContent(siteService.findAll(0, 1000), "sites");
            List<SkillDto> skills = requireContent(skillService.findAll(0, 1000), "skills");
            List<SiteDto> activeSites = sites.stream()
                    .filter(site -> Boolean.TRUE.equals(site.getActive()))
                    .toList();
            siteField.setItems(activeSites);
            skillsField.setItems(skills);
            if (activeSites.isEmpty()) {
                AppNotifications.error(I18n.t("workforce.site.none.active"));
            }
            referencesLoaded = true;
        } catch (Exception ex) {
            log.error("Failed to load position form reference data", ex);
            AppNotifications.error(I18n.t("position.dialog.references.error",
                    eu.isygoit.ui.plan.workforce.views.common.ServiceErrors.message(ex)));
        }
    }

    private void fillForm() {
        if (original == null) {
            activeField.setValue(true);
            return;
        }
        nameField.setValue(nvl(original.getName()));
        colorField.setValue(nvl(original.getColor()));
        if (original.getSite() != null) {
            siteField.setValue(original.getSite());
        }
        skillsField.setValue(original.getRequiredSkills() == null
                ? Set.of() : new LinkedHashSet<>(original.getRequiredSkills()));
        activeField.setValue(Boolean.TRUE.equals(original.getActive()));
    }

    @Override
    protected boolean onOk() {
        if (!referencesLoaded) {
            append(I18n.t("position.dialog.references.error", ""));
            return false;
        }
        String name = nvl(nameField.getValue()).trim();
        String color = nvl(colorField.getValue()).trim();
        if (!StringUtils.hasText(name) || siteField.getValue() == null) {
            append(I18n.t("position.error.required"));
            return false;
        }
        if (StringUtils.hasText(color) && !color.matches("^#[0-9A-Fa-f]{6}$")) {
            append(I18n.t("position.error.color.invalid"));
            return false;
        }

        PositionDto dto = original == null ? new PositionDto() : original;
        dto.setName(name);
        dto.setSite(siteField.getValue());
        dto.setColor(StringUtils.hasText(color) ? color : null);
        dto.setRequiredSkills(new LinkedHashSet<>(skillsField.getValue()));
        dto.setActive(activeField.getValue());
        parentView.showLoading(true);
        try {
            ResponseEntity<PositionDto> response = original == null
                    ? service.create(dto)
                    : service.update(dto.getId(), dto);
            if (response == null || !response.getStatusCode().is2xxSuccessful()) {
                append(I18n.t("position.dialog.save.error",
                        eu.isygoit.ui.plan.workforce.views.common.ServiceErrors.responseMessage(response)));
                return false;
            }
            append(I18n.t(original == null
                    ? "position.dialog.create.success" : "position.dialog.update.success"));
            return true;
        } catch (Exception ex) {
            log.error("Failed to save position", ex);
            append(I18n.t("position.dialog.save.error",
                    eu.isygoit.ui.plan.workforce.views.common.ServiceErrors.message(ex)));
            return false;
        } finally {
            parentView.showLoading(false);
        }
    }

    private static <T> List<T> requireContent(ResponseEntity<PaginatedResponseDto<T>> response, String label) {
        if (response == null || !response.getStatusCode().is2xxSuccessful()
                || response.getBody() == null || response.getBody().getContent() == null) {
            throw new IllegalStateException("No " + label + " response");
        }
        return response.getBody().getContent();
    }

    private static String nvl(String value) {
        return value == null ? "" : value;
    }
}
