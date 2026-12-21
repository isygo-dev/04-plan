package eu.isygoit.ui.plan.workforce.views.qualifications;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.icon.VaadinIcon;
import eu.isygoit.dto.data.QualificationDto;
import eu.isygoit.i18n.I18n;
import eu.isygoit.ui.common.card.BaseCodeAssignableCard;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceCardActions;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceCardContent;

import java.util.List;

public final class QualificationCard extends BaseCodeAssignableCard<QualificationView, Void, QualificationDto> {

    public QualificationCard(QualificationView parentView, QualificationDto qualification) {
        super(parentView, null, qualification);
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
        add(WorkforceCardContent.detail(I18n.t(Boolean.TRUE.equals(item.getRegulated())
                        ? "qualification.status.regulated" : "qualification.status.unregulated")),
                WorkforceCardContent.detail(item.getValidityDays() == null ? null
                        : I18n.t("qualification.card.validity", item.getValidityDays().toString())));
    }

    @Override
    protected String codeOf(QualificationDto object) {
        return object == null ? null : object.getCode();
    }
}
