package eu.isygoit.ui.plan.workforce.views.schedules.dialog;

import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import eu.isygoit.dto.common.PaginatedResponseDto;
import eu.isygoit.dto.data.RuleSetDto;
import eu.isygoit.dto.data.OptimizationProfileDto;
import eu.isygoit.dto.data.ScheduleCreateRequest;
import eu.isygoit.dto.data.SiteDto;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.aps.ApsProductionModelFeignService;
import eu.isygoit.plan.feign.aps.ApsProductionModelSummary;
import eu.isygoit.plan.feign.workforce.RuleSetFeignService;
import eu.isygoit.plan.feign.workforce.OptimizationProfileFeignService;
import eu.isygoit.plan.feign.workforce.ScheduleFeignService;
import eu.isygoit.plan.feign.workforce.SiteFeignService;
import eu.isygoit.ui.common.dialog.AbstractEditionDialog;
import eu.isygoit.ui.common.dialog.DialogLayout;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceFieldHelp;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

@Slf4j
public class ScheduleCreateDialog extends AbstractEditionDialog {
    private final ScheduleFeignService service;
    private final ApsProductionModelFeignService productionModels;
    private final ComboBox<SiteDto> site = new ComboBox<>(I18n.t("schedule.field.site"));
    private final ComboBox<RuleSetDto> ruleSet = new ComboBox<>(I18n.t("schedule.field.ruleSet"));
    private final ComboBox<OptimizationProfileDto> optimizationProfile =
            new ComboBox<>(I18n.t("schedule.options.strategy"));
    private final DatePicker start = new DatePicker(I18n.t("schedule.field.startDate"));
    private final DatePicker end = new DatePicker(I18n.t("schedule.field.endDate"));
    private final Checkbox includeProduction = new Checkbox();
    private final Div productionHelp;
    private final Span productionSummary = new Span();
    private final Span productionUnavailable = new Span();

    public ScheduleCreateDialog(ScheduleFeignService service, SiteFeignService sites,
                                RuleSetFeignService ruleSets, ApsProductionModelFeignService productionModels,
                                OptimizationProfileFeignService optimizationProfiles, Runnable onSuccess) {
        super(I18n.t("schedule.create.title"), onSuccess);
        this.service = service;
        this.productionModels = productionModels;
        includeProduction.setLabel(I18n.t("schedule.field.includeProduction"));
        includeProduction.setTooltipText(I18n.t("schedule.dialog.tooltip.includeProduction"));
        includeProduction.setVisible(false);
        productionHelp = WorkforceFieldHelp.of(includeProduction,
                I18n.t("schedule.dialog.tooltip.includeProduction"));
        productionHelp.setVisible(false);
        productionSummary.addClassName("schedule-production-summary");
        productionSummary.setVisible(false);
        productionUnavailable.addClassName("schedule-production-unavailable");
        productionUnavailable.setVisible(false);
        setOkButtonText(I18n.t("schedule.action.create"));
        setCancelButtonText(I18n.t("schedule.action.close"));
        DialogLayout.size(this, DialogLayout.WIDTH_M);
        site.setItemLabelGenerator(SiteDto::getName);
        site.setTooltipText(I18n.t("workforce.dialog.tooltip.site"));
        site.setItems(fetchSites(sites));
        ruleSet.setItemLabelGenerator(RuleSetDto::getName);
        ruleSet.setTooltipText(I18n.t("workforce.dialog.tooltip.ruleSet"));
        ruleSet.setItems(fetchRuleSets(ruleSets));
        configureOptimizationProfile(optimizationProfiles);
        start.setTooltipText(I18n.t("schedule.dialog.tooltip.startDate"));
        end.setTooltipText(I18n.t("schedule.dialog.tooltip.endDate"));
        start.setValue(LocalDate.now());
        end.setValue(LocalDate.now().plusDays(6));
        site.addValueChangeListener(event -> updateProductionAvailability(event.getValue()));
        var form = DialogLayout.responsiveForm();
        form.add(site, ruleSet, start, end,
                WorkforceFieldHelp.of(optimizationProfile, I18n.t("schedule.help.strategy")),
                productionHelp, productionSummary, productionUnavailable);
        addContent(form);
    }

    public ScheduleCreateDialog(ScheduleFeignService service, SiteFeignService sites,
                                RuleSetFeignService ruleSets, Runnable onSuccess) {
        this(service, sites, ruleSets, null, null, onSuccess);
    }

    public ScheduleCreateDialog(ScheduleFeignService service, SiteFeignService sites,
                                RuleSetFeignService ruleSets, ApsProductionModelFeignService productionModels,
                                Runnable onSuccess) {
        this(service, sites, ruleSets, productionModels, null, onSuccess);
    }

    @Override
    protected boolean onOk() {
        if (site.getValue() == null || ruleSet.getValue() == null || optimizationProfile.getValue() == null
                || start.getValue() == null || end.getValue() == null) {
            append(I18n.t("schedule.form.required"));
            return false;
        }
        try {
            service.create(new ScheduleCreateRequest(site.getValue().getId(), ruleSet.getValue().getId(),
                    start.getValue(), end.getValue(), includeProduction.isVisible()
                    && includeProduction.isEnabled() && includeProduction.getValue(),
                    optimizationProfile.getValue().getId()));
            return true;
        } catch (RuntimeException exception) {
            append(I18n.t("schedule.action.failed"));
            return false;
        }
    }

    private List<SiteDto> fetchSites(SiteFeignService sites) {
        try {
            ResponseEntity<PaginatedResponseDto<SiteDto>> response = sites.findAll(0, 500);
            PaginatedResponseDto<SiteDto> body = response == null ? null : response.getBody();
            return body == null || body.getContent() == null ? List.of() : body.getContent().stream()
                    .filter(value -> Boolean.TRUE.equals(value.getActive()))
                    .toList();
        } catch (RuntimeException exception) {
            return List.of();
        }
    }

    private List<RuleSetDto> fetchRuleSets(RuleSetFeignService ruleSets) {
        try {
            ResponseEntity<PaginatedResponseDto<RuleSetDto>> response = ruleSets.findAll(0, 500);
            PaginatedResponseDto<RuleSetDto> body = response == null ? null : response.getBody();
            return body == null || body.getContent() == null ? List.of() : body.getContent().stream()
                    .filter(value -> Boolean.TRUE.equals(value.getActive()))
                    .toList();
        } catch (RuntimeException exception) {
            return List.of();
        }
    }

    private void configureOptimizationProfile(OptimizationProfileFeignService profiles) {
        optimizationProfile.setItemLabelGenerator(value -> Boolean.TRUE.equals(value.getDefaultProfile())
                ? value.getName() + " (" + I18n.t("optimizationProfile.default") + ")" : value.getName());
        optimizationProfile.setRequiredIndicatorVisible(true);
        optimizationProfile.setAllowCustomValue(false);
        optimizationProfile.setTooltipText(I18n.t("schedule.help.strategy"));
        List<OptimizationProfileDto> values = fetchOptimizationProfiles(profiles);
        optimizationProfile.setItems(values);
        values.stream().filter(value -> Boolean.TRUE.equals(value.getDefaultProfile())).findFirst()
                .ifPresent(optimizationProfile::setValue);
    }

    private List<OptimizationProfileDto> fetchOptimizationProfiles(OptimizationProfileFeignService profiles) {
        if (profiles == null) {
            return List.of();
        }
        try {
            ResponseEntity<List<OptimizationProfileDto>> presetResponse = profiles.presets();
            if (presetResponse == null || !presetResponse.getStatusCode().is2xxSuccessful()) {
                throw new IllegalStateException("Optimization-profile presets are unavailable.");
            }
            ResponseEntity<PaginatedResponseDto<OptimizationProfileDto>> response = profiles.findAll(0, 500);
            PaginatedResponseDto<OptimizationProfileDto> body = response == null ? null : response.getBody();
            return body == null || body.getContent() == null ? List.of() : body.getContent();
        } catch (RuntimeException exception) {
            log.error("Failed to load optimization profiles for schedule creation", exception);
            return List.of();
        }
    }

    private void updateProductionAvailability(SiteDto selectedSite) {
        includeProduction.setVisible(false);
        includeProduction.setEnabled(true);
        includeProduction.setValue(false);
        productionHelp.setVisible(false);
        productionSummary.setVisible(false);
        productionUnavailable.setVisible(false);
        if (selectedSite == null) {
            return;
        }
        try {
            ResponseEntity<ApsProductionModelSummary> response = productionModels.getSummary(selectedSite.getId());
            ApsProductionModelSummary summary = response == null ? null : response.getBody();
            if (summary == null || (summary.getSiteId() != null
                    && !Objects.equals(summary.getSiteId(), selectedSite.getId()))) {
                throw new IllegalStateException("APS returned no production summary for the selected site.");
            }
            if (summary.getActiveLines() <= 0) {
                return;
            }
            includeProduction.setValue(true);
            includeProduction.setVisible(true);
            productionHelp.setVisible(true);
            productionSummary.setText(I18n.t("schedule.production.summary",
                    String.valueOf(summary.getActiveLines()), String.valueOf(summary.getOpenOrders())));
            productionSummary.setVisible(true);
        } catch (RuntimeException exception) {
            log.warn("APS production summary is unavailable for Workforce site {}", selectedSite.getId(), exception);
            includeProduction.setValue(false);
            includeProduction.setEnabled(false);
            includeProduction.setVisible(true);
            productionHelp.setVisible(true);
            productionUnavailable.setText(I18n.t("schedule.production.unavailable"));
            productionUnavailable.setVisible(true);
        }
    }
}
