package eu.isygoit.ui.plan.workforce.views.availability;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.icon.VaadinIcon;
import eu.isygoit.dto.data.EmployeeMinDto;
import eu.isygoit.i18n.I18n;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceCardActions;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceListCard;
import org.springframework.util.StringUtils;

import java.time.DayOfWeek;
import java.time.format.TextStyle;
import java.util.Locale;
import java.util.Objects;

final class WorkforceAvailabilityCardSupport {

    private WorkforceAvailabilityCardSupport() {
    }

    static String employeeLabel(EmployeeMinDto employee) {
        return employee == null ? "" : (StringUtils.hasText(employee.getFirstName())
                ? employee.getFirstName() + " " : "")
                + (StringUtils.hasText(employee.getLastName())
                ? employee.getLastName() : "#" + employee.getId());
    }

    static String weekdayLabel(Integer day) {
        if (day == null || day < 1 || day > 7) {
            return "-";
        }
        Locale locale = I18n.getCurrentLocale();
        return DayOfWeek.of(day).getDisplayName(TextStyle.FULL,
                locale == null ? Locale.getDefault() : locale);
    }

    static String range(Object from, Object to) {
        return Objects.toString(from, "-") + " – " + Objects.toString(to, "-");
    }

    static Button action(String tooltipKey, VaadinIcon icon, Runnable action, ButtonVariant... variants) {
        Button button = WorkforceCardActions.icon(icon, tooltipKey, action);
        if (variants.length > 0) {
            button.addThemeVariants(variants);
        }
        return button;
    }

    static WorkforceListCard mandatoryTag(WorkforceListCard card, Boolean mandatory) {
        boolean isMandatory = Boolean.TRUE.equals(mandatory);
        card.addTag(WorkforceListCard.badge(
                I18n.t("workforce.availability.mandatory") + ": "
                        + I18n.t(isMandatory ? "workforce.common.yes" : "workforce.common.no"),
                isMandatory ? WorkforceListCard.Tone.INFO : WorkforceListCard.Tone.NEUTRAL));
        return card;
    }
}
