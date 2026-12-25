package eu.isygoit.ui.plan.workforce.views.optimizationprofiles.dialog;

import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.html.H4;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.html.RangeInput;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.TextField;
import eu.isygoit.dto.data.OptimizationProfileDto;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.workforce.OptimizationProfileFeignService;
import eu.isygoit.ui.common.dialog.AbstractEditionDialog;
import eu.isygoit.ui.common.notification.AppNotifications;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceDialogLayout;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceFieldHelp;
import eu.isygoit.ui.plan.workforce.views.optimizationprofiles.OptimizationProfileView;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;

import java.util.LinkedHashMap;
import java.util.Map;

@Slf4j
public final class OptimizationProfileFormDialog extends AbstractEditionDialog {

    private static final String BALANCED = "BALANCED";
    private static final String DEADLINES_FIRST = "DEADLINES_FIRST";
    private static final String COSTS_FIRST = "COSTS_FIRST";

    private final OptimizationProfileView parent;
    private final OptimizationProfileFeignService service;
    private final OptimizationProfileDto original;
    private final TextField name = new TextField();
    private final ComboBox<String> preset = new ComboBox<>();
    private final Checkbox defaultProfile = new Checkbox();
    private final Map<String, RangeInput> weights = new LinkedHashMap<>();
    private final Map<String, Span> weightLabels = new LinkedHashMap<>();

    public OptimizationProfileFormDialog(OptimizationProfileView parent, OptimizationProfileFeignService service,
                                          OptimizationProfileDto original, Runnable onSuccess) {
        super(I18n.t(original == null ? "optimizationProfile.dialog.create.title"
                : "optimizationProfile.dialog.update.title"), onSuccess);
        this.parent = parent;
        this.service = service;
        this.original = original;
        setOkButtonText(I18n.t("optimizationProfile.dialog.save"));
        WorkforceDialogLayout.size(this, WorkforceDialogLayout.WIDTH_L);
        addContent(buildForm());
        if (original == null) {
            preset.setValue(BALANCED);
        } else {
            fillForm();
            if (Boolean.TRUE.equals(original.getDefaultProfile())) {
                defaultProfile.setReadOnly(true);
            }
        }
    }

    private VerticalLayout buildForm() {
        name.setLabel(I18n.t("optimizationProfile.field.name"));
        name.setRequired(true);
        name.setTooltipText(I18n.t("optimizationProfile.help.name"));
        preset.setLabel(I18n.t("optimizationProfile.field.preset"));
        preset.setItems(BALANCED, DEADLINES_FIRST, COSTS_FIRST);
        preset.setItemLabelGenerator(this::presetLabel);
        preset.setAllowCustomValue(false);
        preset.setTooltipText(I18n.t("optimizationProfile.help.preset"));
        preset.addValueChangeListener(event -> {
            if (event.getValue() != null) {
                applyPreset(event.getValue());
            }
        });
        defaultProfile.setLabel(I18n.t("optimizationProfile.field.default"));
        defaultProfile.setTooltipText(I18n.t("optimizationProfile.help.default"));
        if (original != null) {
            defaultProfile.setValue(Boolean.TRUE.equals(original.getDefaultProfile()));
        }
        FormLayout header = WorkforceDialogLayout.responsiveForm();
        header.add(WorkforceFieldHelp.of(name, I18n.t("optimizationProfile.help.name")),
                WorkforceFieldHelp.of(preset, I18n.t("optimizationProfile.help.preset")),
                WorkforceFieldHelp.of(defaultProfile, I18n.t("optimizationProfile.help.default")));

        VerticalLayout content = new VerticalLayout(header);
        content.setPadding(false);
        content.add(new H4(I18n.t("optimizationProfile.section.delivery")),
                group("deadlines", "targets"));
        content.add(new H4(I18n.t("optimizationProfile.section.resources")),
                group("machineUse", "skillUse", "setups", "cost"));
        content.add(new H4(I18n.t("optimizationProfile.section.people")),
                group("workloadBalance", "overtime", "preferences"));
        Span invariant = new Span(I18n.t("optimizationProfile.rules.immutable"));
        invariant.addClassName("optimization-profile-rules-note");
        Span tierNote = new Span(I18n.t("optimizationProfile.tier.note"));
        tierNote.addClassName("optimization-profile-tier-note");
        content.add(invariant, tierNote);
        return content;
    }

    private FormLayout group(String... keys) {
        FormLayout form = WorkforceDialogLayout.responsiveForm();
        for (String key : keys) {
            RangeInput slider = new RangeInput();
            slider.setMin(0);
            slider.setMax(10);
            slider.setStep(1.0);
            slider.setValue(5.0);
            slider.setWidthFull();
            slider.setAriaLabel(I18n.t("optimizationProfile.field." + key));
            Span value = new Span("5/10");
            slider.addValueChangeListener(event -> value.setText(Math.round(event.getValue()) + "/10"));
            VerticalLayout sliderBox = new VerticalLayout(
                    new HorizontalLayout(new Span(I18n.t("optimizationProfile.field." + key)), value), slider);
            sliderBox.setPadding(false);
            weights.put(key, slider);
            weightLabels.put(key, value);
            form.add(WorkforceFieldHelp.of(sliderBox, I18n.t("optimizationProfile.help." + key)));
        }
        return form;
    }

    private void fillForm() {
        name.setValue(original.getName() == null ? "" : original.getName());
        if (original.getPresetKey() != null) {
            preset.setValue(original.getPresetKey());
        } else {
            preset.clear();
        }
        defaultProfile.setValue(Boolean.TRUE.equals(original.getDefaultProfile()));
        setWeight("deadlines", original.getDeadlines());
        setWeight("targets", original.getTargets());
        setWeight("machineUse", original.getMachineUse());
        setWeight("skillUse", original.getSkillUse());
        setWeight("workloadBalance", original.getWorkloadBalance());
        setWeight("overtime", original.getOvertime());
        setWeight("setups", original.getSetups());
        setWeight("preferences", original.getPreferences());
        setWeight("cost", original.getCost());
    }

    private void applyPreset(String key) {
        switch (key) {
            case BALANCED -> fillWeights(6, 6, 4, 6, 6, 3, 4, 5, 3);
            case DEADLINES_FIRST -> fillWeights(10, 10, 3, 6, 6, 4, 3, 5, 2);
            case COSTS_FIRST -> fillWeights(4, 6, 2, 3, 5, 2, 4, 3, 10);
            default -> throw new IllegalArgumentException("Unsupported optimization-profile preset: " + key);
        }
    }

    private void fillWeights(int deadlines, int targets, int machineUse, int skillUse, int workloadBalance,
                             int overtime, int setups, int preferences, int cost) {
        setWeight("deadlines", deadlines);
        setWeight("targets", targets);
        setWeight("machineUse", machineUse);
        setWeight("skillUse", skillUse);
        setWeight("workloadBalance", workloadBalance);
        setWeight("overtime", overtime);
        setWeight("setups", setups);
        setWeight("preferences", preferences);
        setWeight("cost", cost);
        if (original == null) {
            name.setValue(presetLabel(preset.getValue()));
        }
    }

    private void setWeight(String key, Integer value) {
        if (value != null && weights.containsKey(key)) {
            weights.get(key).setValue(value.doubleValue());
            weightLabels.get(key).setText(value + "/10");
        }
    }

    private String presetLabel(String key) {
        return I18n.t("optimizationProfile.preset." + key.toLowerCase(java.util.Locale.ROOT));
    }

    @Override
    protected boolean onOk() {
        if (name.getValue() == null || name.getValue().isBlank()) {
            append(I18n.t("optimizationProfile.error.name.required"));
            return false;
        }
        if (weights.values().stream().anyMatch(value -> value.getValue() == null)) {
            append(I18n.t("optimizationProfile.error.weights.required"));
            return false;
        }
        OptimizationProfileDto dto = original == null ? new OptimizationProfileDto() : original;
        dto.setName(name.getValue().trim());
        dto.setPresetKey(original == null ? null : original.getPresetKey());
        dto.setDefaultProfile(defaultProfile.getValue());
        dto.setDeadlines(weight("deadlines"));
        dto.setTargets(weight("targets"));
        dto.setMachineUse(weight("machineUse"));
        dto.setSkillUse(weight("skillUse"));
        dto.setWorkloadBalance(weight("workloadBalance"));
        dto.setOvertime(weight("overtime"));
        dto.setSetups(weight("setups"));
        dto.setPreferences(weight("preferences"));
        dto.setCost(weight("cost"));
        parent.showLoading(true);
        try {
            ResponseEntity<OptimizationProfileDto> response = original == null
                    ? service.create(dto) : service.update(dto.getId(), dto);
            if (response == null || !response.getStatusCode().is2xxSuccessful()) {
                append(I18n.t("optimizationProfile.save.error",
                        eu.isygoit.ui.plan.workforce.views.common.ServiceErrors.responseMessage(response)));
                return false;
            }
            AppNotifications.success(I18n.t(original == null
                    ? "optimizationProfile.dialog.create.success" : "optimizationProfile.dialog.update.success"));
            return true;
        } catch (Exception exception) {
            log.error("Failed to save Workforce optimization profile", exception);
            AppNotifications.error(I18n.t("optimizationProfile.save.error",
                    eu.isygoit.ui.plan.workforce.views.common.ServiceErrors.message(exception)));
            append(I18n.t("optimizationProfile.save.error",
                    eu.isygoit.ui.plan.workforce.views.common.ServiceErrors.message(exception)));
            return false;
        } finally {
            parent.showLoading(false);
        }
    }

    private int weight(String key) {
        return (int) Math.round(weights.get(key).getValue());
    }
}
