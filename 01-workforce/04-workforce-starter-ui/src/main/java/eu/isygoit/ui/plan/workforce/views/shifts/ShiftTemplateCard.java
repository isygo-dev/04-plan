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
        return List.of(WorkforceCardActions.icon(VaadinIcon.EYE,
                        "common.action.view", () -> parentView.openDetailsDialog(item)),
                WorkforceCardActions.icon(VaadinIcon.EDIT,
                        "workforce.card.action.edit.tooltip", () -> parentView.openUpdateDialog(item)));
    }

    @Override
    protected void buildBodyRows() {
        add(WorkforceCardContent.detail(item.getSite() == null ? null : item.getSite().getName()),
                WorkforceCardContent.detail(I18n.t("shiftTemplate.card.hours",
                        String.valueOf(item.getStartTime()), String.valueOf(item.getEndTime()))),
                WorkforceCardContent.detail(I18n.t("shiftTemplate.card.netDuration",
                        String.valueOf(item.getNetDurationMinutes()))),
                WorkforceCardContent.detail(breaksSummary()));
    }

    /** Example: "10:00–10:15, 12:00–12:30"; the total pause when no break is scheduled. */
    private String breaksSummary() {
        if (item.getBreaks() == null || item.getBreaks().isEmpty()) {
            return I18n.t("shiftTemplate.card.pause", String.valueOf(
                    item.getPauseMinutes() == null ? 0 : item.getPauseMinutes()));
        }
        return I18n.t("shiftTemplate.card.breaks", item.getBreaks().stream()
                .map(value -> value.getStartTime() + "–" + value.getEndTime())
                .collect(java.util.stream.Collectors.joining(", ")));
    }
}
