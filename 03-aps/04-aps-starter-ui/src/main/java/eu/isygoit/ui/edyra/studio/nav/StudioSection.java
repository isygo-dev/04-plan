package eu.isygoit.ui.edyra.aps.nav;

import com.vaadin.flow.component.icon.VaadinIcon;
import eu.isygoit.ui.common.component.INavRegistry;

import java.util.List;
import java.util.Optional;

/**
 * Lifecycle sections of the APS drawer.
 * OVERVIEW is intentionally absent: it is rendered as a flat {@link com.vaadin.flow.component.sidenav.SideNav},
 * not a collapsible section.
 */
public enum ApsSection {

    ACADEMIC("edyra.aps.section.academic", VaadinIcon.ACADEMY_CAP),
    LIFE("edyra.aps.section.life", VaadinIcon.HEART),
    STRATEGY("edyra.aps.section.strategy", VaadinIcon.BULLSEYE),
    ANALYSIS("edyra.aps.section.analysis", VaadinIcon.CHART),
    COMMUNICATION("edyra.aps.section.communication", VaadinIcon.COMMENTS),
    SETTINGS("edyra.aps.section.settings", VaadinIcon.COG);

    public final String labelKey;
    public final VaadinIcon icon;

    ApsSection(String labelKey, VaadinIcon icon) {
        this.labelKey = labelKey;
        this.icon = icon;
    }

    public static Optional<ApsSection> fromKey(String sectionKey) {
        if (sectionKey == null) {
            return Optional.empty();
        }
        for (ApsSection s : values()) {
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