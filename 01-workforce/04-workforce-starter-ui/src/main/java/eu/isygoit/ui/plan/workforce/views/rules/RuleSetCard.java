package eu.isygoit.ui.plan.workforce.views.rules;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import eu.isygoit.dto.data.RuleSetDto;
import eu.isygoit.i18n.I18n;
import eu.isygoit.ui.common.card.BaseCodeAssignableCard;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceCardActions;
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
        boolean active = Boolean.TRUE.equals(item.getActive());
        Button toggle = WorkforceCardActions.icon(active ? VaadinIcon.POWER_OFF : VaadinIcon.CHECK,
                active ? "workforce.card.action.deactivate.tooltip"
                        : "workforce.card.action.activate.tooltip",
                () -> onToggleActive.accept(item));
        toggle.setEnabled(!Boolean.TRUE.equals(item.getLocked()));
        return List.of(WorkforceCardActions.icon(VaadinIcon.EYE,
                        "common.action.view", () -> parentView.openDetailsDialog(item)),
                WorkforceCardActions.icon(VaadinIcon.EDIT,
                        "workforce.card.action.edit.tooltip", () -> parentView.openUpdateDialog(item)),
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
}
