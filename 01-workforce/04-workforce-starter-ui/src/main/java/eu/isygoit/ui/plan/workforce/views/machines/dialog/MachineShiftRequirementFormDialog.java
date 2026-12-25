package eu.isygoit.ui.plan.workforce.views.machines.dialog;

import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.combobox.MultiSelectComboBox;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.textfield.IntegerField;
import eu.isygoit.dto.common.PaginatedResponseDto;
import eu.isygoit.dto.data.*;
import eu.isygoit.enums.CoverageDayType;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.workforce.*;
import eu.isygoit.ui.common.dialog.AbstractEditionDialog;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceDialogLayout;
import eu.isygoit.ui.plan.workforce.views.machines.MachineShiftRequirementView;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;

import java.util.*;

@Slf4j
public final class MachineShiftRequirementFormDialog extends AbstractEditionDialog {
    private final MachineShiftRequirementView parent;
    private final MachineShiftRequirementFeignService service;
    private final MachineShiftRequirementDto original;
    private final ComboBox<MachineDto> machine = new ComboBox<>();
    private final ComboBox<ShiftTemplateDto> shift = new ComboBox<>();
    private final ComboBox<CoverageDayType> dayType = new ComboBox<>();
    private final DatePicker startDate = new DatePicker();
    private final DatePicker endDate = new DatePicker();
    private final IntegerField operatorCount = new IntegerField();
    private final MultiSelectComboBox<SkillDto> skills = new MultiSelectComboBox<>();
    private final IntegerField skillLevel = new IntegerField();
    private final MultiSelectComboBox<QualificationDto> qualifications = new MultiSelectComboBox<>();
    private final Checkbox active = new Checkbox();
    private List<MachineDto> allMachines = List.of();
    private List<ShiftTemplateDto> allShifts = List.of();
    private final Map<Long, Integer> originalSkillLevels = new HashMap<>();
    private Integer initialSkillLevel;
    private boolean referencesLoaded;

    public MachineShiftRequirementFormDialog(MachineShiftRequirementView parent,
                                      MachineShiftRequirementFeignService service,
                                      MachineFeignService machineService,
                                      ShiftTemplateFeignService shiftService,
                                      SkillFeignService skillService,
                                      QualificationFeignService qualificationService,
                                      MachineShiftRequirementDto original, Runnable onSuccess) {
        super(I18n.t(original == null ? "machine.requirement.dialog.create"
                : "machine.requirement.dialog.update"), onSuccess);
        this.parent = parent;
        this.service = service;
        this.original = original;
        setOkButtonText(I18n.t("machine.dialog.save"));
        WorkforceDialogLayout.size(this, WorkforceDialogLayout.WIDTH_L);
        addContent(buildForm());
        loadReferences(machineService, shiftService, skillService, qualificationService);
        fillForm();
    }

    private FormLayout buildForm() {
        machine.setLabel(I18n.t("machine.field.name"));
        machine.setItemLabelGenerator(value -> value.getCode() == null || value.getCode().isBlank()
                ? value.getName() : value.getCode() + " — " + value.getName());
        shift.setLabel(I18n.t("coverage.field.shift"));
        shift.setItemLabelGenerator(value -> value.getName() + " (" + value.getStartTime() + "–"
                + value.getEndTime() + ")");
        dayType.setLabel(I18n.t("coverage.field.dayType"));
        dayType.setItems(CoverageDayType.values());
        dayType.setItemLabelGenerator(value ->
                I18n.t("coverage.dayType." + value.name().toLowerCase(Locale.ROOT)));
        startDate.setLabel(I18n.t("coverage.field.startDate"));
        endDate.setLabel(I18n.t("coverage.field.endDate"));
        operatorCount.setLabel(I18n.t("machine.requirement.operators"));
        operatorCount.setMin(1);
        operatorCount.setStepButtonsVisible(true);
        skills.setLabel(I18n.t("coverage.field.skills"));
        skills.setItemLabelGenerator(value -> value.getCode() + " — " + value.getName());
        skillLevel.setLabel(I18n.t("coverage.field.skillLevel"));
        skillLevel.setMin(1);
        skillLevel.setMax(5);
        qualifications.setLabel(I18n.t("machine.requirement.qualifications"));
        qualifications.setItemLabelGenerator(value -> value.getCode() + " — " + value.getName());
        active.setLabel(I18n.t("machine.field.active"));
        machine.addValueChangeListener(event -> filterShifts());

        FormLayout form = WorkforceDialogLayout.responsiveForm();
        form.add(machine, shift, dayType, startDate, endDate, operatorCount,
                skills, skillLevel, qualifications, active);
        return form;
    }

    private void loadReferences(MachineFeignService machineService, ShiftTemplateFeignService shiftService,
                                SkillFeignService skillService, QualificationFeignService qualificationService) {
        try {
            allMachines = requireContent(machineService.findAll(0, 1000), "machines");
            allShifts = requireContent(shiftService.findAll(0, 1000), "shift templates");
            List<SkillDto> allSkills = requireContent(skillService.findAll(0, 1000), "skills");
            List<QualificationDto> allQualifications =
                    requireContent(qualificationService.findAll(0, 1000), "qualifications");
            List<MachineDto> machineItems = new ArrayList<>(allMachines.stream()
                    .filter(value -> Boolean.TRUE.equals(value.getActive())).toList());
            if (original != null && original.getMachine() != null
                    && machineItems.stream().noneMatch(value -> Objects.equals(
                    value.getId(), original.getMachine().getId()))) {
                machineItems.add(original.getMachine());
            }
            machine.setItems(machineItems);
            List<SkillDto> skillItems = new ArrayList<>(allSkills.stream()
                    .filter(value -> Boolean.TRUE.equals(value.getActive())).toList());
            List<QualificationDto> qualificationItems = new ArrayList<>(allQualifications.stream()
                    .filter(value -> Boolean.TRUE.equals(value.getActive())).toList());
            if (original != null) {
                if (original.getSkillNeeds() != null) {
                    original.getSkillNeeds().stream().map(CoverageSkillNeedDto::getSkill)
                            .filter(Objects::nonNull).filter(value -> skillItems.stream()
                                    .noneMatch(item -> Objects.equals(item.getId(), value.getId())))
                            .forEach(skillItems::add);
                }
                if (original.getQualificationNeeds() != null) {
                    original.getQualificationNeeds().stream().map(MachineQualificationNeedDto::getQualification)
                            .filter(Objects::nonNull).filter(value -> qualificationItems.stream()
                                    .noneMatch(item -> Objects.equals(item.getId(), value.getId())))
                            .forEach(qualificationItems::add);
                }
            }
            skills.setItems(skillItems);
            qualifications.setItems(qualificationItems);
            referencesLoaded = true;
        } catch (Exception exception) {
            log.error("Failed to load machine shift requirement references", exception);
            append(I18n.t("machine.requirement.dialog.references.error",
                    eu.isygoit.ui.plan.workforce.views.common.ServiceErrors.message(exception)));
        }
    }

    private void filterShifts() {
        Long siteId = machine.getValue() == null || machine.getValue().getSite() == null
                ? null : machine.getValue().getSite().getId();
        List<ShiftTemplateDto> available = allShifts.stream()
                .filter(value -> Boolean.TRUE.equals(value.getActive()) && value.getSite() != null
                        && Objects.equals(value.getSite().getId(), siteId))
                .toList();
        if (original != null && original.getShiftTemplate() != null
                && available.stream().noneMatch(value -> Objects.equals(value.getId(),
                original.getShiftTemplate().getId()))) {
            available = new ArrayList<>(available);
            available.add(original.getShiftTemplate());
        }
        shift.setItems(available);
    }

    private void fillForm() {
        if (original == null) {
            operatorCount.setValue(1);
            skillLevel.setValue(1);
            active.setValue(true);
            return;
        }
        if (original.getMachine() != null) {
            machine.setValue(original.getMachine());
            filterShifts();
        }
        shift.setValue(original.getShiftTemplate());
        dayType.setValue(original.getDayType());
        startDate.setValue(original.getStartDate());
        endDate.setValue(original.getEndDate());
        operatorCount.setValue(original.getOperatorCount());
        if (original.getSkillNeeds() != null) {
            Set<SkillDto> selectedSkills = new LinkedHashSet<>();
            for (CoverageSkillNeedDto need : original.getSkillNeeds()) {
                if (need.getSkill() != null) {
                    selectedSkills.add(need.getSkill());
                    if (need.getSkill().getId() != null && need.getMinimumLevel() != null) {
                        originalSkillLevels.put(need.getSkill().getId(), need.getMinimumLevel());
                    }
                }
            }
            initialSkillLevel = originalSkillLevels.values().stream().findFirst().orElse(1);
            skillLevel.setValue(initialSkillLevel);
            skills.setValue(selectedSkills);
        }
        if (original.getQualificationNeeds() != null) {
            Set<QualificationDto> selectedQualifications = new LinkedHashSet<>();
            original.getQualificationNeeds().stream().map(MachineQualificationNeedDto::getQualification)
                    .filter(Objects::nonNull).forEach(selectedQualifications::add);
            qualifications.setValue(selectedQualifications);
        }
        active.setValue(Boolean.TRUE.equals(original.getActive()));
    }

    private MachineShiftRequirementDto toDto() {
        MachineShiftRequirementDto dto = new MachineShiftRequirementDto();
        if (original != null) dto.setId(original.getId());
        dto.setMachine(machine.getValue());
        dto.setShiftTemplate(shift.getValue());
        dto.setDayType(dayType.getValue());
        dto.setStartDate(startDate.getValue());
        dto.setEndDate(endDate.getValue());
        dto.setOperatorCount(operatorCount.getValue());
        int level = skillLevel.getValue() == null ? 1 : skillLevel.getValue();
        boolean levelChanged = original != null && !Objects.equals(level, initialSkillLevel);
        dto.setSkillNeeds(skills.getValue().stream()
                .map(skill -> {
                    Integer existingLevel = skill.getId() == null ? null : originalSkillLevels.get(skill.getId());
                    return new CoverageSkillNeedDto(skill,
                            existingLevel != null && !levelChanged ? existingLevel : level);
                }).toList());
        dto.setQualificationNeeds(qualifications.getValue().stream()
                .map(value -> new MachineQualificationNeedDto(value)).toList());
        dto.setActive(active.getValue());
        return dto;
    }

    @Override
    protected boolean onOk() {
        if (!referencesLoaded || machine.getValue() == null || shift.getValue() == null
                || operatorCount.getValue() == null || operatorCount.getValue() < 1) {
            append(I18n.t("machine.requirement.error.required"));
            return false;
        }
        if ((startDate.getValue() == null) != (endDate.getValue() == null)
                || (startDate.getValue() == null && dayType.getValue() == null)
                || (startDate.getValue() != null && endDate.getValue().isBefore(startDate.getValue()))) {
            append(I18n.t("coverage.error.period"));
            return false;
        }
        if (!skills.getValue().isEmpty()
                && (skillLevel.getValue() == null || skillLevel.getValue() < 1 || skillLevel.getValue() > 5)) {
            append(I18n.t("coverage.error.skillLevel"));
            return false;
        }
        parent.showLoading(true);
        try {
            MachineShiftRequirementDto dto = toDto();
            ResponseEntity<MachineShiftRequirementDto> response = original == null
                    ? service.create(dto) : service.update(dto.getId(), dto);
            if (response == null || !response.getStatusCode().is2xxSuccessful()) {
                append(I18n.t("machine.dialog.save.error",
                        eu.isygoit.ui.plan.workforce.views.common.ServiceErrors.responseMessage(response)));
                return false;
            }
            append(I18n.t("machine.dialog.save.success"));
            return true;
        } catch (Exception exception) {
            log.error("Failed to save machine shift requirement", exception);
            append(I18n.t("machine.dialog.save.error",
                    eu.isygoit.ui.plan.workforce.views.common.ServiceErrors.message(exception)));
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
