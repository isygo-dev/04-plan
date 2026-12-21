package eu.isygoit.ui.plan.workforce.views.positions;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.icon.VaadinIcon;
import eu.isygoit.dto.data.PositionDto;
import eu.isygoit.i18n.I18n;
import eu.isygoit.ui.common.card.BaseCodeAssignableCard;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceCardActions;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceCardContent;

import java.util.List;

public final class PositionCard extends BaseCodeAssignableCard<PositionView, Void, PositionDto> {

    public PositionCard(PositionView parentView, PositionDto position) {
        super(parentView, null, position);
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
        return List.of(WorkforceCardActions.icon(VaadinIcon.EYE,
                        "common.action.view", () -> parentView.openDetailsDialog(item)),
                WorkforceCardActions.icon(VaadinIcon.EDIT,
                        "workforce.card.action.edit.tooltip", () -> parentView.openUpdateDialog(item)));
    }

    @Override
    protected void buildBodyRows() {
        add(WorkforceCardContent.detail(item.getSite() == null ? null : item.getSite().getName()),
                WorkforceCardContent.detail(I18n.t("position.card.details",
                        Integer.toString(item.getRequiredSkills() == null ? 0 : item.getRequiredSkills().size()),
                        Boolean.TRUE.equals(item.getActive())
                                ? I18n.t("common.status.active") : I18n.t("common.status.inactive"))));
    }

    @Override
    protected String codeOf(PositionDto object) {
        return object == null ? null : object.getCode();
    }
}
