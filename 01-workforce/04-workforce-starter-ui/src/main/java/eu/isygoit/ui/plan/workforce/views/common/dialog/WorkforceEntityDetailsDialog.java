package eu.isygoit.ui.plan.workforce.views.common.dialog;

import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.icon.VaadinIcon;
import eu.isygoit.dto.extendable.AuditableIdAssignableDto;
import eu.isygoit.i18n.I18n;
import eu.isygoit.ui.common.component.BidiLtr;
import eu.isygoit.ui.common.component.LocaleAwareDateFormat;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.Collection;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Shared read-only details dialog for Workforce entities without a specialized detail layout.
 */
public final class WorkforceEntityDetailsDialog extends WorkforceDetailsDialog {

    private WorkforceEntityDetailsDialog(String title, AuditableIdAssignableDto<?> entity, Field... fields) {
        super(title);
        Div grid = createDetailGrid();
        Arrays.stream(fields).forEach(field ->
                addFieldToGrid(grid, field.icon(), field.label(), field.value()));
        String section = I18n.t("workforce.dialog.tab.details");
        addTab(section, createSection(section, grid));
        setAudit(entity);
    }

    public static void open(String title, AuditableIdAssignableDto<?> entity, Field... fields) {
        new WorkforceEntityDetailsDialog(title(title), entity, fields).open();
    }

    public static String title(String name) {
        return I18n.t("workforce.dialog.tab.details") + " — " + display(name);
    }

    public static Field field(String labelKey, VaadinIcon icon, Object value) {
        return new Field(icon, I18n.t(labelKey), display(value));
    }

    public static Field active(String labelKey, VaadinIcon icon, Boolean active) {
        String value = active == null ? "-" : I18n.t(active ? "grid.status.active" : "grid.status.inactive");
        return new Field(icon, I18n.t(labelKey), value);
    }

    public static Field bool(String labelKey, VaadinIcon icon, Boolean value) {
        String text = value == null ? "-" : I18n.t(value ? "common.yes" : "common.no");
        return new Field(icon, I18n.t(labelKey), text);
    }

    public static Field enumeration(String labelKey, VaadinIcon icon, Enum<?> value, String translationPrefix) {
        String text = value == null ? "-" : I18n.t(translationPrefix + value.name());
        return new Field(icon, I18n.t(labelKey), text);
    }

    public static Field enumerationLowerCase(String labelKey, VaadinIcon icon, Enum<?> value,
                                             String translationPrefix) {
        String text = value == null ? "-" : I18n.t(translationPrefix + value.name().toLowerCase(Locale.ROOT));
        return new Field(icon, I18n.t(labelKey), text);
    }

    public static String display(Object value) {
        if (value == null) {
            return "-";
        }
        if (value instanceof LocalDate date) {
            return BidiLtr.wrap(LocaleAwareDateFormat.format(date));
        }
        if (value instanceof LocalTime time) {
            return BidiLtr.wrap(time.toString());
        }
        if (value instanceof Collection<?> values) {
            return values.isEmpty() ? "-" : values.stream()
                    .map(WorkforceEntityDetailsDialog::display)
                    .collect(Collectors.joining(", "));
        }
        if (value instanceof Boolean bool) {
            return I18n.t(bool ? "common.yes" : "common.no");
        }
        return value.toString().isBlank() ? "-" : value.toString();
    }

    public record Field(VaadinIcon icon, String label, String value) {
    }
}
