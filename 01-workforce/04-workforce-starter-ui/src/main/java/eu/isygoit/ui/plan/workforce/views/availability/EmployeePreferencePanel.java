package eu.isygoit.ui.plan.workforce.views.availability;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.icon.VaadinIcon;
import eu.isygoit.dto.data.EmployeePreferenceDto;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.workforce.EmployeePreferenceFeignService;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceListCard;

import java.util.Locale;
import java.util.function.Consumer;

final class EmployeePreferencePanel extends WorkforceAvailabilityPanel<EmployeePreferenceDto> {

    private final Consumer<EmployeePreferenceDto> editAction;

    EmployeePreferencePanel(EmployeePreferenceFeignService service, Runnable createAction,
            Consumer<EmployeePreferenceDto> editAction) {
        super("workforce.availability.tab.preferences", "workforce.preference.add",
                service::findAll, service::findAllFilteredByCriteria, service::getAnnotatedCriteria,
                EmployeePreferencePanel::matches, createAction, java.util.Map.of(), java.util.Map.of());
        this.editAction = editAction;
        initPaginatedView();
    }

    @Override
    protected boolean configureGrid(Grid<EmployeePreferenceDto> grid) {
        grid.addColumn(value -> WorkforceAvailabilityCardSupport.employeeLabel(value.getEmployee()))
                .setHeader(I18n.t("workforce.availability.employee")).setAutoWidth(true).setFlexGrow(1);
        grid.addColumn(value -> WorkforceAvailabilityCardSupport.weekdayLabel(value.getDayOfWeek()))
                .setHeader(I18n.t("workforce.availability.weekday")).setAutoWidth(true);
        grid.addColumn(EmployeePreferenceDto::getShiftCode)
                .setHeader(I18n.t("workforce.preference.shift")).setAutoWidth(true);
        grid.addColumn(EmployeePreferenceDto::getWeight)
                .setHeader(I18n.t("workforce.preference.weight")).setAutoWidth(true);
        grid.addColumn(value -> I18n.t(Boolean.TRUE.equals(value.getAvoid())
                        ? "workforce.preference.avoid" : "workforce.common.preferred"))
                .setHeader(I18n.t("workforce.preference.avoid")).setAutoWidth(true);
        addCardActionsColumn(grid);
        return true;
    }

    private static boolean matches(EmployeePreferenceDto value, String search) {
        if (search == null || search.isBlank()) {
            return true;
        }
        String query = search.toLowerCase(Locale.ROOT);
        return WorkforceAvailabilityCardSupport.employeeLabel(value.getEmployee()).toLowerCase(Locale.ROOT)
                .contains(query)
                || contains(value.getShiftCode(), query)
                || contains(WorkforceAvailabilityCardSupport.weekdayLabel(value.getDayOfWeek()), query);
    }

    private static boolean contains(String value, String query) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(query);
    }

    @Override
    protected Component renderItem(EmployeePreferenceDto value) {
        WorkforceListCard card = new WorkforceListCard(
                WorkforceAvailabilityCardSupport.employeeLabel(value.getEmployee()))
                .addDetail(VaadinIcon.CALENDAR, I18n.t("workforce.availability.weekday"),
                        WorkforceAvailabilityCardSupport.weekdayLabel(value.getDayOfWeek()))
                .addDetail(VaadinIcon.CLOCK, I18n.t("workforce.preference.shift"), value.getShiftCode())
                .addDetail(VaadinIcon.SLIDERS, I18n.t("workforce.preference.weight"),
                        String.valueOf(value.getWeight()));
        boolean avoid = Boolean.TRUE.equals(value.getAvoid());
        card.addTag(WorkforceListCard.badge(
                I18n.t(avoid ? "workforce.preference.avoid" : "workforce.common.preferred"),
                avoid ? WorkforceListCard.Tone.WARNING : WorkforceListCard.Tone.SUCCESS));
        return card.addActions(WorkforceAvailabilityCardSupport.action(
                "workforce.card.action.edit.tooltip", VaadinIcon.EDIT, () -> editAction.accept(value)));
    }
}
