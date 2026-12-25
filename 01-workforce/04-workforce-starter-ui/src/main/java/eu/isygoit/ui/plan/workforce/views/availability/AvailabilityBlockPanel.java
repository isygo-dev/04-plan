package eu.isygoit.ui.plan.workforce.views.availability;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.icon.VaadinIcon;
import eu.isygoit.dto.data.EmployeeAvailabilityBlockDto;
import eu.isygoit.enums.AvailabilityKind;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.workforce.EmployeeAvailabilityBlockFeignService;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceEnumTag;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceGridColumns;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceListCard;

import java.util.Locale;
import java.util.function.Consumer;

final class AvailabilityBlockPanel extends WorkforceAvailabilityPanel<EmployeeAvailabilityBlockDto> {

    private final Consumer<EmployeeAvailabilityBlockDto> editAction;

    AvailabilityBlockPanel(EmployeeAvailabilityBlockFeignService service, Runnable createAction,
            Consumer<EmployeeAvailabilityBlockDto> editAction) {
        super("workforce.availability.tab.blocks", "workforce.availability.add.block",
                service::findAll, service::findAllFilteredByCriteria, service::getAnnotatedCriteria,
                AvailabilityBlockPanel::matches, createAction,
                java.util.Map.of("kind", AvailabilityKind.class),
                java.util.Map.of("kind", "workforce.availability.kind"));
        this.editAction = editAction;
        initPaginatedView();
    }

    @Override
    protected boolean configureGrid(Grid<EmployeeAvailabilityBlockDto> grid) {
        grid.addColumn(value -> WorkforceAvailabilityCardSupport.employeeLabel(value.getEmployee()))
                .setHeader(I18n.t("workforce.availability.employee")).setAutoWidth(true).setFlexGrow(1);
        grid.addColumn(EmployeeAvailabilityBlockDto::getStartsAt)
                .setHeader(I18n.t("workforce.availability.from")).setAutoWidth(true);
        grid.addColumn(EmployeeAvailabilityBlockDto::getEndsAt)
                .setHeader(I18n.t("workforce.availability.to")).setAutoWidth(true);
        WorkforceGridColumns.tagColumn(grid, I18n.t("workforce.availability.kind"),
                EmployeeAvailabilityBlockDto::getKind, "workforce.availability.kind");
        grid.addColumn(value -> I18n.t(Boolean.TRUE.equals(value.getMandatory())
                        ? "workforce.common.yes" : "workforce.common.no"))
                .setHeader(I18n.t("workforce.availability.mandatory")).setAutoWidth(true);
        addCardActionsColumn(grid);
        return true;
    }

    private static boolean matches(EmployeeAvailabilityBlockDto value, String search) {
        if (search == null || search.isBlank()) {
            return true;
        }
        String query = search.toLowerCase(Locale.ROOT);
        return WorkforceAvailabilityCardSupport.employeeLabel(value.getEmployee()).toLowerCase(Locale.ROOT)
                .contains(query)
                || contains(value.getKind() == null ? null : value.getKind().name(), query)
                || contains(value.getStartsAt() == null ? null : value.getStartsAt().toString(), query)
                || contains(value.getEndsAt() == null ? null : value.getEndsAt().toString(), query);
    }

    private static boolean contains(String value, String query) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(query);
    }

    @Override
    protected Component renderItem(EmployeeAvailabilityBlockDto value) {
        WorkforceListCard card = new WorkforceListCard(
                WorkforceAvailabilityCardSupport.employeeLabel(value.getEmployee()))
                .addDetail(VaadinIcon.CALENDAR, I18n.t("workforce.availability.from"),
                        value.getStartsAt() == null ? null : value.getStartsAt().toString())
                .addDetail(VaadinIcon.CALENDAR, I18n.t("workforce.availability.to"),
                        value.getEndsAt() == null ? null : value.getEndsAt().toString());
        if (value.getKind() != null) {
            card.addTag(WorkforceListCard.badge(I18n.t("workforce.availability.kind") + ": "
                    + WorkforceEnumTag.label(value.getKind(), "workforce.availability.kind"),
                    WorkforceListCard.Tone.INFO));
        }
        WorkforceAvailabilityCardSupport.mandatoryTag(card, value.getMandatory());
        return card.addActions(WorkforceAvailabilityCardSupport.action(
                "workforce.card.action.edit.tooltip", VaadinIcon.EDIT, () -> editAction.accept(value)));
    }
}
