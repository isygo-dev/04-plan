package eu.isygoit.ui.plan.workforce.views.schedules.dialog;

import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.details.Details;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.textfield.NumberField;
import com.vaadin.flow.component.textfield.TextField;
import eu.isygoit.dto.data.ScheduleDto;
import eu.isygoit.dto.data.ScheduleOptionsDto;
import eu.isygoit.dto.data.ScheduleSolverSettingsDto;
import eu.isygoit.dto.data.OptimizationProfileDto;
import eu.isygoit.dto.common.PaginatedResponseDto;
import eu.isygoit.enums.BreakCoveragePolicy;
import eu.isygoit.enums.BreakLoadMode;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.workforce.ScheduleFeignService;
import eu.isygoit.plan.feign.workforce.OptimizationProfileFeignService;
import eu.isygoit.ui.common.dialog.AbstractEditionDialog;
import eu.isygoit.ui.common.dialog.DialogLayout;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceFieldHelp;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;

import java.util.Locale;
import java.util.List;

@Slf4j
public class ScheduleOptionsDialog extends AbstractEditionDialog {
    private final ScheduleFeignService service;
    private final ScheduleDto schedule;
    private final OptimizationProfileFeignService optimizationProfiles;
    private final ComboBox<String> engine = new ComboBox<>(I18n.t("schedule.options.engine"));
    private final ComboBox<OptimizationProfileDto> optimizationProfile =
            new ComboBox<>(I18n.t("schedule.options.strategy"));
    private final Span productionEngineWarning = new Span();
    private final Span timefoldCompatibilityWarning = new Span();
    private final NumberField seconds = new NumberField(I18n.t("schedule.options.maxTime"));
    private final TextField seed = new TextField(I18n.t("schedule.options.seed"));
    private final com.vaadin.flow.component.checkbox.Checkbox allowUncovered =
            new com.vaadin.flow.component.checkbox.Checkbox(I18n.t("schedule.options.allowUncovered"));
    private final com.vaadin.flow.component.checkbox.Checkbox rollingWindows =
            new com.vaadin.flow.component.checkbox.Checkbox(I18n.t("schedule.options.rollingWindows"));
    private final ComboBox<BreakLoadMode> breakLoadMode = new ComboBox<>(I18n.t("schedule.options.breakLoadMode"));
    private final ComboBox<BreakCoveragePolicy> breakCoveragePolicy =
            new ComboBox<>(I18n.t("schedule.options.breakCoveragePolicy"));
    private final IntegerField staggerWindow = new IntegerField(I18n.t("schedule.options.breakStaggerWindow"));
    private final IntegerField minPresent = new IntegerField(I18n.t("schedule.options.breakMinPresent"));
    private final IntegerField workers = new IntegerField(I18n.t("schedule.options.solver.workers"));
    private final ComboBox<String> solverProfile = new ComboBox<>(I18n.t("schedule.options.solver.profile"));
    private final ComboBox<String> feasibilityMode = new ComboBox<>(I18n.t("schedule.options.solver.feasibility"));
    private final ComboBox<String> lexicographicMode = new ComboBox<>(I18n.t("schedule.options.solver.lexico"));
    private final NumberField gapTolerance = new NumberField(I18n.t("schedule.options.solver.gap"));
    private final IntegerField maxConflicts = new IntegerField(I18n.t("schedule.options.solver.maxConflicts"));
    private final IntegerField objectiveScale = new IntegerField(I18n.t("schedule.options.solver.objectiveScale"));
    private final IntegerField explainSeconds = new IntegerField(I18n.t("schedule.options.solver.explainSeconds"));
    private final com.vaadin.flow.component.checkbox.Checkbox deterministic =
            new com.vaadin.flow.component.checkbox.Checkbox(I18n.t("schedule.options.solver.deterministic"));
    private final com.vaadin.flow.component.checkbox.Checkbox logSearch =
            new com.vaadin.flow.component.checkbox.Checkbox(I18n.t("schedule.options.solver.logSearch"));
    private final com.vaadin.flow.component.checkbox.Checkbox keepIncumbent =
            new com.vaadin.flow.component.checkbox.Checkbox(I18n.t("schedule.options.solver.keepIncumbent"));
    private final com.vaadin.flow.component.checkbox.Checkbox explainInfeasibility =
            new com.vaadin.flow.component.checkbox.Checkbox(I18n.t("schedule.options.solver.explain"));
    private final com.vaadin.flow.component.checkbox.Checkbox fallbackTimefold =
            new com.vaadin.flow.component.checkbox.Checkbox(I18n.t("schedule.options.solver.fallback"));

    public ScheduleOptionsDialog(ScheduleFeignService service, ScheduleDto schedule,
                                 OptimizationProfileFeignService optimizationProfiles, Runnable onSuccess) {
        super(I18n.t("schedule.options.title"), onSuccess);
        this.service = service;
        this.schedule = schedule;
        this.optimizationProfiles = optimizationProfiles;
        setOkButtonText(I18n.t("schedule.action.save"));
        setCancelButtonText(I18n.t("schedule.action.close"));
        DialogLayout.size(this, DialogLayout.WIDTH_M);
        engine.setItems("cp_sat", "timefold", "auto");
        engine.setTooltipText(I18n.t("schedule.dialog.tooltip.engine"));
        engine.setValue(schedule.engine());
        productionEngineWarning.addClassName("schedule-production-unavailable");
        productionEngineWarning.setVisible(false);
        timefoldCompatibilityWarning.addClassName("schedule-timefold-compatibility-warning");
        timefoldCompatibilityWarning.setVisible(false);
        timefoldCompatibilityWarning.getElement().setAttribute("role", "alert");
        engine.addValueChangeListener(event -> refreshEngineWarnings());
        seconds.setTooltipText(I18n.t("schedule.dialog.tooltip.maxTime"));
        seconds.setMin(1);
        seconds.setMax(3600);
        seconds.setStep(1);
        seconds.setValue(schedule.maxTimeSeconds().doubleValue());
        seed.setTooltipText(I18n.t("schedule.dialog.tooltip.seed"));
        seed.setValue(String.valueOf(schedule.seed()));
        var form = DialogLayout.responsiveForm();
        allowUncovered.setTooltipText(I18n.t("schedule.dialog.tooltip.allowUncovered"));
        allowUncovered.setValue(Boolean.TRUE.equals(schedule.allowUncoveredNeeds()));
        rollingWindows.setTooltipText(I18n.t("schedule.dialog.tooltip.rollingWindows"));
        rollingWindows.setValue(Boolean.TRUE.equals(schedule.rollingWindowsEnabled()));
        rollingWindows.setEnabled(java.time.temporal.ChronoUnit.DAYS.between(
                schedule.startDate(), schedule.endDate()) + 1 <= 28);
        configureBreakOptions();
        configureOptimizationProfile();
        form.add(WorkforceFieldHelp.of(engine, I18n.t("schedule.help.engine")), productionEngineWarning,
                timefoldCompatibilityWarning,
                WorkforceFieldHelp.of(optimizationProfile, I18n.t("schedule.help.strategy")),
                WorkforceFieldHelp.of(seconds, I18n.t("schedule.help.maxTime")),
                WorkforceFieldHelp.of(seed, I18n.t("schedule.help.seed")),
                WorkforceFieldHelp.of(allowUncovered, I18n.t("schedule.help.allowUncovered")),
                WorkforceFieldHelp.of(rollingWindows, I18n.t("schedule.help.rollingWindows")),
                WorkforceFieldHelp.of(breakLoadMode, I18n.t("schedule.help.breakLoadMode")),
                WorkforceFieldHelp.of(breakCoveragePolicy, I18n.t("schedule.help.breakCoveragePolicy")),
                WorkforceFieldHelp.of(staggerWindow, I18n.t("schedule.help.breakStaggerWindow")),
                WorkforceFieldHelp.of(minPresent, I18n.t("schedule.help.breakMinPresent")));
        refreshEngineWarnings();
        addContent(form);
        addContent(solverSection());
    }

    public ScheduleOptionsDialog(ScheduleFeignService service, ScheduleDto schedule, Runnable onSuccess) {
        this(service, schedule, null, onSuccess);
    }

    /** Every Plan Core tuning parameter of the schedule, pre-filled with the stored (generous) defaults. */
    private Details solverSection() {
        ScheduleSolverSettingsDto settings = loadSolverSettings();
        configureChoice(solverProfile, List.of("FAST_FEASIBLE", "BALANCED", "OPTIMAL_QUALITY"),
                "schedule.options.solver.profile.", settings.profile());
        configureChoice(feasibilityMode, List.of("AUTO", "FORCE_FEASIBLE", "FORCE_OPTIMIZE"),
                "schedule.options.solver.feasibility.", settings.feasibilityMode());
        configureChoice(lexicographicMode, List.of("AUTO", "WEIGHTED", "SEQUENTIAL"),
                "schedule.options.solver.lexico.", settings.lexicographicMode());
        configureInteger(workers, 1, ScheduleSolverSettingsDto.MAX_WORKERS, settings.numWorkers());
        configureInteger(maxConflicts, 0, Integer.MAX_VALUE, settings.maxConflicts());
        configureInteger(objectiveScale, 1, 1_000_000, settings.objectiveScale());
        configureInteger(explainSeconds, 1, 600, settings.explainTimeSeconds());
        gapTolerance.setMin(0);
        gapTolerance.setMax(1);
        gapTolerance.setStep(0.01);
        gapTolerance.setStepButtonsVisible(true);
        gapTolerance.setValue(settings.gapTolerance());
        deterministic.setValue(Boolean.TRUE.equals(settings.deterministic()));
        logSearch.setValue(Boolean.TRUE.equals(settings.logSearch()));
        keepIncumbent.setValue(!Boolean.FALSE.equals(settings.keepIncumbentOnStop()));
        explainInfeasibility.setValue(!Boolean.FALSE.equals(settings.explainInfeasibility()));
        fallbackTimefold.setValue(Boolean.TRUE.equals(settings.fallbackToTimefold()));
        var form = DialogLayout.responsiveForm();
        form.add(WorkforceFieldHelp.of(workers, I18n.t("schedule.help.solver.workers")),
                WorkforceFieldHelp.of(solverProfile, I18n.t("schedule.help.solver.profile")),
                WorkforceFieldHelp.of(feasibilityMode, I18n.t("schedule.help.solver.feasibility")),
                WorkforceFieldHelp.of(lexicographicMode, I18n.t("schedule.help.solver.lexico")),
                WorkforceFieldHelp.of(gapTolerance, I18n.t("schedule.help.solver.gap")),
                WorkforceFieldHelp.of(maxConflicts, I18n.t("schedule.help.solver.maxConflicts")),
                WorkforceFieldHelp.of(objectiveScale, I18n.t("schedule.help.solver.objectiveScale")),
                WorkforceFieldHelp.of(explainSeconds, I18n.t("schedule.help.solver.explainSeconds")),
                WorkforceFieldHelp.of(deterministic, I18n.t("schedule.help.solver.deterministic")),
                WorkforceFieldHelp.of(keepIncumbent, I18n.t("schedule.help.solver.keepIncumbent")),
                WorkforceFieldHelp.of(explainInfeasibility, I18n.t("schedule.help.solver.explain")),
                WorkforceFieldHelp.of(fallbackTimefold, I18n.t("schedule.help.solver.fallback")),
                WorkforceFieldHelp.of(logSearch, I18n.t("schedule.help.solver.logSearch")));
        Details details = new Details(I18n.t("schedule.options.solver.title"), form);
        details.setOpened(true);
        return details;
    }

    private ScheduleSolverSettingsDto loadSolverSettings() {
        try {
            ResponseEntity<ScheduleSolverSettingsDto> response = service.solverSettings(schedule.id());
            if (response != null && response.getBody() != null) {
                return response.getBody();
            }
        } catch (RuntimeException exception) {
            log.error("Failed to load the solver settings of schedule {}", schedule.id(), exception);
        }
        return new ScheduleSolverSettingsDto(ScheduleSolverSettingsDto.DEFAULT_WORKERS, false, "BALANCED", "AUTO",
                0.01d, 0, false, true, true, 30, false, 100, "AUTO");
    }

    private void configureChoice(ComboBox<String> box, List<String> values, String keyPrefix, String current) {
        box.setItems(values);
        box.setItemLabelGenerator(value -> I18n.t(keyPrefix + value.toLowerCase(Locale.ROOT)));
        box.setAllowCustomValue(false);
        box.setClearButtonVisible(false);
        box.setValue(current == null ? values.get(0) : current);
    }

    private void configureInteger(IntegerField field, int min, int max, Integer value) {
        field.setMin(min);
        field.setMax(max);
        field.setStepButtonsVisible(true);
        field.setValue(value);
    }

    private ScheduleSolverSettingsDto collectSolverSettings() {
        return new ScheduleSolverSettingsDto(workers.getValue(), deterministic.getValue(), solverProfile.getValue(),
                feasibilityMode.getValue(), gapTolerance.getValue(), maxConflicts.getValue(), logSearch.getValue(),
                keepIncumbent.getValue(), explainInfeasibility.getValue(), explainSeconds.getValue(),
                fallbackTimefold.getValue(), objectiveScale.getValue(), lexicographicMode.getValue());
    }

    private void refreshEngineWarnings() {
        boolean productionRequiresCpSat = Boolean.TRUE.equals(schedule.includeProduction());
        boolean selectedEngineUnsupported = engine.getValue() != null
                && !"cp_sat".equalsIgnoreCase(engine.getValue());
        productionEngineWarning.setText(I18n.t("schedule.production.engineRequired"));
        productionEngineWarning.setVisible(productionRequiresCpSat && selectedEngineUnsupported);
        timefoldCompatibilityWarning.setText(I18n.t("schedule.options.engine.timefoldWarning"));
        timefoldCompatibilityWarning.setVisible("timefold".equalsIgnoreCase(engine.getValue()));
    }

    private void configureBreakOptions() {
        breakLoadMode.setItems(BreakLoadMode.values());
        breakLoadMode.setItemLabelGenerator(value -> I18n.t("schedule.options.breakLoadMode."
                + value.name().toLowerCase(Locale.ROOT)));
        breakLoadMode.setAllowCustomValue(false);
        breakLoadMode.setClearButtonVisible(false);
        breakLoadMode.setValue(schedule.breakLoadMode());
        breakCoveragePolicy.setItems(BreakCoveragePolicy.values());
        breakCoveragePolicy.setItemLabelGenerator(value -> I18n.t("schedule.options.breakCoveragePolicy."
                + value.name().toLowerCase(Locale.ROOT)));
        breakCoveragePolicy.setAllowCustomValue(false);
        breakCoveragePolicy.setClearButtonVisible(false);
        breakCoveragePolicy.setValue(schedule.breakCoveragePolicy());
        staggerWindow.setMin(0);
        staggerWindow.setMax(180);
        staggerWindow.setStepButtonsVisible(true);
        staggerWindow.setValue(schedule.breakStaggerWindowMinutes());
        minPresent.setMin(0);
        minPresent.setMax(100);
        minPresent.setStepButtonsVisible(true);
        minPresent.setValue(schedule.breakMinPresentPercent());
        breakCoveragePolicy.addValueChangeListener(event -> refreshBreakFields());
        refreshBreakFields();
    }

    /** The stagger window only matters when staggering; the share only when coverage is checked. */
    private void refreshBreakFields() {
        BreakCoveragePolicy policy = breakCoveragePolicy.getValue();
        staggerWindow.setEnabled(policy == BreakCoveragePolicy.STAGGER);
        minPresent.setEnabled(policy != null && policy != BreakCoveragePolicy.MACHINE_STOPS);
    }

    @Override
    protected boolean onOk() {
        try {
            if (engine.getValue() == null || seconds.getValue() == null
                    || seconds.getValue() != Math.rint(seconds.getValue())) {
                append(I18n.t("schedule.action.failed"));
                return false;
            }
            long seedValue = Long.parseLong(seed.getValue());
            service.updateOptions(schedule.id(), new ScheduleOptionsDto(engine.getValue(),
                    seconds.getValue().intValue(), seedValue, allowUncovered.getValue(), breakLoadMode.getValue(),
                    breakCoveragePolicy.getValue(), staggerWindow.getValue(), minPresent.getValue(),
                    optimizationProfile.getValue() == null ? null : optimizationProfile.getValue().getId(),
                    rollingWindows.getValue()));
            service.updateSolverSettings(schedule.id(), collectSolverSettings());
            return true;
        } catch (RuntimeException exception) {
            append(I18n.t("schedule.action.failed"));
            return false;
        }
    }

    private void configureOptimizationProfile() {
        optimizationProfile.setItemLabelGenerator(value -> Boolean.TRUE.equals(value.getDefaultProfile())
                ? value.getName() + " (" + I18n.t("optimizationProfile.default") + ")" : value.getName());
        optimizationProfile.setAllowCustomValue(false);
        optimizationProfile.setItems(fetchOptimizationProfiles());
        optimizationProfile.getListDataView().getItems().filter(value ->
                        java.util.Objects.equals(value.getId(), schedule.optimizationProfileId()))
                .findFirst().ifPresentOrElse(optimizationProfile::setValue,
                        () -> optimizationProfile.getListDataView().getItems()
                                .filter(value -> Boolean.TRUE.equals(value.getDefaultProfile()))
                                .findFirst().ifPresent(optimizationProfile::setValue));
    }

    private List<OptimizationProfileDto> fetchOptimizationProfiles() {
        if (optimizationProfiles == null) {
            return List.of();
        }
        try {
            ResponseEntity<List<OptimizationProfileDto>> presetResponse = optimizationProfiles.presets();
            if (presetResponse == null || !presetResponse.getStatusCode().is2xxSuccessful()) {
                throw new IllegalStateException("Optimization-profile presets are unavailable.");
            }
            ResponseEntity<PaginatedResponseDto<OptimizationProfileDto>> response =
                    optimizationProfiles.findAll(0, 500);
            PaginatedResponseDto<OptimizationProfileDto> body = response == null ? null : response.getBody();
            return body == null || body.getContent() == null ? List.of() : body.getContent();
        } catch (RuntimeException exception) {
            log.error("Failed to load optimization profiles for schedule options", exception);
            return List.of();
        }
    }
}
