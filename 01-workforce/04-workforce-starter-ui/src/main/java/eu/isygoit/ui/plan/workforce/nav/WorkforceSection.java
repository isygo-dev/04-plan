package eu.isygoit.ui.plan.workforce.nav;

import com.vaadin.flow.component.icon.VaadinIcon;
import eu.isygoit.ui.common.component.INavRegistry;

import java.util.List;
import java.util.Optional;

/**
 * Workforce areas shown as collapsible sections in the navigation drawer.
 * The dashboard is rendered separately as a flat navigation item.
 */
public enum WorkforceSection {

    PLANNING("plan.workforce.section.planning", VaadinIcon.CALENDAR_CLOCK),
    PEOPLE("plan.workforce.section.people", VaadinIcon.USERS),
    EQUIPMENT("plan.workforce.section.equipment", VaadinIcon.TOOLS),
    SETUP("plan.workforce.section.setup", VaadinIcon.COG);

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