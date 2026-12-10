package eu.isygoit.ui.plan.dispatch.nav;

import com.vaadin.flow.component.icon.VaadinIcon;
import eu.isygoit.ui.common.component.INavRegistry;

import java.util.List;

public final class DispatchNavRegistry implements INavRegistry {

    private static final String TRANSPORT = "dispatch/transport";
    private static final String CANTEEN = "dispatch/canteen";
    private static final String ADMISSIONS = "dispatch/admissions";

    public static final List<NavTarget> ALL = List.of(
            // ═══════════════════════════════════════════════════════════
            // APERÇU (sectionKey = null → bloc non-collapsible)
            // ═══════════════════════════════════════════════════════════
            new NavTarget("plan.dispatch.nav.dashboard", "dispatch/dashboard", VaadinIcon.HOME, "dispatch"),
            new NavTarget("plan.dispatch.nav.calendar", "dispatch/calendar", VaadinIcon.CALENDAR, "dispatch"),

            // ═══════════════════════════════════════════════════════════
            // ORGANISATION SCOLAIRE
            // ═══════════════════════════════════════════════════════════
            new NavTarget("plan.dispatch.nav.students", "dispatch/students", VaadinIcon.USER, "dispatch",
                    DispatchSection.ACADEMIC.labelKey, null),
            new NavTarget("plan.dispatch.nav.parents", "dispatch/parents", VaadinIcon.USER_HEART, "dispatch",
                    DispatchSection.ACADEMIC.labelKey, null),
            new NavTarget("plan.dispatch.nav.classes", "dispatch/school-classes", VaadinIcon.BOOK, "dispatch",
                    DispatchSection.ACADEMIC.labelKey, null),
            new NavTarget("plan.dispatch.nav.teachers", "dispatch/teachers", VaadinIcon.USER_STAR, "dispatch",
                    DispatchSection.ACADEMIC.labelKey, null),
            new NavTarget("plan.dispatch.nav.subjects", "dispatch/subjects", VaadinIcon.ABACUS, "dispatch",
                    DispatchSection.ACADEMIC.labelKey, null),
            new NavTarget("plan.dispatch.nav.timetables", "dispatch/timetables", VaadinIcon.CLOCK, "dispatch",
                    DispatchSection.ACADEMIC.labelKey, null),
            new NavTarget("plan.dispatch.nav.rooms", "dispatch/rooms", VaadinIcon.BUILDING, "dispatch",
                    DispatchSection.ACADEMIC.labelKey, null),
            new NavTarget("plan.dispatch.nav.school-sites", "dispatch/school-sites",
                    VaadinIcon.MAP_MARKER, "dispatch", DispatchSection.ACADEMIC.labelKey, null),
            new NavTarget("plan.dispatch.nav.room-utilization", "dispatch/room-utilization",
                    VaadinIcon.CHART_LINE, "dispatch", DispatchSection.ACADEMIC.labelKey, null),
            new NavTarget("plan.dispatch.nav.enrollments", "dispatch/enrollments", VaadinIcon.GROUP, "dispatch",
                    DispatchSection.ACADEMIC.labelKey, null),
            new NavTarget("plan.dispatch.nav.enrollment-capacity", "dispatch/enrollment-capacity",
                    VaadinIcon.PIE_CHART, "dispatch", DispatchSection.ACADEMIC.labelKey, null),

            // ═══════════════════════════════════════════════════════════
            // VIE SCOLAIRE — Transport (parent + 2 sous-items)
            // ═══════════════════════════════════════════════════════════
            new NavTarget("plan.dispatch.nav.transport", TRANSPORT, VaadinIcon.BUS, "dispatch",
                    DispatchSection.LIFE.labelKey, null),
            new NavTarget("plan.dispatch.nav.transport-address-map", TRANSPORT + "/address-map",
                    VaadinIcon.MAP_MARKER, "dispatch", DispatchSection.LIFE.labelKey, TRANSPORT),
            new NavTarget("plan.dispatch.nav.transport-simulation", TRANSPORT + "/simulation",
                    VaadinIcon.PLAY, "dispatch", DispatchSection.LIFE.labelKey, TRANSPORT),
            new NavTarget("plan.dispatch.nav.transport-safety", TRANSPORT + "/safety",
                    VaadinIcon.SHIELD, "dispatch", DispatchSection.LIFE.labelKey, TRANSPORT),

            // ─── Vie scolaire — Cantine (parent + 3 sous-items) ─────────
            new NavTarget("plan.dispatch.nav.canteen", CANTEEN, VaadinIcon.CUTLERY, "dispatch",
                    DispatchSection.LIFE.labelKey, null),
            new NavTarget("plan.dispatch.nav.canteen-menus", CANTEEN + "/menus",
                    VaadinIcon.MENU, "dispatch", DispatchSection.LIFE.labelKey, CANTEEN),
            new NavTarget("plan.dispatch.nav.canteen-reservations", CANTEEN + "/reservations",
                    VaadinIcon.CALENDAR_CLOCK, "dispatch", DispatchSection.LIFE.labelKey, CANTEEN),
            new NavTarget("plan.dispatch.nav.canteen-billing", CANTEEN + "/billing",
                    VaadinIcon.MONEY, "dispatch", DispatchSection.LIFE.labelKey, CANTEEN),

            // ─── Vie scolaire — autres (items plats) ────────────────────
            new NavTarget("plan.dispatch.nav.attendance", "dispatch/attendance",
                    VaadinIcon.CLIPBOARD_CHECK, "dispatch", DispatchSection.LIFE.labelKey, null),
            new NavTarget("plan.dispatch.nav.wellbeing-follow-ups", "dispatch/wellbeing-follow-ups",
                    VaadinIcon.HEART, "dispatch", DispatchSection.LIFE.labelKey, null),
            new NavTarget("plan.dispatch.nav.discipline", "dispatch/discipline",
                    VaadinIcon.GAVEL, "dispatch", DispatchSection.LIFE.labelKey, null),
            new NavTarget("plan.dispatch.nav.health", "dispatch/health",
                    VaadinIcon.HEART, "dispatch", DispatchSection.LIFE.labelKey, null),
            new NavTarget("plan.dispatch.nav.trips", "dispatch/trips",
                    VaadinIcon.MAP_MARKER, "dispatch", DispatchSection.LIFE.labelKey, null),
            new NavTarget("plan.dispatch.nav.class-councils", "dispatch/class-councils",
                    VaadinIcon.USERS, "dispatch", DispatchSection.LIFE.labelKey, null),

            // ═══════════════════════════════════════════════════════════
            // DISPATCHAGE STRATÉGIQUE
            // ═══════════════════════════════════════════════════════════
            new NavTarget("plan.dispatch.nav.administration", "dispatch/administration",
                    VaadinIcon.COG, "dispatch", DispatchSection.STRATEGY.labelKey, null),
            new NavTarget("plan.dispatch.nav.resources", "dispatch/resources",
                    VaadinIcon.CUBE, "dispatch", DispatchSection.STRATEGY.labelKey, null),
            new NavTarget("plan.dispatch.nav.budget", "dispatch/budget",
                    VaadinIcon.MONEY, "dispatch", DispatchSection.STRATEGY.labelKey, null),
            new NavTarget("plan.dispatch.nav.staff", "dispatch/staff",
                    VaadinIcon.USERS, "dispatch", DispatchSection.STRATEGY.labelKey, null),
            new NavTarget("plan.dispatch.nav.compliance", "dispatch/compliance",
                    VaadinIcon.SHIELD, "dispatch", DispatchSection.STRATEGY.labelKey, null),

            // ═══════════════════════════════════════════════════════════
            // ANALYSE & DÉCISION
            // ═══════════════════════════════════════════════════════════
            new NavTarget("plan.dispatch.nav.reports", "dispatch/reports",
                    VaadinIcon.FILE_TREE, "dispatch", DispatchSection.ANALYSIS.labelKey, null),
            new NavTarget("plan.dispatch.nav.admissions", ADMISSIONS,
                    VaadinIcon.USER_CHECK, "dispatch", DispatchSection.ANALYSIS.labelKey, null),
            new NavTarget("plan.dispatch.nav.admissions-groups", ADMISSIONS + "/groups",
                    VaadinIcon.GROUP, "dispatch", DispatchSection.ANALYSIS.labelKey, ADMISSIONS),
            new NavTarget("plan.dispatch.nav.performance", "dispatch/performance",
                    VaadinIcon.CHART_LINE, "dispatch", DispatchSection.ANALYSIS.labelKey, null),
            new NavTarget("plan.dispatch.nav.projects", "dispatch/projects",
                    VaadinIcon.ROCKET, "dispatch", DispatchSection.ANALYSIS.labelKey, null),
            new NavTarget("plan.dispatch.nav.kpi", "dispatch/kpi",
                    VaadinIcon.CALC, "dispatch", DispatchSection.ANALYSIS.labelKey, null),

            // ═══════════════════════════════════════════════════════════
            // COMMUNICATION
            // ═══════════════════════════════════════════════════════════
            new NavTarget("plan.dispatch.nav.recipient-groups", "dispatch/recipient-groups",
                    VaadinIcon.USERS, "dispatch", DispatchSection.COMMUNICATION.labelKey, null),
            new NavTarget("plan.dispatch.nav.messages", "dispatch/messages",
                    VaadinIcon.MEGAPHONE, "dispatch", DispatchSection.COMMUNICATION.labelKey, null),
            new NavTarget("plan.dispatch.nav.surveys", "dispatch/surveys",
                    VaadinIcon.CLIPBOARD_CHECK, "dispatch", DispatchSection.COMMUNICATION.labelKey, null),

            // ═══════════════════════════════════════════════════════════
            // PARAMÈTRES
            // ═══════════════════════════════════════════════════════════
            new NavTarget("plan.dispatch.nav.settings", "dispatch/settings",
                    VaadinIcon.SLIDERS, "dispatch", DispatchSection.SETTINGS.labelKey, null),
            new NavTarget("plan.dispatch.nav.profile", "dispatch/profile",
                    VaadinIcon.USER, "dispatch", DispatchSection.SETTINGS.labelKey, null)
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