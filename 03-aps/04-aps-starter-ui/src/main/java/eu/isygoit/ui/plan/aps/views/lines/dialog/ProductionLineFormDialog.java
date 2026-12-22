package eu.isygoit.ui.plan.aps.views.lines.dialog;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.combobox.MultiSelectComboBox;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.tabs.TabSheet;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.textfield.TextField;
import eu.isygoit.dto.data.LineShiftDto;
import eu.isygoit.dto.data.MaterialDto;
import eu.isygoit.dto.data.ProductionLineDto;
import eu.isygoit.dto.data.ProjectDto;
import eu.isygoit.enums.TargetPeriod;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.aps.ProductionLineFeignService;
import eu.isygoit.plan.feign.aps.MaterialFeignService;
import eu.isygoit.plan.feign.aps.ProjectFeignService;
import eu.isygoit.plan.feign.workforce.WorkforceMachineFeignService;
import eu.isygoit.plan.feign.workforce.WorkforceMachineRef;
import eu.isygoit.plan.feign.workforce.WorkforceShiftTemplateFeignService;
import eu.isygoit.plan.feign.workforce.WorkforceShiftTemplateRef;
import eu.isygoit.plan.feign.workforce.WorkforceSkillFeignService;
import eu.isygoit.plan.feign.workforce.WorkforceSkillRef;
import eu.isygoit.ui.common.dialog.AbstractEditionDialog;
import eu.isygoit.ui.plan.aps.views.common.ApsDialogLayout;
import eu.isygoit.ui.plan.aps.views.lines.LineDependenciesEditor;
import eu.isygoit.ui.plan.aps.views.lines.LineMaterialFlowsEditor;
import eu.isygoit.ui.plan.aps.views.lines.LineNeedsEditor;
import eu.isygoit.ui.plan.aps.views.lines.ProductionLineView;
import eu.isygoit.ui.plan.aps.views.common.ApsDialogTabs;
import eu.isygoit.ui.plan.aps.views.common.ApsFieldHelp;
import eu.isygoit.ui.plan.aps.views.common.ServiceErrors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Create / edit a production line in four tabs: general data, machines (needs and compatible machines), dependencies on
 * other lines, material flows, and advanced options (allowed shifts, series class, supervisor). Workforce owns the
 * sites, machines, skills and shifts; APS owns the projects, lines and materials. The whole line is saved in one request.
 */
@Slf4j
public final class ProductionLineFormDialog extends AbstractEditionDialog {

    private static final int TAB_DEPENDENCIES = 2;
    private static final int TAB_MATERIALS = 3;

    private final ProductionLineView parent;
    private final ProductionLineFeignService service;
    private final MaterialFeignService materialService;
    private final ProductionLineDto original;

    private final ComboBox<ProjectDto> project = new ComboBox<>();
    private final TextField code = new TextField();
    private final TextField name = new TextField();
    private final TextField outputLabel = new TextField();
    private final TextField unit = new TextField();
    private final IntegerField rate = new IntegerField();
    private final IntegerField target = new IntegerField();
    private final ComboBox<TargetPeriod> targetPeriod = new ComboBox<>();
    private final IntegerField yieldPercent = new IntegerField();
    private final Checkbox active = new Checkbox();
    private final LineNeedsEditor needs = new LineNeedsEditor();
    private final LineDependenciesEditor dependencies = new LineDependenciesEditor();
    private final LineMaterialFlowsEditor materialFlows = new LineMaterialFlowsEditor();
    private final MultiSelectComboBox<WorkforceShiftTemplateRef> shifts = new MultiSelectComboBox<>();
    private final TextField setupClass = new TextField();
    private final ComboBox<WorkforceSkillRef> supervisorSkill = new ComboBox<>();
    private final IntegerField supervisorLevel = new IntegerField();
    private final TabSheet tabs = ApsDialogTabs.create();

    private List<ProjectDto> allProjects = List.of();
    private List<WorkforceMachineRef> allMachines = List.of();
    private List<WorkforceShiftTemplateRef> allShifts = List.of();
    private List<ProductionLineDto> allLines = List.of();
    private List<MaterialDto> allMaterials = List.of();
    private boolean referencesLoaded;

    public ProductionLineFormDialog(ProductionLineView parent, ProductionLineFeignService service,
                             MaterialFeignService materialService,
                             ProjectFeignService projectService, WorkforceMachineFeignService machineService,
                             WorkforceSkillFeignService skillService, WorkforceShiftTemplateFeignService shiftService,
                             ProductionLineDto original, Runnable onSuccess) {
        super(I18n.t(original == null ? "aps.line.dialog.create" : "aps.line.dialog.update"), onSuccess);
        this.parent = parent;
        this.service = service;
        this.materialService = materialService;
        this.original = original;
        setOkButtonText(I18n.t("aps.line.dialog.save"));
        ApsDialogLayout.size(this, ApsDialogLayout.WIDTH_L);
        configureFields();
        tabs.add(I18n.t("aps.line.tab.general"), page(generalForm()));
        tabs.add(I18n.t("aps.line.tab.machines"), page(needs));
        tabs.add(I18n.t("aps.line.tab.dependencies"), page(dependencies));
        tabs.add(I18n.t("aps.line.tab.materials"), page(materialFlows));
        tabs.add(I18n.t("aps.line.tab.advanced"), page(advancedForm()));
        addContent(tabs);
        loadReferences(projectService, machineService, skillService, shiftService);
        fillForm();
    }

    private static Component page(Component content) {
        VerticalLayout page = new VerticalLayout(content);
        page.setPadding(false);
        page.setSpacing(false);
        page.setWidthFull();
        page.addClassName("wams-dialog-tab-content");
        return page;
    }

    private void configureFields() {
        project.setLabel(I18n.t("aps.line.field.project"));
        project.setItemLabelGenerator(value -> value.getName());
        project.setRequiredIndicatorVisible(true);
        project.addValueChangeListener(event -> applyProjectSite());
        code.setLabel(I18n.t("aps.line.field.code"));
        code.setReadOnly(true);
        name.setLabel(I18n.t("aps.line.field.name"));
        name.setRequiredIndicatorVisible(true);
        name.setMaxLength(100);
        outputLabel.setLabel(I18n.t("aps.line.field.output"));
        outputLabel.setMaxLength(100);
        unit.setLabel(I18n.t("aps.line.field.unit"));
        unit.setMaxLength(30);
        rate.setLabel(I18n.t("aps.line.field.rate"));
        rate.setMin(1);
        rate.setStepButtonsVisible(true);
        rate.setRequiredIndicatorVisible(true);
        target.setLabel(I18n.t("aps.line.field.target"));
        target.setMin(1);
        targetPeriod.setLabel(I18n.t("aps.line.field.targetPeriod"));
        targetPeriod.setItems(TargetPeriod.values());
        targetPeriod.setItemLabelGenerator(value -> I18n.t("aps.period." + value.name()));
        targetPeriod.setClearButtonVisible(true);
        yieldPercent.setLabel(I18n.t("aps.line.field.yield"));
        yieldPercent.setMin(1);
        yieldPercent.setMax(100);
        yieldPercent.setStepButtonsVisible(true);
        active.setLabel(I18n.t("aps.line.field.active"));
        shifts.setLabel(I18n.t("aps.line.field.shifts"));
        shifts.setItemLabelGenerator(value -> value.getName());
        setupClass.setLabel(I18n.t("aps.line.field.setupClass"));
        setupClass.setMaxLength(50);
        supervisorSkill.setLabel(I18n.t("aps.line.field.supervisorSkill"));
        supervisorSkill.setItemLabelGenerator(value -> value.getCode() + " — " + value.getName());
        supervisorSkill.setClearButtonVisible(true);
        supervisorLevel.setLabel(I18n.t("aps.line.field.supervisorLevel"));
        supervisorLevel.setMin(1);
        supervisorLevel.setMax(5);
        supervisorLevel.setStepButtonsVisible(true);
    }

    private FormLayout generalForm() {
        FormLayout form = ApsDialogLayout.responsiveForm();
        form.add(project, code, name,
                ApsFieldHelp.of(outputLabel, I18n.t("aps.line.help.output")), unit,
                ApsFieldHelp.of(rate, I18n.t("aps.line.help.rate")),
                ApsFieldHelp.of(target, I18n.t("aps.line.help.target")),
                targetPeriod,
                ApsFieldHelp.of(yieldPercent, I18n.t("aps.line.help.yield")), active);
        return form;
    }

    private FormLayout advancedForm() {
        FormLayout form = ApsDialogLayout.responsiveForm();
        form.add(ApsFieldHelp.of(shifts, I18n.t("aps.line.help.shifts")),
                ApsFieldHelp.of(setupClass, I18n.t("aps.line.help.setupClass")),
                ApsFieldHelp.of(supervisorSkill, I18n.t("aps.line.help.supervisor")), supervisorLevel);
        return form;
    }

    private void loadReferences(ProjectFeignService projectService, WorkforceMachineFeignService machineService,
                                WorkforceSkillFeignService skillService,
                                WorkforceShiftTemplateFeignService shiftService) {
        try {
            allProjects = content(projectService.findAllList(), "projects").stream()
                    .filter(value -> Boolean.TRUE.equals(value.getActive())).toList();
            allMachines = content(machineService.findAllList(), "machines").stream()
                    .filter(value -> Boolean.TRUE.equals(value.getActive())).toList();
            allShifts = content(shiftService.findAllList(), "shifts").stream()
                    .filter(value -> Boolean.TRUE.equals(value.getActive())).toList();
            List<WorkforceSkillRef> skills = content(skillService.findAllList(), "skills").stream()
                    .filter(value -> Boolean.TRUE.equals(value.getActive())).toList();
            allLines = content(service.findAllList(), "lines").stream()
                    .filter(value -> Boolean.TRUE.equals(value.getActive())).toList();
            allMaterials = content(materialService.findAllList(), "materials").stream()
                    .filter(value -> Boolean.TRUE.equals(value.getActive())).toList();
            List<ProjectDto> projectItems = new ArrayList<>(allProjects);
            if (original != null && original.getProject() != null && projectItems.stream()
                    .noneMatch(value -> Objects.equals(value.getId(), original.getProject().getId()))) {
                projectItems.add(original.getProject());
            }
            project.setItems(projectItems);
            supervisorSkill.setItems(skills);
            referencesLoaded = true;
        } catch (Exception exception) {
            log.error("Failed to load the references of the production line form", exception);
            append(I18n.t("aps.references.error", exception.getMessage()));
        }
    }

    private static <T> List<T> content(ResponseEntity<List<T>> response, String what) {
        if (response == null || !response.getStatusCode().is2xxSuccessful() || response.getBody() == null) {
            throw new IllegalStateException("No " + what + " response");
        }
        return response.getBody();
    }

    /**
     * The machines, shifts and upstream lines that can be chosen are those of the site of the selected project.
     */
    private void applyProjectSite() {
        ProjectDto selected = project.getValue();
        Long siteId = selected == null ? null : selected.getSiteId();
        needs.setCandidates(allMachines.stream()
                .filter(value -> value.getSite() != null && Objects.equals(value.getSite().getId(), siteId)).toList());
        List<WorkforceShiftTemplateRef> siteShifts = allShifts.stream()
                .filter(value -> value.getSite() != null && Objects.equals(value.getSite().getId(), siteId)).toList();
        Set<WorkforceShiftTemplateRef> keep = shifts.getValue().stream()
                .filter(value -> siteShifts.stream().anyMatch(other -> Objects.equals(other.getId(), value.getId())))
                .collect(Collectors.toSet());
        shifts.setItems(siteShifts);
        shifts.setValue(keep);
        dependencies.setCandidates(allLines.stream()
                .filter(value -> Objects.equals(value.getSiteId(), siteId))
                .filter(value -> original == null || !Objects.equals(value.getId(), original.getId())).toList());
        materialFlows.setCandidates(allMaterials.stream()
                .filter(value -> Objects.equals(value.getSiteId(), siteId)).toList());
    }

    private void fillForm() {
        if (original == null) {
            active.setValue(true);
            yieldPercent.setValue(100);
            return;
        }
        if (referencesLoaded && original.getProject() != null) {
            project.getListDataView().getItems()
                    .filter(value -> Objects.equals(value.getId(), original.getProject().getId()))
                    .findFirst().ifPresent(project::setValue);
        }
        code.setValue(original.getCode() == null ? "" : original.getCode());
        name.setValue(original.getName() == null ? "" : original.getName());
        outputLabel.setValue(original.getOutputLabel() == null ? "" : original.getOutputLabel());
        unit.setValue(original.getUnit() == null ? "" : original.getUnit());
        rate.setValue(original.getRatePerShift());
        target.setValue(original.getTargetQuantity() == null ? null : original.getTargetQuantity().intValue());
        targetPeriod.setValue(original.getTargetPeriod());
        yieldPercent.setValue(original.getYieldPercent() == null ? 100 : original.getYieldPercent());
        active.setValue(Boolean.TRUE.equals(original.getActive()));
        needs.setValue(original.getMachineNeeds(), original.getNeedMachines());
        dependencies.setValue(original.getDependencies());
        materialFlows.setValue(original.getMaterialFlows());
        if (referencesLoaded && original.getAllowedShifts() != null) {
            Set<Long> ids = original.getAllowedShifts().stream().map(LineShiftDto::getShiftTemplateId)
                    .collect(Collectors.toSet());
            shifts.setValue(shifts.getListDataView().getItems()
                    .filter(value -> ids.contains(value.getId())).collect(Collectors.toSet()));
        }
        setupClass.setValue(original.getSetupClass() == null ? "" : original.getSetupClass());
        if (referencesLoaded && original.getSupervisorSkillId() != null) {
            supervisorSkill.getListDataView().getItems()
                    .filter(value -> Objects.equals(value.getId(), original.getSupervisorSkillId()))
                    .findFirst().ifPresent(supervisorSkill::setValue);
        }
        supervisorLevel.setValue(original.getSupervisorMinLevel());
    }

    private ProductionLineDto toDto() {
        ProductionLineDto dto = new ProductionLineDto();
        if (original != null) {
            dto.setId(original.getId());
            dto.setCode(original.getCode());
        }
        dto.setProject(project.getValue());
        dto.setName(name.getValue().trim());
        dto.setOutputLabel(blankToNull(outputLabel.getValue()));
        dto.setUnit(blankToNull(unit.getValue()));
        dto.setRatePerShift(rate.getValue());
        dto.setTargetQuantity(target.getValue() == null ? null : target.getValue().longValue());
        dto.setTargetPeriod(targetPeriod.getValue());
        dto.setYieldPercent(yieldPercent.getValue() == null ? 100 : yieldPercent.getValue());
        dto.setSetupClass(blankToNull(setupClass.getValue()));
        WorkforceSkillRef skill = supervisorSkill.getValue();
        dto.setSupervisorSkillId(skill == null ? null : skill.getId());
        dto.setSupervisorSkillName(skill == null ? null : skill.getName());
        dto.setSupervisorMinLevel(skill == null ? null : supervisorLevel.getValue());
        dto.setAllowedShifts(shifts.getValue().stream()
                .sorted((left, right) -> left.getName().compareToIgnoreCase(right.getName()))
                .map(value -> new LineShiftDto(value.getId(), value.getName())).toList());
        dto.setMachineNeeds(needs.needs());
        dto.setNeedMachines(needs.needMachines());
        dto.setDependencies(dependencies.getValue());
        dto.setMaterialFlows(materialFlows.getValue());
        dto.setActive(active.getValue());
        return dto;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    /**
     * @return a message when the form cannot be saved yet, empty otherwise
     */
    private Optional<String> validateForm() {
        if (!referencesLoaded || project.getValue() == null || name.getValue() == null || name.getValue().isBlank()
                || rate.getValue() == null || rate.getValue() < 1) {
            return Optional.of(I18n.t("aps.line.error.required"));
        }
        if ((target.getValue() == null) != (targetPeriod.getValue() == null)) {
            return Optional.of(I18n.t("aps.line.error.target"));
        }
        if (supervisorSkill.getValue() != null && (supervisorLevel.getValue() == null
                || supervisorLevel.getValue() < 1 || supervisorLevel.getValue() > 5)) {
            return Optional.of(I18n.t("aps.line.error.supervisor"));
        }
        Optional<String> needError = needs.validate();
        if (needError.isPresent()) {
            tabs.setSelectedIndex(1);
            return needError;
        }
        Optional<String> dependencyError = dependencies.validate();
        if (dependencyError.isPresent()) {
            tabs.setSelectedIndex(TAB_DEPENDENCIES);
            return dependencyError;
        }
        Optional<String> materialError = materialFlows.validate();
        if (materialError.isPresent()) {
            tabs.setSelectedIndex(TAB_MATERIALS);
            return materialError;
        }
        return Optional.empty();
    }

    @Override
    protected boolean onOk() {
        dependencies.showError(null);
        Optional<String> problem = validateForm();
        if (problem.isPresent()) {
            append(problem.get());
            return false;
        }
        parent.showLoading(true);
        try {
            ProductionLineDto dto = toDto();
            ResponseEntity<ProductionLineDto> response = original == null
                    ? service.create(dto) : service.update(dto.getId(), dto);
            if (response == null || !response.getStatusCode().is2xxSuccessful()) {
                append(I18n.t("aps.line.dialog.save.error",
                        response == null ? "no response" : response.getStatusCode()));
                return false;
            }
            append(I18n.t("aps.line.dialog.save.success"));
            return true;
        } catch (Exception exception) {
            log.error("Failed to save the production line", exception);
            String message = ServiceErrors.detail(exception).orElse(exception.getMessage());
            if (message != null && message.toLowerCase(Locale.ROOT).contains("cycle")) {
                dependencies.showError(message);
                tabs.setSelectedIndex(TAB_DEPENDENCIES);
            }
            append(I18n.t("aps.line.dialog.save.error", message));
            return false;
        } finally {
            parent.showLoading(false);
        }
    }
}
