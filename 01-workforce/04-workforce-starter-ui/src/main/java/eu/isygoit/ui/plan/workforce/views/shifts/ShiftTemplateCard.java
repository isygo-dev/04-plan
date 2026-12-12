package eu.isygoit.ui.plan.workforce.views.shifts;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.icon.VaadinIcon;
import eu.isygoit.dto.data.ShiftTemplateDto;
import eu.isygoit.i18n.I18n;
import eu.isygoit.ui.common.card.BaseCard;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceCardActions;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceCardContent;

import java.util.List;

public final class ShiftTemplateCard extends BaseCard<ShiftTemplateView, Void> {

    private final ShiftTemplateDto item;

    public ShiftTemplateCard(ShiftTemplateView parentView, ShiftTemplateDto shift) {
        super(parentView, null);
        this.item = shift;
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
        return List.of(WorkforceCardActions.icon(VaadinIcon.EDIT,
                "workforce.card.action.edit.tooltip", () -> parentView.openUpdateDialog(item)));
    }

    @Override
    protected void buildBodyRows() {
        add(WorkforceCardContent.detail(item.getSite() == null ? null : item.getSite().getName()),
                WorkforceCardContent.detail(I18n.t("shiftTemplate.card.hours",
                        String.valueOf(item.getStartTime()), String.valueOf(item.getEndTime()))),
                WorkforceCardContent.detail(I18n.t("shiftTemplate.card.netDuration",
                        String.valueOf(item.getNetDurationMinutes()))));
    }
}
