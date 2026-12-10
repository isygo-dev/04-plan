package eu.isygoit.ui.plan.dispatch.nav;

import com.vaadin.flow.component.icon.VaadinIcon;
import eu.isygoit.ui.common.component.INavRegistry;

import java.util.List;
import java.util.Optional;

/**
 * Lifecycle sections of the DISPATCH drawer.
 * OVERVIEW is intentionally absent: it is rendered as a flat {@link com.vaadin.flow.component.sidenav.SideNav},
 * not a collapsible section.
 */
public enum DispatchSection {

    ACADEMIC("plan.dispatch.section.academic", VaadinIcon.ACADEMY_CAP),
    LIFE("plan.dispatch.section.life", VaadinIcon.HEART),
    STRATEGY("plan.dispatch.section.strategy", VaadinIcon.BULLSEYE),
    ANALYSIS("plan.dispatch.section.analysis", VaadinIcon.CHART),
    COMMUNICATION("plan.dispatch.section.communication", VaadinIcon.COMMENTS),
    SETTINGS("plan.dispatch.section.settings", VaadinIcon.COG);

    public final String labelKey;
    public final VaadinIcon icon;

    DispatchSection(String labelKey, VaadinIcon icon) {
        this.labelKey = labelKey;
        this.icon = icon;
    }

    public static Optional<DispatchSection> fromKey(String sectionKey) {
        if (sectionKey == null) {
            return Optional.empty();
        }
        for (DispatchSection s : values()) {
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