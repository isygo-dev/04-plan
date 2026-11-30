package eu.isygoit.ui.plan.workforce.nav;

import com.vaadin.flow.component.icon.VaadinIcon;
import eu.isygoit.ui.common.component.INavRegistry;

import java.util.List;
import java.util.Optional;

/**
 * Lifecycle sections of the WORKFORCE drawer.
 * OVERVIEW is intentionally absent: it is rendered as a flat {@link com.vaadin.flow.component.sidenav.SideNav},
 * not a collapsible section.
 */
public enum WorkforceSection {

    ACADEMIC("plan.workforce.section.academic", VaadinIcon.ACADEMY_CAP),
    LIFE("plan.workforce.section.life", VaadinIcon.HEART),
    STRATEGY("plan.workforce.section.strategy", VaadinIcon.BULLSEYE),
    ANALYSIS("plan.workforce.section.analysis", VaadinIcon.CHART),
    COMMUNICATION("plan.workforce.section.communication", VaadinIcon.COMMENTS),
    SETTINGS("plan.workforce.section.settings", VaadinIcon.COG);

    public final String labelKey;
    public final VaadinIcon icon;

    WorkforceSection(String labelKey, VaadinIcon icon) {
        this.labelKey = labelKey;
        this.icon = icon;
    }

    public static Optional<WorkforceSection> fromKey(String sectionKey) {
        if (sectionKey == null) {
            return Optional.empty();
        }
        for (WorkforceSection s : values()) {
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