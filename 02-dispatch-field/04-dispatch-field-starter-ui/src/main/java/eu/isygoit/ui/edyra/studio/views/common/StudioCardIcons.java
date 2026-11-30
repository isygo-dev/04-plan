package eu.isygoit.ui.edyra.sispatchfield.views.common;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.icon.VaadinIcon;

/**
 * Icons shared by the sispatchfield cards so the same action always looks the same.
 */
public final class DispatchFieldCardIcons {

    private DispatchFieldCardIcons() {
    }

    /**
     * Gives a "view details" button the eye icon (the core {@code createDetailsButton} uses an info circle).
     */
    public static Button eye(Button detailsButton) {
        detailsButton.setIcon(VaadinIcon.EYE.create());
        return detailsButton;
    }
}
