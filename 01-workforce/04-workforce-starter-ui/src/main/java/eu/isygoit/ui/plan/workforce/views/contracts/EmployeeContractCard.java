package eu.isygoit.ui.plan.workforce.views.contracts;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import eu.isygoit.dto.data.EmployeeContractDto;
import eu.isygoit.i18n.I18n;
import eu.isygoit.ui.common.card.BaseCodeAssignableCard;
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
        return List.of(action(VaadinIcon.EDIT, "contract.card.edit",
                        () -> parentView.openUpdateDialog(item)),
                action(Boolean.TRUE.equals(item.getActive()) ? VaadinIcon.POWER_OFF : VaadinIcon.CHECK,
                        Boolean.TRUE.equals(item.getActive())
                                ? "contract.card.deactivate" : "contract.card.activate",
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
