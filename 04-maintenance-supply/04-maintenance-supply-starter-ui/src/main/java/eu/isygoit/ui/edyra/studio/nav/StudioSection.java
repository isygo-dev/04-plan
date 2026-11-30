package eu.isygoit.ui.edyra.maintenancesupply.nav;

import com.vaadin.flow.component.icon.VaadinIcon;
import eu.isygoit.ui.common.component.INavRegistry;

import java.util.List;
import java.util.Optional;

/**
 * Lifecycle sections of the MAINTENANCE-SUPPLY drawer.
 * OVERVIEW is intentionally absent: it is rendered as a flat {@link com.vaadin.flow.component.sidenav.SideNav},
 * not a collapsible section.
 */
public enum MaintenanceSupplySection {

    ACADEMIC("edyra.maintenancesupply.section.academic", VaadinIcon.ACADEMY_CAP),
    LIFE("edyra.maintenancesupply.section.life", VaadinIcon.HEART),
    STRATEGY("edyra.maintenancesupply.section.strategy", VaadinIcon.BULLSEYE),
    ANALYSIS("edyra.maintenancesupply.section.analysis", VaadinIcon.CHART),
    COMMUNICATION("edyra.maintenancesupply.section.communication", VaadinIcon.COMMENTS),
    SETTINGS("edyra.maintenancesupply.section.settings", VaadinIcon.COG);

    public final String labelKey;
    public final VaadinIcon icon;

    MaintenanceSupplySection(String labelKey, VaadinIcon icon) {
        this.labelKey = labelKey;
        this.icon = icon;
    }

    public static Optional<MaintenanceSupplySection> fromKey(String sectionKey) {
        if (sectionKey == null) {
            return Optional.empty();
        }
        for (MaintenanceSupplySection s : values()) {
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