package eu.isygoit.ui.plan.workforce.views.machines;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.icon.VaadinIcon;
import eu.isygoit.dto.data.MachineDto;
import eu.isygoit.ui.common.card.BaseCard;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceCardActions;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceCardContent;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceEnumTag;

import java.util.List;

public final class MachineCard extends BaseCard<MachineView, Void> {
    private final MachineDto item;

    public MachineCard(MachineView parentView, MachineDto machine) {
        super(parentView, null);
        this.item = machine;
        initCard();
    }

    @Override
    protected String cardCssClassName() {
        return "workforce-entity-card";
    }

    @Override
    protected Component buildTitle() {
        return buildTitleSpan(item.getName(), item.getName());
    }

    @Override
    protected List<Button> buildActionButtons() {
        return List.of(WorkforceCardActions.icon(VaadinIcon.EYE,
                        "common.action.view", () -> parentView.openDetailsDialog(item)),
                WorkforceCardActions.icon(VaadinIcon.WARNING,
                        "machine.unavailability.quick.action", () -> parentView.openQuickBreakdown(item)),
                WorkforceCardActions.icon(VaadinIcon.EDIT,
                        "workforce.card.action.edit.tooltip", () -> parentView.openUpdateDialog(item)));
    }

    @Override
    protected void buildBodyRows() {
        add(WorkforceCardContent.detail(item.getCode()));
        add(WorkforceCardContent.detail(item.getCategory()));
        add(WorkforceCardContent.detail(item.getSite() == null ? null : item.getSite().getName()));
        if (item.getCapacity() != null && item.getCapacity() > 1) {
            add(WorkforceCardContent.detail(eu.isygoit.i18n.I18n.t("machine.card.capacity", item.getCapacity())));
        }
        add(WorkforceEnumTag.ofLabel(eu.isygoit.i18n.I18n.t(Boolean.TRUE.equals(item.getActive())
                        ? "grid.status.active" : "grid.status.inactive"),
                Boolean.TRUE.equals(item.getActive()) ? "ACTIVE" : "INACTIVE"));
    }
}
