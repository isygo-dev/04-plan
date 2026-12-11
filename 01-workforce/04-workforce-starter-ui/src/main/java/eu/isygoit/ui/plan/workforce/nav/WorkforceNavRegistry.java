package eu.isygoit.ui.plan.workforce.nav;

import com.vaadin.flow.component.icon.VaadinIcon;
import eu.isygoit.ui.common.component.INavRegistry;

import java.util.List;

public final class WorkforceNavRegistry implements INavRegistry {

    private static final String TRANSPORT = "workforce/transport";
    private static final String CANTEEN = "workforce/canteen";
    private static final String ADMISSIONS = "workforce/admissions";

    public static final List<NavTarget> ALL = List.of(
            // ═══════════════════════════════════════════════════════════
            // APERÇU (sectionKey = null → bloc non-collapsible)
            // ═══════════════════════════════════════════════════════════
            new NavTarget("plan.workforce.nav.dashboard", "workforce/dashboard", VaadinIcon.HOME, "workforce"),
            new NavTarget("plan.workforce.nav.calendar", "workforce/calendar", VaadinIcon.CALENDAR, "workforce"),
            new NavTarget("plan.workforce.nav.schedules", "workforce/schedules",
                    VaadinIcon.CALENDAR_CLOCK, "workforce"),

            // ═══════════════════════════════════════════════════════════
            // ORGANISATION SCOLAIRE
            // ═══════════════════════════════════════════════════════════
            new NavTarget("plan.workforce.nav.employees", "workforce/employees", VaadinIcon.USER, "workforce",
                    WorkforceSection.ACADEMIC.labelKey, null),
            new NavTarget("plan.workforce.nav.parents", "workforce/parents", VaadinIcon.USER_HEART, "workforce",
                    WorkforceSection.ACADEMIC.labelKey, null),
            new NavTarget("plan.workforce.nav.classes", "workforce/school-classes", VaadinIcon.BOOK, "workforce",
                    WorkforceSection.ACADEMIC.labelKey, null),
            new NavTarget("plan.workforce.nav.teachers", "workforce/teachers", VaadinIcon.USER_STAR, "workforce",
                    WorkforceSection.ACADEMIC.labelKey, null),
            new NavTarget("plan.workforce.nav.subjects", "workforce/subjects", VaadinIcon.ABACUS, "workforce",
                    WorkforceSection.ACADEMIC.labelKey, null),
            new NavTarget("plan.workforce.nav.timetables", "workforce/timetables", VaadinIcon.CLOCK, "workforce",
                    WorkforceSection.ACADEMIC.labelKey, null),
            new NavTarget("plan.workforce.nav.rooms", "workforce/rooms", VaadinIcon.BUILDING, "workforce",
                    WorkforceSection.ACADEMIC.labelKey, null),
            new NavTarget("plan.workforce.nav.sites", "workforce/sites",
                    VaadinIcon.MAP_MARKER, "workforce", WorkforceSection.ACADEMIC.labelKey, null),
            new NavTarget("plan.workforce.nav.positions", "workforce/positions",
                    VaadinIcon.BRIEFCASE, "workforce", WorkforceSection.ACADEMIC.labelKey, null),
            new NavTarget("plan.workforce.nav.shift-templates", "workforce/shift-templates",
                    VaadinIcon.CLOCK, "workforce", WorkforceSection.ACADEMIC.labelKey, null),
            new NavTarget("plan.workforce.nav.coverage-needs", "workforce/coverage-needs",
                    VaadinIcon.GROUP, "workforce", WorkforceSection.ACADEMIC.labelKey, null),
            new NavTarget("plan.workforce.nav.skills", "workforce/skills",
                    VaadinIcon.LIGHTBULB, "workforce", WorkforceSection.ACADEMIC.labelKey, null),
            new NavTarget("plan.workforce.nav.qualifications", "workforce/qualifications",
                    VaadinIcon.CLIPBOARD_CHECK, "workforce", WorkforceSection.ACADEMIC.labelKey, null),
            new NavTarget("plan.workforce.nav.teams", "workforce/teams",
                    VaadinIcon.USERS, "workforce", WorkforceSection.ACADEMIC.labelKey, null),
            new NavTarget("plan.workforce.nav.contracts", "workforce/contracts",
                    VaadinIcon.FILE_TEXT, "workforce", WorkforceSection.ACADEMIC.labelKey, null),
            new NavTarget("plan.workforce.nav.rule-sets", "workforce/rule-sets",
                    VaadinIcon.CLIPBOARD_CHECK, "workforce", WorkforceSection.ACADEMIC.labelKey, null),
            new NavTarget("plan.workforce.nav.availability", "workforce/availability",
                    VaadinIcon.CALENDAR_CLOCK, "workforce", WorkforceSection.ACADEMIC.labelKey, null),
            new NavTarget("plan.workforce.nav.room-utilization", "workforce/room-utilization",
                    VaadinIcon.CHART_LINE, "workforce", WorkforceSection.ACADEMIC.labelKey, null),
            new NavTarget("plan.workforce.nav.enrollments", "workforce/enrollments", VaadinIcon.GROUP, "workforce",
                    WorkforceSection.ACADEMIC.labelKey, null),
            new NavTarget("plan.workforce.nav.enrollment-capacity", "workforce/enrollment-capacity",
                    VaadinIcon.PIE_CHART, "workforce", WorkforceSection.ACADEMIC.labelKey, null),

            // ═══════════════════════════════════════════════════════════
            // VIE SCOLAIRE — Transport (parent + 2 sous-items)
            // ═══════════════════════════════════════════════════════════
            new NavTarget("plan.workforce.nav.transport", TRANSPORT, VaadinIcon.BUS, "workforce",
                    WorkforceSection.LIFE.labelKey, null),
            new NavTarget("plan.workforce.nav.transport-address-map", TRANSPORT + "/address-map",
                    VaadinIcon.MAP_MARKER, "workforce", WorkforceSection.LIFE.labelKey, TRANSPORT),
            new NavTarget("plan.workforce.nav.transport-simulation", TRANSPORT + "/simulation",
                    VaadinIcon.PLAY, "workforce", WorkforceSection.LIFE.labelKey, TRANSPORT),
            new NavTarget("plan.workforce.nav.transport-safety", TRANSPORT + "/safety",
                    VaadinIcon.SHIELD, "workforce", WorkforceSection.LIFE.labelKey, TRANSPORT),

            // ─── Vie scolaire — Cantine (parent + 3 sous-items) ─────────
            new NavTarget("plan.workforce.nav.canteen", CANTEEN, VaadinIcon.CUTLERY, "workforce",
                    WorkforceSection.LIFE.labelKey, null),
            new NavTarget("plan.workforce.nav.canteen-menus", CANTEEN + "/menus",
                    VaadinIcon.MENU, "workforce", WorkforceSection.LIFE.labelKey, CANTEEN),
            new NavTarget("plan.workforce.nav.canteen-reservations", CANTEEN + "/reservations",
                    VaadinIcon.CALENDAR_CLOCK, "workforce", WorkforceSection.LIFE.labelKey, CANTEEN),
            new NavTarget("plan.workforce.nav.canteen-billing", CANTEEN + "/billing",
                    VaadinIcon.MONEY, "workforce", WorkforceSection.LIFE.labelKey, CANTEEN),

            // ─── Vie scolaire — autres (items plats) ────────────────────
            new NavTarget("plan.workforce.nav.attendance", "workforce/attendance",
                    VaadinIcon.CLIPBOARD_CHECK, "workforce", WorkforceSection.LIFE.labelKey, null),
            new NavTarget("plan.workforce.nav.wellbeing-follow-ups", "workforce/wellbeing-follow-ups",
                    VaadinIcon.HEART, "workforce", WorkforceSection.LIFE.labelKey, null),
            new NavTarget("plan.workforce.nav.discipline", "workforce/discipline",
                    VaadinIcon.GAVEL, "workforce", WorkforceSection.LIFE.labelKey, null),
            new NavTarget("plan.workforce.nav.health", "workforce/health",
                    VaadinIcon.HEART, "workforce", WorkforceSection.LIFE.labelKey, null),
            new NavTarget("plan.workforce.nav.trips", "workforce/trips",
                    VaadinIcon.MAP_MARKER, "workforce", WorkforceSection.LIFE.labelKey, null),
            new NavTarget("plan.workforce.nav.class-councils", "workforce/class-councils",
                    VaadinIcon.USERS, "workforce", WorkforceSection.LIFE.labelKey, null),

            // ═══════════════════════════════════════════════════════════
            // WORKFORCEAGE STRATÉGIQUE
            // ═══════════════════════════════════════════════════════════
            new NavTarget("plan.workforce.nav.administration", "workforce/administration",
                    VaadinIcon.COG, "workforce", WorkforceSection.STRATEGY.labelKey, null),
            new NavTarget("plan.workforce.nav.resources", "workforce/resources",
                    VaadinIcon.CUBE, "workforce", WorkforceSection.STRATEGY.labelKey, null),
            new NavTarget("plan.workforce.nav.budget", "workforce/budget",
                    VaadinIcon.MONEY, "workforce", WorkforceSection.STRATEGY.labelKey, null),
            new NavTarget("plan.workforce.nav.staff", "workforce/staff",
                    VaadinIcon.USERS, "workforce", WorkforceSection.STRATEGY.labelKey, null),
            new NavTarget("plan.workforce.nav.compliance", "workforce/compliance",
                    VaadinIcon.SHIELD, "workforce", WorkforceSection.STRATEGY.labelKey, null),

            // ═══════════════════════════════════════════════════════════
            // ANALYSE & DÉCISION
            // ═══════════════════════════════════════════════════════════
            new NavTarget("plan.workforce.nav.reports", "workforce/reports",
                    VaadinIcon.FILE_TREE, "workforce", WorkforceSection.ANALYSIS.labelKey, null),
            new NavTarget("plan.workforce.nav.admissions", ADMISSIONS,
                    VaadinIcon.USER_CHECK, "workforce", WorkforceSection.ANALYSIS.labelKey, null),
            new NavTarget("plan.workforce.nav.admissions-groups", ADMISSIONS + "/groups",
                    VaadinIcon.GROUP, "workforce", WorkforceSection.ANALYSIS.labelKey, ADMISSIONS),
            new NavTarget("plan.workforce.nav.performance", "workforce/performance",
                    VaadinIcon.CHART_LINE, "workforce", WorkforceSection.ANALYSIS.labelKey, null),
            new NavTarget("plan.workforce.nav.projects", "workforce/projects",
                    VaadinIcon.ROCKET, "workforce", WorkforceSection.ANALYSIS.labelKey, null),
            new NavTarget("plan.workforce.nav.kpi", "workforce/kpi",
                    VaadinIcon.CALC, "workforce", WorkforceSection.ANALYSIS.labelKey, null),

            // ═══════════════════════════════════════════════════════════
            // COMMUNICATION
            // ═══════════════════════════════════════════════════════════
            new NavTarget("plan.workforce.nav.recipient-groups", "workforce/recipient-groups",
                    VaadinIcon.USERS, "workforce", WorkforceSection.COMMUNICATION.labelKey, null),
            new NavTarget("plan.workforce.nav.messages", "workforce/messages",
                    VaadinIcon.MEGAPHONE, "workforce", WorkforceSection.COMMUNICATION.labelKey, null),
            new NavTarget("plan.workforce.nav.surveys", "workforce/surveys",
                    VaadinIcon.CLIPBOARD_CHECK, "workforce", WorkforceSection.COMMUNICATION.labelKey, null),

            // ═══════════════════════════════════════════════════════════
            // PARAMÈTRES
            // ═══════════════════════════════════════════════════════════
            new NavTarget("plan.workforce.nav.settings", "workforce/settings",
                    VaadinIcon.SLIDERS, "workforce", WorkforceSection.SETTINGS.labelKey, null),
            new NavTarget("plan.workforce.nav.profile", "workforce/profile",
                    VaadinIcon.USER, "workforce", WorkforceSection.SETTINGS.labelKey, null)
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