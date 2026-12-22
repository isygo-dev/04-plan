package eu.isygoit.ui.plan.aps.views.materials;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import eu.isygoit.dto.data.MaterialDeliveryDto;
import eu.isygoit.dto.data.MaterialDto;
import eu.isygoit.i18n.I18n;
import eu.isygoit.ui.common.card.BaseCard;
import eu.isygoit.ui.plan.aps.views.common.ApsCardActions;
import eu.isygoit.ui.plan.aps.views.common.ApsCardContent;
import eu.isygoit.ui.plan.aps.views.common.ApsEnumTag;
import eu.isygoit.ui.plan.aps.views.common.ApsGridColumns;

import java.util.List;

public final class MaterialCard extends BaseCard<MaterialView, Void> {

    private final MaterialDto material;
    private final MaterialDeliveryDto nextDelivery;

    public MaterialCard(MaterialView parentView, MaterialDto material, MaterialDeliveryDto nextDelivery) {
        super(parentView, null);
        this.material = material;
        this.nextDelivery = nextDelivery;
        initCard();
    }

    @Override
    protected String cardCssClassName() {
        return "workforce-entity-card";
    }

    @Override
    protected Component buildTitle() {
        return buildTitleSpan(material.getName(), material.getName());
    }

    @Override
    protected List<Button> buildActionButtons() {
        return List.of(
                ApsCardActions.icon(VaadinIcon.EYE, "common.action.view",
                        () -> parentView.openDetailsDialog(material)),
                ApsCardActions.icon(VaadinIcon.EDIT, "aps.card.action.edit.tooltip",
                        () -> parentView.openUpdateDialog(material)));
    }

    @Override
    protected void buildBodyRows() {
        add(ApsCardContent.detail(material.getCode()));
        add(ApsEnumTag.ofOrUnknown(material.getKind(), "aps.material.kind"));
        add(stockMeter());
        if (nextDelivery != null) {
            add(ApsCardContent.detail(I18n.t("aps.material.card.nextDelivery",
                    ApsGridColumns.date(nextDelivery.getDeliveryDate()), nextDelivery.getQuantity(),
                    material.getUnit())));
        }
    }

    private Component stockMeter() {
        Div meter = new Div();
        meter.setWidthFull();
        Span label = ApsCardContent.detail(I18n.t("aps.material.card.stock",
                material.getInitialStock(), material.getUnit(),
                material.getMinStock() == null ? "—" : material.getMinStock(),
                material.getMaxStock() == null ? "—" : material.getMaxStock()));
        meter.add(label);
        if (material.getMaxStock() != null && material.getMaxStock().signum() > 0) {
            double ratio = material.getInitialStock().doubleValue() / material.getMaxStock().doubleValue();
            Div track = new Div();
            track.setWidthFull();
            track.getStyle().set("height", "0.35rem").set("background", "var(--lumo-contrast-10pct)")
                    .set("border-radius", "var(--lumo-border-radius-pill)").set("overflow", "hidden");
            Div fill = new Div();
            fill.setWidth(Math.round(Math.min(1d, Math.max(0d, ratio)) * 100) + "%");
            fill.setHeightFull();
            fill.getStyle().set("background", "var(--lumo-primary-color)")
                    .set("border-radius", "var(--lumo-border-radius-pill)");
            track.add(fill);
            meter.add(track);
        }
        return meter;
    }
}
