package eu.isygoit.ui.plan.workforce.views.coverage.dialog;

import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.combobox.MultiSelectComboBox;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.textfield.IntegerField;
import eu.isygoit.dto.common.PaginatedResponseDto;
import eu.isygoit.dto.data.*;
import eu.isygoit.enums.CoverageDayType;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.workforce.*;
import eu.isygoit.ui.common.dialog.AbstractEditionDialog;
import eu.isygoit.ui.common.notification.AppNotifications;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceDialogLayout;
import eu.isygoit.ui.plan.workforce.views.coverage.CoverageRequirementView;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;

import java.util.*;

@Slf4j
public final class CoverageRequirementFormDialog extends AbstractEditionDialog {
    private final CoverageRequirementView parent;
    private final CoverageRequirementFeignService service;
    private final CoverageRequirementDto original;
    private final ComboBox<SiteDto> site = new ComboBox<>();
    private final ComboBox<PositionDto> position = new ComboBox<>();
    private final ComboBox<ShiftTemplateDto> shift = new ComboBox<>();
    private final ComboBox<CoverageDayType> dayType = new ComboBox<>();
    private final DatePicker startDate = new DatePicker();
    private final DatePicker endDate = new DatePicker();
    private final IntegerField minimum = new IntegerField();
    private final IntegerField target = new IntegerField();
    private final IntegerField maximum = new IntegerField();
    private final MultiSelectComboBox<SkillDto> skills = new MultiSelectComboBox<>();
    private final IntegerField skillLevel = new IntegerField();
    private final Checkbox active = new Checkbox();
    private final Span assessmentMessage = new Span();
    private List<PositionDto> allPositions = List.of();
    private List<ShiftTemplateDto> allShifts = List.of();
    private boolean referencesLoaded;
    private boolean assessing;

    public CoverageRequirementFormDialog(CoverageRequirementView parent, CoverageRequirementFeignService service,
                                  SiteFeignService sites, PositionFeignService positions,
                                  ShiftTemplateFeignService shifts, SkillFeignService skillService,
                                  CoverageRequirementDto original, Runnable onSuccess) {
        super(I18n.t(original == null ? "coverage.dialog.create" : "coverage.dialog.update"), onSuccess);
        this.parent = parent;
        this.service = service;
        this.original = original;
        setOkButtonText(I18n.t("coverage.dialog.save"));
        WorkforceDialogLayout.size(this, WorkforceDialogLayout.WIDTH_L);
        addContent(buildForm());
        loadReferences(sites, positions, shifts, skillService);
        fillForm();
    }

    private FormLayout buildForm() {
        site.setLabel(I18n.t("coverage.field.site"));
        site.setPlaceholder(I18n.t("workforce.site.select.placeholder"));
        site.setItemLabelGenerator(value -> value.getCode() + " — " + value.getName());
        position.setLabel(I18n.t("coverage.field.position"));
        shift.setLabel(I18n.t("coverage.field.shift"));
        dayType.setLabel(I18n.t("coverage.field.dayType"));
        dayType.setItems(CoverageDayType.values());
        dayType.setItemLabelGenerator(value -> I18n.t("coverage.dayType." + value.name().toLowerCase(Locale.ROOT)));
        startDate.setLabel(I18n.t("coverage.field.startDate"));
        endDate.setLabel(I18n.t("coverage.field.endDate"));
        minimum.setLabel(I18n.t("coverage.field.minimum"));
        target.setLabel(I18n.t("coverage.field.target"));
        maximum.setLabel(I18n.t("coverage.field.maximum"));
        for (IntegerField field : List.of(minimum, target, maximum)) {
            field.setMin(0);
            field.setStepButtonsVisible(true);
            field.addValueChangeListener(event -> updateAssessment());
        }
        skills.setLabel(I18n.t("coverage.field.skills"));
        skillLevel.setLabel(I18n.t("coverage.field.skillLevel"));
        skillLevel.setMin(1);
        skillLevel.setMax(5);
        skillLevel.setValue(1);
        skillLevel.addValueChangeListener(event -> updateAssessment());
        active.setLabel(I18n.t("coverage.field.active"));
        site.setTooltipText(I18n.t("coverage.tooltip.site"));
        position.setTooltipText(I18n.t("coverage.tooltip.position"));
        shift.setTooltipText(I18n.t("coverage.tooltip.shift"));
        dayType.setTooltipText(I18n.t("coverage.tooltip.dayType"));
        startDate.setTooltipText(I18n.t("coverage.tooltip.startDate"));
        endDate.setTooltipText(I18n.t("coverage.tooltip.endDate"));
        minimum.setTooltipText(I18n.t("coverage.tooltip.minimum"));
        target.setTooltipText(I18n.t("coverage.tooltip.target"));
        maximum.setTooltipText(I18n.t("coverage.tooltip.maximum"));
        skills.setTooltipText(I18n.t("coverage.tooltip.skills"));
        skillLevel.setTooltipText(I18n.t("coverage.tooltip.skillLevel"));
        active.setTooltipText(I18n.t("coverage.tooltip.active"));
        assessmentMessage.getElement().getThemeList().add("badge");
        site.addValueChangeListener(event -> filterReferences());
        position.addValueChangeListener(event -> updateAssessment());
        shift.addValueChangeListener(event -> updateAssessment());
        dayType.addValueChangeListener(event -> updateAssessment());
        startDate.addValueChangeListener(event -> updateAssessment());
        endDate.addValueChangeListener(event -> updateAssessment());
        skills.addValueChangeListener(event -> updateAssessment());

        FormLayout form = WorkforceDialogLayout.responsiveForm();
        form.add(site, position, shift, dayType, startDate, endDate,
                minimum, target, maximum, skills, skillLevel, active, assessmentMessage);
        return form;
    }

    private void loadReferences(SiteFeignService siteService, PositionFeignService positionService,
                                ShiftTemplateFeignService shiftService, SkillFeignService skillService) {
        try {
            List<SiteDto> siteItems = requireContent(siteService.findAll(0, 1000), "sites");
            allPositions = requireContent(positionService.findAll(0, 1000), "positions");
            allShifts = requireContent(shiftService.findAll(0, 1000), "shift templates");
            List<SkillDto> skillItems = requireContent(skillService.findAll(0, 1000), "skills");
            List<SiteDto> activeSites = siteItems.stream()
                    .filter(value -> Boolean.TRUE.equals(value.getActive()))
                    .toList();
            site.setItems(activeSites);
            skills.setItems(skillItems.stream().filter(value -> Boolean.TRUE.equals(value.getActive())).toList());
            position.setItemLabelGenerator(value -> value.getCode() + " — " + value.getName());
            shift.setItemLabelGenerator(value -> value.getName() + " (" + value.getStartTime() + "–" + value.getEndTime() + ")");
            skills.setItemLabelGenerator(value -> value.getCode() + " — " + value.getName());
            if (activeSites.isEmpty()) {
                AppNotifications.error(I18n.t("workforce.site.none.active"));
            }
            referencesLoaded = true;
        } catch (Exception ex) {
            log.error("Failed to load coverage requirement reference data", ex);
            AppNotifications.error(I18n.t("coverage.dialog.references.error",
                    eu.isygoit.ui.plan.workforce.views.common.ServiceErrors.message(ex)));
        }
    }

    private void filterReferences() {
        Long siteId = site.getValue() == null ? null : site.getValue().getId();
        position.setItems(allPositions.stream().filter(value -> Boolean.TRUE.equals(value.getActive())
                && value.getSite() != null && Objects.equals(value.getSite().getId(), siteId)).toList());
        shift.setItems(allShifts.stream().filter(value -> Boolean.TRUE.equals(value.getActive())
                && value.getSite() != null && Objects.equals(value.getSite().getId(), siteId)).toList());
        updateAssessment();
    }

    private void fillForm() {
        if (original == null) {
            minimum.setValue(1);
            target.setValue(1);
            maximum.setValue(1);
            active.setValue(true);
            return;
        }
        site.setValue(original.getSite());
        filterReferences();
        position.setValue(original.getPosition());
        shift.setValue(original.getShiftTemplate());
        dayType.setValue(original.getDayType());
        startDate.setValue(original.getStartDate());
        endDate.setValue(original.getEndDate());
        minimum.setValue(original.getMinimum());
        target.setValue(original.getTarget());
        maximum.setValue(original.getMaximum());
        if (original.getSkillNeeds() != null) {
            Set<SkillDto> selected = new LinkedHashSet<>();
            for (CoverageSkillNeedDto need : original.getSkillNeeds()) {
                if (need.getSkill() != null) selected.add(need.getSkill());
                if (need.getMinimumLevel() != null) skillLevel.setValue(need.getMinimumLevel());
            }
            skills.setValue(selected);
        }
        active.setValue(Boolean.TRUE.equals(original.getActive()));
        updateAssessment();
    }

    private void updateAssessment() {
        if (assessing || !referencesLoaded || site.getValue() == null || position.getValue() == null
                || shift.getValue() == null || minimum.getValue() == null || target.getValue() == null
                || maximum.getValue() == null) {
            return;
        }
        CoverageRequirementDto draft = toDto(false);
        try {
            assessing = true;
            CoverageRequirementDto result = service.assess(draft);
            if (result != null && Boolean.TRUE.equals(result.getQualifiedEmployeeWarning())) {
                assessmentMessage.setText(I18n.t("coverage.warning.noQualifiedEmployee"));
                assessmentMessage.getElement().getThemeList().add("error");
            } else if (result != null) {
                assessmentMessage.setText(I18n.t("coverage.assessment.qualified",
                        String.valueOf(result.getQualifiedEmployeeCount())));
                assessmentMessage.getElement().getThemeList().remove("error");
            }
        } catch (Exception ex) {
            assessmentMessage.setText(I18n.t("coverage.assessment.unavailable"));
        } finally {
            assessing = false;
        }
    }

    private CoverageRequirementDto toDto(boolean includeId) {
        CoverageRequirementDto dto = new CoverageRequirementDto();
        if (includeId && original != null) dto.setId(original.getId());
        dto.setSite(site.getValue());
        dto.setPosition(position.getValue());
        dto.setShiftTemplate(shift.getValue());
        dto.setDayType(dayType.getValue());
        dto.setStartDate(startDate.getValue());
        dto.setEndDate(endDate.getValue());
        dto.setMinimum(minimum.getValue());
        dto.setTarget(target.getValue());
        dto.setMaximum(maximum.getValue());
        int level = skillLevel.getValue() == null ? 1 : skillLevel.getValue();
        dto.setSkillNeeds(skills.getValue().stream()
                .map(skill -> new CoverageSkillNeedDto(skill, level)).toList());
        dto.setActive(active.getValue());
        return dto;
    }

    @Override
    protected boolean onOk() {
        if (!referencesLoaded || site.getValue() == null || position.getValue() == null || shift.getValue() == null
                || minimum.getValue() == null || target.getValue() == null || maximum.getValue() == null) {
            append(I18n.t("coverage.error.required"));
            return false;
        }
        if (minimum.getValue() < 0 || target.getValue() < minimum.getValue()
                || maximum.getValue() < target.getValue()) {
            append(I18n.t("coverage.error.counts"));
            return false;
        }
        if ((startDate.getValue() == null) != (endDate.getValue() == null)
                || (startDate.getValue() == null && dayType.getValue() == null)
                || (startDate.getValue() != null && endDate.getValue().isBefore(startDate.getValue()))) {
            append(I18n.t("coverage.error.period"));
            return false;
        }
        if (skillLevel.getValue() == null || skillLevel.getValue() < 1 || skillLevel.getValue() > 5) {
            append(I18n.t("coverage.error.skillLevel"));
            return false;
        }
        CoverageRequirementDto dto = toDto(true);
        parent.showLoading(true);
        try {
            ResponseEntity<CoverageRequirementDto> response = original == null
                    ? service.create(dto) : service.update(dto.getId(), dto);
            if (response == null || !response.getStatusCode().is2xxSuccessful()) {
                append(I18n.t("coverage.dialog.save.error",
                        eu.isygoit.ui.plan.workforce.views.common.ServiceErrors.responseMessage(response)));
                return false;
            }
            append(I18n.t("coverage.dialog.save.success"));
            return true;
        } catch (Exception ex) {
            log.error("Failed to save coverage requirement", ex);
            append(I18n.t("coverage.dialog.save.error",
                    eu.isygoit.ui.plan.workforce.views.common.ServiceErrors.message(ex)));
            return false;
        } finally {
            parent.showLoading(false);
        }
    }

    private static <T> List<T> requireContent(ResponseEntity<PaginatedResponseDto<T>> response, String name) {
        if (response == null || !response.getStatusCode().is2xxSuccessful()
                || response.getBody() == null || response.getBody().getContent() == null) {
            throw new IllegalStateException("No " + name + " response");
        }
        return response.getBody().getContent();
    }
}
