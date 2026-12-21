package eu.isygoit.ui.plan.aps.views.orders;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import eu.isygoit.dto.data.ProductionOrderDto;
import eu.isygoit.i18n.I18n;
import eu.isygoit.ui.common.card.BaseCard;
import eu.isygoit.ui.plan.aps.views.common.ApsCardActions;
import eu.isygoit.ui.plan.aps.views.common.ApsCardContent;
import eu.isygoit.ui.plan.aps.views.common.ApsEnumTag;
import eu.isygoit.ui.plan.aps.views.common.ApsGridColumns;

import java.time.LocalDate;
import java.util.List;

/**
 * Card of a customer order: reference, project (with its color), line, quantity and due date (red when an open order
 * is overdue), priority and status.
 */
public final class ProductionOrderCard extends BaseCard<ProductionOrderView, Void> {

    private final ProductionOrderDto item;

    public ProductionOrderCard(ProductionOrderView parentView, ProductionOrderDto order) {
        super(parentView, null);
        this.item = order;
        initCard();
    }

    @Override
    protected String cardCssClassName() {
        return "workforce-entity-card";
    }

    @Override
    protected Component buildTitle() {
        return buildTitleSpan(item.getReference(), item.getReference());
    }

    @Override
    protected List<Button> buildActionButtons() {
        return List.of(ApsCardActions.icon(VaadinIcon.EYE, "common.action.view",
                        () -> parentView.openDetailsDialog(item)),
                ApsCardActions.icon(VaadinIcon.EDIT, "aps.card.action.edit.tooltip",
                        () -> parentView.openUpdateDialog(item)));
    }

    @Override
    protected void buildBodyRows() {
        Span project = ApsCardContent.detail(item.getProject() == null ? null : item.getProject().getName());
        if (item.getProject() != null && item.getProject().getColor() != null
                && !item.getProject().getColor().isBlank()) {
            project.getStyle().set("border-left", "4px solid " + item.getProject().getColor())
                    .set("padding-left", "var(--lumo-space-s)");
        }
        add(project);
        add(ApsCardContent.detail(item.getLine() == null ? null : item.getLine().getName()));
        String unit = item.getLine() == null || item.getLine().getUnit() == null ? "" : item.getLine().getUnit();
        Span due = ApsCardContent.detail(I18n.t("aps.order.card.quantityDue", item.getQuantity(), unit,
                ApsGridColumns.date(item.getDueDate())));
        boolean open = item.getStatus() != null && item.getStatus().isOpen();
        if (open && item.getDueDate() != null && item.getDueDate().isBefore(LocalDate.now())) {
            due.getStyle().set("color", "var(--lumo-error-text-color)");
        }
        add(due);
        add(ApsEnumTag.ofOrUnknown(item.getPriority(), "aps.priority"));
        add(ApsEnumTag.ofOrUnknown(item.getStatus(), "aps.order.status"));
    }
}
