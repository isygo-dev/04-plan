package eu.isygoit.ui.plan.workforce.views.common;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.icon.VaadinIcon;
import eu.isygoit.i18n.I18n;

/**
 * Consistent icon-only card actions with localized tooltips and accessible names.
 */
public final class WorkforceCardActions {

    private WorkforceCardActions() {
    }

    public static Button icon(VaadinIcon icon, String tooltipKey, Runnable action) {
        return icon(icon, tooltipKey, action, false);
    }

    public static Button danger(VaadinIcon icon, String tooltipKey, Runnable action) {
        return icon(icon, tooltipKey, action, true);
    }

    private static Button icon(VaadinIcon icon, String tooltipKey, Runnable action, boolean danger) {
        String tooltip = I18n.t(tooltipKey);
        Button button = new Button(icon.create(), event -> action.run());
        button.addThemeVariants(ButtonVariant.LUMO_TERTIARY_INLINE);
        if (danger) {
            button.addThemeVariants(ButtonVariant.LUMO_ERROR);
        }
        button.addClassName("wams-action-btn");
        button.setTooltipText(tooltip);
        button.setAriaLabel(tooltip);
        return button;
    }
}
