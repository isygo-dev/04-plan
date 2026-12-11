package eu.isygoit.ui.plan.workforce.views.rules;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.html.H4;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.textfield.TextField;
import eu.isygoit.dto.data.RuleSetDto;
import eu.isygoit.dto.data.WorkforceRuleDto;
import eu.isygoit.enums.WorkforceRuleType;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.workforce.RuleSetFeignService;
import eu.isygoit.ui.common.dialog.AbstractEditionDialog;
import eu.isygoit.ui.common.notification.AppNotifications;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceDialogLayout;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

@Slf4j
final class RuleSetFormDialog extends AbstractEditionDialog {

    private final RuleSetView parent;
    private final RuleSetFeignService service;
    private final RuleSetDto original;
    private final TextField name = new TextField();
    private final Checkbox indicative = new Checkbox();
    private final Checkbox active = new Checkbox();
    private final VerticalLayout ruleRows = new VerticalLayout();
    private Button addRule;

    RuleSetFormDialog(RuleSetView parent, RuleSetFeignService service, RuleSetDto original, Runnable onSuccess) {
        super(I18n.t(original == null ? "ruleSet.dialog.create.title" : "ruleSet.dialog.update.title"), onSuccess);
        this.parent = parent;
        this.service = service;
        this.original = original;
        setOkButtonText(I18n.t("ruleSet.dialog.save.button"));
        WorkforceDialogLayout.size(this, WorkforceDialogLayout.WIDTH_L);
        addContent(buildForm());
        if (original != null) {
            fillForm();
            if (Boolean.TRUE.equals(original.getLocked())) {
                name.setReadOnly(true);
                indicative.setReadOnly(true);
                active.setReadOnly(true);
                ruleRows.getChildren().forEach(component -> {
                    if (component instanceof HorizontalLayout row) {
                        ((ComboBox<?>) row.getComponentAt(0)).setReadOnly(true);
                        ((IntegerField) row.getComponentAt(1)).setReadOnly(true);
                        row.getComponentAt(2).setVisible(false);
                    }
                });
                addRule.setEnabled(false);
                append(I18n.t("ruleSet.dialog.locked"));
            }
        } else {
            indicative.setValue(true);
            active.setValue(true);
        }
    }

    private VerticalLayout buildForm() {
        name.setLabel(I18n.t("ruleSet.field.name"));
        name.setTooltipText(I18n.t("workforce.dialog.tooltip.name"));
        name.setRequired(true);
        indicative.setLabel(I18n.t("ruleSet.field.indicative"));
        indicative.setTooltipText(I18n.t("ruleSet.dialog.tooltip.indicative"));
        active.setLabel(I18n.t("ruleSet.field.active"));
        active.setTooltipText(I18n.t("workforce.dialog.tooltip.active"));
        FormLayout form = WorkforceDialogLayout.responsiveForm();
        form.add(name, indicative, active);

        ruleRows.setPadding(false);
        ruleRows.setSpacing(false);
        addRule = new Button(I18n.t("ruleSet.rule.add"), VaadinIcon.PLUS.create(),
                event -> addRuleRow(null));
        addRule.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
        VerticalLayout content = new VerticalLayout(form, new H4(I18n.t("ruleSet.rule.section")), addRule, ruleRows);
        content.setPadding(false);
        return content;
    }

    private void fillForm() {
        name.setValue(valueOrEmpty(original.getName()));
        indicative.setValue(Boolean.TRUE.equals(original.getIndicative()));
        active.setValue(Boolean.TRUE.equals(original.getActive()));
        if (original.getRules() != null) {
            original.getRules().forEach(this::addRuleRow);
        }
    }

    private void addRuleRow(WorkforceRuleDto existing) {
        ComboBox<WorkforceRuleType> type = new ComboBox<>(I18n.t("ruleSet.rule.type"));
        type.setTooltipText(I18n.t("ruleSet.dialog.tooltip.ruleType"));
        type.setItems(WorkforceRuleType.values());
        type.setItemLabelGenerator(value -> I18n.t("ruleSet.rule.type." + value.name().toLowerCase()));
        type.setRequired(true);
        IntegerField value = new IntegerField(I18n.t("ruleSet.rule.value"));
        value.setTooltipText(I18n.t("ruleSet.dialog.tooltip.ruleValue"));
        value.setMin(0);
        value.setMax(168);
        value.setStepButtonsVisible(true);
        value.setRequired(true);
        Button remove = new Button(VaadinIcon.TRASH.create());
        remove.addThemeVariants(ButtonVariant.LUMO_TERTIARY_INLINE, ButtonVariant.LUMO_ERROR);
        remove.setTooltipText(I18n.t("ruleSet.rule.remove"));
        remove.setAriaLabel(I18n.t("ruleSet.rule.remove"));
        HorizontalLayout row = new HorizontalLayout(type, value, remove);
        row.setWidthFull();
        row.setAlignItems(HorizontalLayout.Alignment.END);
        remove.addClickListener(event -> ruleRows.remove(row));
        if (existing != null) {
            type.setValue(existing.getType());
            value.setValue(existing.getValue());
        }
        ruleRows.add(row);
    }

    @Override
    protected boolean onOk() {
        String ruleSetName = valueOrEmpty(name.getValue()).trim();
        if (!StringUtils.hasText(ruleSetName)) {
            append(I18n.t("ruleSet.error.name.required"));
            return false;
        }
        if (original != null && Boolean.TRUE.equals(original.getLocked())) {
            append(I18n.t("ruleSet.dialog.locked"));
            return false;
        }

        List<WorkforceRuleDto> rules = new ArrayList<>();
        Set<WorkforceRuleType> seen = EnumSet.noneOf(WorkforceRuleType.class);
        for (var component : ruleRows.getChildren().toList()) {
            if (!(component instanceof HorizontalLayout row)) {
                continue;
            }
            ComboBox<?> typeField = (ComboBox<?>) row.getComponentAt(0);
            IntegerField valueField = (IntegerField) row.getComponentAt(1);
            if (!(typeField.getValue() instanceof WorkforceRuleType type) || valueField.getValue() == null) {
                append(I18n.t("ruleSet.error.rule.required"));
                return false;
            }
            if (!seen.add(type)) {
                append(I18n.t("ruleSet.error.rule.duplicate"));
                return false;
            }
            int configuredValue = valueField.getValue();
            if (configuredValue < minimum(type) || configuredValue > maximum(type)) {
                append(I18n.t("ruleSet.error.rule.range",
                        I18n.t("ruleSet.rule.type." + type.name().toLowerCase()),
                        String.valueOf(minimum(type)), String.valueOf(maximum(type))));
                return false;
            }
            rules.add(new WorkforceRuleDto(type, configuredValue));
        }
        if (rules.isEmpty()) {
            append(I18n.t("ruleSet.error.rule.required"));
            return false;
        }
        Integer minHours = rules.stream().filter(rule -> rule.getType() == WorkforceRuleType.H09_MIN_CONTRACT_HOURS)
                .map(WorkforceRuleDto::getValue).findFirst().orElse(null);
        Integer maxHours = rules.stream().filter(rule -> rule.getType() == WorkforceRuleType.H09_MAX_CONTRACT_HOURS)
                .map(WorkforceRuleDto::getValue).findFirst().orElse(null);
        if (minHours != null && maxHours != null && minHours > maxHours) {
            append(I18n.t("ruleSet.error.contract.hours"));
            return false;
        }

        RuleSetDto dto = original == null ? new RuleSetDto() : original;
        dto.setName(ruleSetName);
        dto.setIndicative(indicative.getValue());
        dto.setActive(active.getValue());
        dto.setRules(rules);
        parent.showLoading(true);
        try {
            ResponseEntity<RuleSetDto> response = original == null
                    ? service.create(dto) : service.update(dto.getId(), dto);
            if (response == null || !response.getStatusCode().is2xxSuccessful()) {
                append(I18n.t("ruleSet.dialog.save.error",
                        response == null ? "no response" : "HTTP " + response.getStatusCode()));
                return false;
            }
            append(I18n.t(original == null ? "ruleSet.dialog.create.success" : "ruleSet.dialog.update.success"));
            return true;
        } catch (Exception ex) {
            log.error("Failed to save Workforce rule set", ex);
            AppNotifications.error(I18n.t("ruleSet.dialog.save.error", ex.getMessage()));
            append(I18n.t("ruleSet.dialog.save.error", ex.getMessage()));
            return false;
        } finally {
            parent.showLoading(false);
        }
    }

    private int minimum(WorkforceRuleType type) {
        return type == WorkforceRuleType.H09_MIN_CONTRACT_HOURS
                || type == WorkforceRuleType.MAX_NIGHT_SHIFTS_PER_WEEK ? 0 : 1;
    }

    private int maximum(WorkforceRuleType type) {
        return switch (type) {
            case H05_MIN_REST_HOURS, H06_MAX_DAILY_HOURS -> 24;
            case H08_MIN_WEEKLY_REST_HOURS, H06_MAX_WEEKLY_HOURS,
                    H09_MIN_CONTRACT_HOURS, H09_MAX_CONTRACT_HOURS -> 168;
            case H07_MAX_CONSECUTIVE_DAYS -> 14;
            case MAX_NIGHT_SHIFTS_PER_WEEK -> 7;
        };
    }

    private String valueOrEmpty(String value) {
        return value == null ? "" : value;
    }
}
