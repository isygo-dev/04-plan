package eu.isygoit.ui.plan.workforce.views.coverage;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import eu.isygoit.dto.data.CoverageRequirementDto;
import eu.isygoit.i18n.I18n;
import eu.isygoit.ui.common.card.BaseCard;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceCardActions;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceCardContent;

import java.util.ArrayList;
import java.util.List;

public final class CoverageRequirementCard extends BaseCard<CoverageRequirementView, Void> {

    private final CoverageRequirementDto item;
    private final Runnable onDerive;

    public CoverageRequirementCard(CoverageRequirementView parentView, CoverageRequirementDto need, Runnable onDerive) {
        super(parentView, null);
        this.item = need;
        this.onDerive = onDerive;
        initCard();
    }

    @Override
    protected String cardCssClassName() {
        return "workforce-entity-card";
    }

    @Override
    protected Component buildTitle() {
        String value = item.getPosition() == null ? null : item.getPosition().getName();
        return buildTitleSpan(value == null || value.isBlank() ? "-" : value, value);
    }

    @Override
    protected List<Button> buildActionButtons() {
        return List.of(WorkforceCardActions.icon(VaadinIcon.EYE,
                        "common.action.view", () -> parentView.openDetailsDialog(item)),
                WorkforceCardActions.icon(VaadinIcon.EDIT,
                        "workforce.card.action.edit.tooltip", () -> parentView.openUpdateDialog(item)),
                WorkforceCardActions.icon(VaadinIcon.COPY,
                        "workforce.card.action.derive.tooltip", onDerive));
    }

    @Override
    protected void buildBodyRows() {
        List<Component> rows = new ArrayList<>(List.of(
                WorkforceCardContent.detail(item.getSite() == null ? null : item.getSite().getName()),
                WorkforceCardContent.detail(I18n.t("coverage.card.counts",
                        String.valueOf(item.getMinimum()), String.valueOf(item.getTarget()),
                        String.valueOf(item.getMaximum()))),
                WorkforceCardContent.detail(I18n.t("coverage.card.shift",
                        item.getShiftTemplate() == null ? "" : item.getShiftTemplate().getName()))));
        if (Boolean.TRUE.equals(item.getQualifiedEmployeeWarning())) {
            Span warning = WorkforceCardContent.detail(I18n.t("coverage.warning.noQualifiedEmployee"));
            warning.getElement().getThemeList().add("badge error");
            rows.add(warning);
        }
        add(rows.toArray(Component[]::new));
    }
}
