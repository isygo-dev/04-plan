package eu.isygoit.ui.plan.workforce.views.contracts;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import eu.isygoit.dto.data.EmployeeContractDto;
import eu.isygoit.i18n.I18n;
import eu.isygoit.ui.common.card.BaseCodeAssignableCard;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceCardActions;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceCardContent;

import java.util.List;
import java.util.function.Consumer;

public final class EmployeeContractCard
        extends BaseCodeAssignableCard<EmployeeContractView, Void, EmployeeContractDto> {

    private final Consumer<EmployeeContractDto> onToggleActive;

    public EmployeeContractCard(EmployeeContractView parentView, EmployeeContractDto contract,
                                Consumer<EmployeeContractDto> onToggleActive) {
        super(parentView, null, contract);
        this.onToggleActive = onToggleActive;
        initCard();
    }

    @Override
    protected String cardCssClassName() {
        return "workforce-entity-card";
    }

    @Override
    protected Component buildTitle() {
        String value = item.getEmployee() == null ? item.getContractType() : item.getEmployee().getFullName();
        return buildTitleSpan(value == null || value.isBlank() ? "-" : value, value);
    }

    @Override
    protected List<Button> buildActionButtons() {
        boolean active = Boolean.TRUE.equals(item.getActive());
        return List.of(WorkforceCardActions.icon(VaadinIcon.EYE,
                        "common.action.view", () -> parentView.openDetailsDialog(item)),
                WorkforceCardActions.icon(VaadinIcon.EDIT,
                        "workforce.card.action.edit.tooltip", () -> parentView.openUpdateDialog(item)),
                WorkforceCardActions.icon(active ? VaadinIcon.POWER_OFF : VaadinIcon.CHECK,
                        active ? "workforce.card.action.deactivate.tooltip"
                                : "workforce.card.action.activate.tooltip",
                        () -> onToggleActive.accept(item)));
    }

    @Override
    protected void buildBodyRows() {
        Span status = WorkforceCardContent.detail(I18n.t(Boolean.TRUE.equals(item.getActive())
                ? "contract.status.active" : "contract.status.inactive"));
        status.addClassName("status-chip");
        status.addClassName(Boolean.TRUE.equals(item.getActive())
                ? "status-chip--success" : "status-chip--neutral");
        add(WorkforceCardContent.detail(I18n.t("contract.card.period",
                        item.getStartDate(), item.getEndDate() == null ? "—" : item.getEndDate())),
                WorkforceCardContent.detail(I18n.t("contract.card.fte", item.getFte())),
                WorkforceCardContent.detail(item.getRuleSet() == null ? null : item.getRuleSet().getName()),
                status);
    }

    @Override
    protected String codeOf(EmployeeContractDto object) {
        return object == null ? null : object.getCode();
    }
}
