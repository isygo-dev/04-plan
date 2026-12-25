package eu.isygoit.ui.plan.workforce.views.availability;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.icon.VaadinIcon;
import eu.isygoit.dto.data.EmployeeAvailabilityDto;
import eu.isygoit.enums.AvailabilityKind;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.workforce.EmployeeAvailabilityFeignService;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceEnumTag;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceGridColumns;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceListCard;

import java.util.Locale;
import java.util.function.Consumer;

final class WeeklyAvailabilityPanel extends WorkforceAvailabilityPanel<EmployeeAvailabilityDto> {

    private final Consumer<EmployeeAvailabilityDto> editAction;

    WeeklyAvailabilityPanel(EmployeeAvailabilityFeignService service, Runnable createAction,
            Consumer<EmployeeAvailabilityDto> editAction) {
        super("workforce.availability.tab.weekly", "workforce.availability.add.weekly",
                service::findAll, service::findAllFilteredByCriteria, service::getAnnotatedCriteria,
                WeeklyAvailabilityPanel::matches, createAction,
                java.util.Map.of("kind", AvailabilityKind.class),
                java.util.Map.of("kind", "workforce.availability.kind"));
        this.editAction = editAction;
        initPaginatedView();
    }

    @Override
    protected boolean configureGrid(Grid<EmployeeAvailabilityDto> grid) {
        grid.addColumn(value -> WorkforceAvailabilityCardSupport.employeeLabel(value.getEmployee()))
                .setHeader(I18n.t("workforce.availability.employee")).setAutoWidth(true).setFlexGrow(1);
        grid.addColumn(value -> WorkforceAvailabilityCardSupport.weekdayLabel(value.getDayOfWeek()))
                .setHeader(I18n.t("workforce.availability.weekday")).setAutoWidth(true);
        grid.addColumn(EmployeeAvailabilityDto::getStartTime)
                .setHeader(I18n.t("workforce.availability.from")).setAutoWidth(true);
        grid.addColumn(EmployeeAvailabilityDto::getEndTime)
                .setHeader(I18n.t("workforce.availability.to")).setAutoWidth(true);
        WorkforceGridColumns.tagColumn(grid, I18n.t("workforce.availability.kind"),
                EmployeeAvailabilityDto::getKind, "workforce.availability.kind");
        grid.addColumn(value -> I18n.t(Boolean.TRUE.equals(value.getMandatory())
                        ? "workforce.common.yes" : "workforce.common.no"))
                .setHeader(I18n.t("workforce.availability.mandatory")).setAutoWidth(true);
        addCardActionsColumn(grid);
        return true;
    }

    private static boolean matches(EmployeeAvailabilityDto value, String search) {
        if (search == null || search.isBlank()) {
            return true;
        }
        String query = search.toLowerCase(Locale.ROOT);
        return WorkforceAvailabilityCardSupport.employeeLabel(value.getEmployee()).toLowerCase(Locale.ROOT)
                .contains(query)
                || contains(WorkforceAvailabilityCardSupport.weekdayLabel(value.getDayOfWeek()), query)
                || contains(value.getKind() == null ? null : value.getKind().name(), query);
    }

    private static boolean contains(String value, String query) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(query);
    }

    @Override
    protected Component renderItem(EmployeeAvailabilityDto value) {
        WorkforceListCard card = new WorkforceListCard(
                WorkforceAvailabilityCardSupport.employeeLabel(value.getEmployee()))
                .addDetail(VaadinIcon.CALENDAR, I18n.t("workforce.availability.weekday"),
                        WorkforceAvailabilityCardSupport.weekdayLabel(value.getDayOfWeek()))
                .addDetail(VaadinIcon.CLOCK, I18n.t("workforce.availability.hours"),
                        WorkforceAvailabilityCardSupport.range(value.getStartTime(), value.getEndTime()));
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
