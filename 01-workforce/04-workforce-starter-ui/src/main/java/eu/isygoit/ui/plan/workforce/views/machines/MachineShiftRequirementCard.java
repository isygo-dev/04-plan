package eu.isygoit.ui.plan.workforce.views.machines;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.icon.VaadinIcon;
import eu.isygoit.dto.data.MachineShiftRequirementDto;
import eu.isygoit.i18n.I18n;
import eu.isygoit.ui.common.card.BaseCard;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceCardActions;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceCardContent;

import java.util.List;

public final class MachineShiftRequirementCard extends BaseCard<MachineShiftRequirementView, Void> {
    private final MachineShiftRequirementDto item;

    public MachineShiftRequirementCard(MachineShiftRequirementView parentView, MachineShiftRequirementDto item) {
        super(parentView, null);
        this.item = item;
        initCard();
    }

    @Override
    protected String cardCssClassName() {
        return "workforce-entity-card";
    }

    @Override
    protected Component buildTitle() {
        String name = item.getMachine() == null ? "-" : item.getMachine().getName();
        return buildTitleSpan(name, name);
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
        add(WorkforceCardContent.detail(I18n.t("machine.requirement.card.shift",
                item.getShiftTemplate() == null ? "" : item.getShiftTemplate().getName())));
        add(WorkforceCardContent.detail(I18n.t("machine.requirement.card.operators",
                String.valueOf(item.getOperatorCount()))));
        add(WorkforceCardContent.detail(I18n.t("machine.requirement.card.needs",
                String.valueOf(item.getSkillNeeds() == null ? 0 : item.getSkillNeeds().size()),
                String.valueOf(item.getQualificationNeeds() == null ? 0 : item.getQualificationNeeds().size()))));
    }
}
