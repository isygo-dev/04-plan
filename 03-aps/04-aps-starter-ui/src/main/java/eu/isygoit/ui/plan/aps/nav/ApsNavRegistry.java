package eu.isygoit.ui.plan.aps.nav;

import com.vaadin.flow.component.icon.VaadinIcon;
import eu.isygoit.ui.common.component.INavRegistry;

import java.util.List;

public final class ApsNavRegistry implements INavRegistry {

    public static final List<NavTarget> ALL = List.of(
            // Start page (no section: flat block)
            new NavTarget("plan.aps.nav.start", "aps/dashboard", VaadinIcon.HOME, "aps"),

            // Production data. Projects, lines, orders and materials are shown by ApsPlaceholderView until the
            // matching step of the production plan delivers the real screen.
            new NavTarget("plan.aps.nav.projects", "aps/projects", VaadinIcon.ROCKET, "aps",
                    ApsSection.PRODUCTION.labelKey, null),
            new NavTarget("plan.aps.nav.production-lines", "aps/production-lines", VaadinIcon.CLUSTER, "aps",
                    ApsSection.PRODUCTION.labelKey, null),
            new NavTarget("plan.aps.nav.production-orders", "aps/production-orders", VaadinIcon.CLIPBOARD_TEXT, "aps",
                    ApsSection.PRODUCTION.labelKey, null),
            new NavTarget("plan.aps.nav.materials", "aps/materials", VaadinIcon.CUBES, "aps",
                    ApsSection.PRODUCTION.labelKey, null),

            // Configuration
            new NavTarget("plan.aps.nav.setup-matrix", "aps/setup-matrix", VaadinIcon.TABLE, "aps",
                    ApsSection.CONFIGURATION.labelKey, null),
            new NavTarget("plan.aps.nav.production-import", "aps/production-import", VaadinIcon.UPLOAD, "aps",
                    ApsSection.CONFIGURATION.labelKey, null),
            new NavTarget("plan.aps.nav.profile", "aps/profile", VaadinIcon.USER, "aps",
                    ApsSection.CONFIGURATION.labelKey, null)
    );

    @Override
    public String moduleLabelKey(String moduleKey) {
        return "common.nav.module." + moduleKey;
    }

    @Override
    public List<NavTarget> getAll() {
        return ALL;
    }
}