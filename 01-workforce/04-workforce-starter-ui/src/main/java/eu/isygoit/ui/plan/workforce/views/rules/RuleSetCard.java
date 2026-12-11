package eu.isygoit.ui.plan.workforce.views.rules;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import eu.isygoit.dto.data.RuleSetDto;
import eu.isygoit.i18n.I18n;
import eu.isygoit.ui.common.card.BaseCodeAssignableCard;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceCardContent;

import java.util.List;
import java.util.function.Consumer;

public final class RuleSetCard extends BaseCodeAssignableCard<RuleSetView, Void, RuleSetDto> {

    private final Consumer<RuleSetDto> onToggleActive;

    public RuleSetCard(RuleSetView parentView, RuleSetDto ruleSet, Consumer<RuleSetDto> onToggleActive) {
        super(parentView, null, ruleSet);
        this.onToggleActive = onToggleActive;
        initCard();
    }

    @Override
    protected String cardCssClassName() {
        return "workforce-entity-card";
    }

    @Override
    protected Component buildTitle() {
        String value = item.getName();
        return buildTitleSpan(value == null || value.isBlank() ? "-" : value, value);
    }

    @Override
    protected List<Button> buildActionButtons() {
        Button toggle = action(Boolean.TRUE.equals(item.getActive()) ? VaadinIcon.POWER_OFF : VaadinIcon.CHECK,
                Boolean.TRUE.equals(item.getActive())
                        ? "ruleSet.card.deactivate" : "ruleSet.card.activate",
                () -> onToggleActive.accept(item));
        toggle.setEnabled(!Boolean.TRUE.equals(item.getLocked()));
        return List.of(action(VaadinIcon.EDIT, "ruleSet.card.edit",
                        () -> parentView.openUpdateDialog(item)),
                toggle);
    }

    @Override
    protected void buildBodyRows() {
        Span status = WorkforceCardContent.detail(I18n.t(Boolean.TRUE.equals(item.getActive())
                ? "ruleSet.status.active" : "ruleSet.status.inactive"));
        status.addClassName("status-chip");
        status.addClassName(Boolean.TRUE.equals(item.getActive())
                ? "status-chip--success" : "status-chip--neutral");
        add(WorkforceCardContent.detail(I18n.t("ruleSet.card.version", item.getVersion())),
                WorkforceCardContent.detail(I18n.t("ruleSet.card.rules",
                        item.getRules() == null ? 0 : item.getRules().size())),
                status);
    }

    @Override
    protected String codeOf(RuleSetDto object) {
        return object == null ? null : object.getCode();
    }

    private Button action(VaadinIcon icon, String labelKey, Runnable handler) {
        String label = I18n.t(labelKey);
        Button button = new Button(icon.create());
        button.addThemeVariants(ButtonVariant.LUMO_TERTIARY_INLINE);
        button.addClassName("wams-action-btn");
        button.setTooltipText(label);
        button.setAriaLabel(label);
        button.addClickListener(event -> handler.run());
        return button;
    }
}
