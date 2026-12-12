package eu.isygoit.ui.plan.workforce.views.availability;

import com.vaadin.flow.component.Component;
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
                EmployeePreferencePanel::matches, createAction);
        this.editAction = editAction;
        initPaginatedView();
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
