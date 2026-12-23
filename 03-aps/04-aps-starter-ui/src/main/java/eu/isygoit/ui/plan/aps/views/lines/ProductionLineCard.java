package eu.isygoit.ui.plan.aps.views.lines;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import eu.isygoit.dto.data.LineDependencyDto;
import eu.isygoit.dto.data.ProductionLineDto;
import eu.isygoit.i18n.I18n;
import eu.isygoit.ui.common.card.BaseCard;
import eu.isygoit.ui.plan.aps.views.common.ApsCardActions;
import eu.isygoit.ui.plan.aps.views.common.ApsCardContent;
import eu.isygoit.ui.plan.aps.views.common.ApsCardLinks;
import eu.isygoit.ui.plan.aps.views.common.ApsEnumTag;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Card of a production line: project (with its color), output per shift, target, machines and dependencies, upstream
 * lines, status.
 */
public final class ProductionLineCard extends BaseCard<ProductionLineView, Void> {

    private static final int MAX_LINKED_MACHINES = 4;

    private final ProductionLineDto item;

    public ProductionLineCard(ProductionLineView parentView, ProductionLineDto line) {
        super(parentView, null);
        this.item = line;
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
        return List.of(ApsCardActions.icon(VaadinIcon.EYE, "common.action.view",
                        () -> parentView.openDetailsDialog(item)),
                ApsCardActions.icon(VaadinIcon.CHECK, "aps.actual.action.declare",
                        () -> parentView.openProductionActualDialog(item)),
                ApsCardActions.icon(VaadinIcon.EDIT, "aps.card.action.edit.tooltip",
                        () -> parentView.openUpdateDialog(item)));
    }

    @Override
    protected void buildBodyRows() {
        add(projectRow());
        String unit = item.getUnit() == null ? "" : item.getUnit();
        add(ApsCardContent.detail(I18n.t("aps.line.card.rate", item.getRatePerShift(), unit)));
        if (item.getTargetQuantity() != null && item.getTargetPeriod() != null) {
            add(ApsCardContent.detail(I18n.t("aps.line.card.target", item.getTargetQuantity(),
                    I18n.t("aps.period." + item.getTargetPeriod().name()))));
        }
        int needs = item.getMachineNeeds() == null ? 0 : item.getMachineNeeds().size();
        int dependencies = item.getDependencies() == null ? 0 : item.getDependencies().size();
        add(ApsCardContent.detail(I18n.t("aps.line.card.counts", needs, dependencies)));
        if (dependencies > 0) {
            String upstream = item.getDependencies().stream().map(LineDependencyDto::getUpstreamLineName)
                    .filter(value -> value != null && !value.isBlank()).distinct().collect(Collectors.joining(", "));
            add(ApsCardLinks.row(I18n.t("aps.line.card.upstream.label"), "aps/production-lines",
                    java.util.Arrays.asList(upstream.split(", ")), I18n.t("aps.link.line")));
        }
        addWorkforceLinks();
        add(ApsEnumTag.ofLabel(I18n.t(Boolean.TRUE.equals(item.getActive())
                        ? "grid.status.active" : "grid.status.inactive"),
                Boolean.TRUE.equals(item.getActive()) ? "ACTIVE" : "INACTIVE"));
    }

    /** Machines and site come from Workforce: link to their screen when this application serves it. */
    private void addWorkforceLinks() {
        List<String> machines = item.getNeedMachines() == null ? List.of() : item.getNeedMachines().stream()
                .map(machine -> machine.getMachineName()).filter(value -> value != null && !value.isBlank())
                .distinct().limit(MAX_LINKED_MACHINES).toList();
        if (!machines.isEmpty()) {
            add(ApsCardLinks.row(I18n.t("aps.line.card.machines"), "workforce/machines", machines,
                    I18n.t("aps.link.machine")));
        }
        if (item.getSiteName() != null && !item.getSiteName().isBlank()) {
            add(ApsCardLinks.row(I18n.t("aps.line.card.site"), "workforce/sites", List.of(item.getSiteName()),
                    I18n.t("aps.link.site")));
        }
    }

    private Span projectRow() {
        Span row = ApsCardContent.detail(item.getProject() == null ? null : item.getProject().getName());
        if (item.getProject() != null && item.getProject().getColor() != null
                && !item.getProject().getColor().isBlank()) {
            row.getStyle().set("border-left", "4px solid " + item.getProject().getColor())
                    .set("padding-left", "var(--lumo-space-s)");
        }
        return row;
    }
}
