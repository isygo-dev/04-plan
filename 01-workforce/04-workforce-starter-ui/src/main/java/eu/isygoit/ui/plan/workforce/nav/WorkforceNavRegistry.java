package eu.isygoit.ui.plan.workforce.nav;

import com.vaadin.flow.component.icon.VaadinIcon;
import eu.isygoit.ui.common.component.INavRegistry;

import java.util.List;

public final class WorkforceNavRegistry implements INavRegistry {

    public static final List<NavTarget> ALL = List.of(
            new NavTarget("plan.workforce.nav.dashboard", "workforce/dashboard", VaadinIcon.HOME, "workforce"),
            new NavTarget("plan.workforce.nav.mySchedule", "workforce/my-schedule", VaadinIcon.USER, "workforce"),

            new NavTarget("plan.workforce.nav.schedules", "workforce/schedules",
                    VaadinIcon.CALENDAR_CLOCK, "workforce", WorkforceSection.PLANNING.labelKey, null),
            new NavTarget("plan.workforce.nav.scheduleArchives", "workforce/schedule-archives",
                    VaadinIcon.ARCHIVE, "workforce", WorkforceSection.PLANNING.labelKey, null),
            // Not implemented yet: shown by WorkforcePlaceholderView until the matching step of the production plan
            new NavTarget("plan.workforce.nav.events", "workforce/events",
                    VaadinIcon.WARNING, "workforce", WorkforceSection.PLANNING.labelKey, null),
            new NavTarget("plan.workforce.nav.production-dashboard", "workforce/production-dashboard",
                    VaadinIcon.DASHBOARD, "workforce", WorkforceSection.PLANNING.labelKey, null),
            new NavTarget("plan.workforce.nav.optimization-profiles", "workforce/optimization-profiles",
                    VaadinIcon.SLIDERS, "workforce", WorkforceSection.PLANNING.labelKey, null),

            new NavTarget("plan.workforce.nav.employees", "workforce/employees",
                    VaadinIcon.USER, "workforce", WorkforceSection.PEOPLE.labelKey, null),
            new NavTarget("plan.workforce.nav.teams", "workforce/teams",
                    VaadinIcon.USERS, "workforce", WorkforceSection.PEOPLE.labelKey, null),
            new NavTarget("plan.workforce.nav.contracts", "workforce/contracts",
                    VaadinIcon.FILE_TEXT, "workforce", WorkforceSection.PEOPLE.labelKey, null),
            new NavTarget("plan.workforce.nav.availability", "workforce/availability",
                    VaadinIcon.CALENDAR_CLOCK, "workforce", WorkforceSection.PEOPLE.labelKey, null),

            new NavTarget("plan.workforce.nav.machines", "workforce/machines",
                    VaadinIcon.COG, "workforce", WorkforceSection.EQUIPMENT.labelKey, null),
            new NavTarget("plan.workforce.nav.machine-shift-needs", "workforce/machine-shift-needs",
                    VaadinIcon.CLOCK, "workforce", WorkforceSection.EQUIPMENT.labelKey, null),
            // Not implemented yet: shown by WorkforcePlaceholderView until the matching step of the production plan
            new NavTarget("plan.workforce.nav.machine-unavailability", "workforce/machine-unavailability",
                    VaadinIcon.TOOLS, "workforce", WorkforceSection.EQUIPMENT.labelKey, null),

            new NavTarget("plan.workforce.nav.sites", "workforce/sites",
                    VaadinIcon.MAP_MARKER, "workforce", WorkforceSection.SETUP.labelKey, null),
            new NavTarget("plan.workforce.nav.positions", "workforce/positions",
                    VaadinIcon.BRIEFCASE, "workforce", WorkforceSection.SETUP.labelKey, null),
            new NavTarget("plan.workforce.nav.skills", "workforce/skills",
                    VaadinIcon.LIGHTBULB, "workforce", WorkforceSection.SETUP.labelKey, null),
            new NavTarget("plan.workforce.nav.qualifications", "workforce/qualifications",
                    VaadinIcon.CLIPBOARD_CHECK, "workforce", WorkforceSection.SETUP.labelKey, null),
            new NavTarget("plan.workforce.nav.shift-templates", "workforce/shift-templates",
                    VaadinIcon.CLOCK, "workforce", WorkforceSection.SETUP.labelKey, null),
            new NavTarget("plan.workforce.nav.coverage-needs", "workforce/coverage-needs",
                    VaadinIcon.GROUP, "workforce", WorkforceSection.SETUP.labelKey, null),
            new NavTarget("plan.workforce.nav.rule-sets", "workforce/rule-sets",
                    VaadinIcon.CLIPBOARD_CHECK, "workforce", WorkforceSection.SETUP.labelKey, null)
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
