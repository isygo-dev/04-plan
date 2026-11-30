package eu.isygoit.ui.edyra.sispatchfield.nav;

import com.vaadin.flow.component.icon.VaadinIcon;
import eu.isygoit.ui.common.component.INavRegistry;

import java.util.List;
import java.util.Optional;

/**
 * Lifecycle sections of the DISPATCH-FIELD drawer.
 * OVERVIEW is intentionally absent: it is rendered as a flat {@link com.vaadin.flow.component.sidenav.SideNav},
 * not a collapsible section.
 */
public enum DispatchFieldSection {

    ACADEMIC("edyra.sispatchfield.section.academic", VaadinIcon.ACADEMY_CAP),
    LIFE("edyra.sispatchfield.section.life", VaadinIcon.HEART),
    STRATEGY("edyra.sispatchfield.section.strategy", VaadinIcon.BULLSEYE),
    ANALYSIS("edyra.sispatchfield.section.analysis", VaadinIcon.CHART),
    COMMUNICATION("edyra.sispatchfield.section.communication", VaadinIcon.COMMENTS),
    SETTINGS("edyra.sispatchfield.section.settings", VaadinIcon.COG);

    public final String labelKey;
    public final VaadinIcon icon;

    DispatchFieldSection(String labelKey, VaadinIcon icon) {
        this.labelKey = labelKey;
        this.icon = icon;
    }

    public static Optional<DispatchFieldSection> fromKey(String sectionKey) {
        if (sectionKey == null) {
            return Optional.empty();
        }
        for (DispatchFieldSection s : values()) {
            if (s.labelKey.equals(sectionKey)) {
                return Optional.of(s);
            }
        }
        return Optional.empty();
    }

    /**
     * First top-level route of this section, used as the breadcrumb target when clicking the section label.
     */
    public Optional<String> firstRoute(List<INavRegistry.NavTarget> registry) {
        return registry.stream()
                .filter(t -> this.labelKey.equals(t.sectionKey()))
                .filter(t -> t.parentRoute() == null)
                .map(INavRegistry.NavTarget::route)
                .findFirst();
    }
}