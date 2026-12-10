package eu.isygoit.ui.plan.aps.nav;

import com.vaadin.flow.component.icon.VaadinIcon;
import eu.isygoit.ui.common.component.INavRegistry;

import java.util.List;

public final class ApsNavRegistry implements INavRegistry {

    private static final String TRANSPORT = "aps/transport";
    private static final String CANTEEN = "aps/canteen";
    private static final String ADMISSIONS = "aps/admissions";

    public static final List<NavTarget> ALL = List.of(
            // ═══════════════════════════════════════════════════════════
            // APERÇU (sectionKey = null → bloc non-collapsible)
            // ═══════════════════════════════════════════════════════════
            new NavTarget("plan.aps.nav.dashboard", "aps/dashboard", VaadinIcon.HOME, "aps"),
            new NavTarget("plan.aps.nav.calendar", "aps/calendar", VaadinIcon.CALENDAR, "aps"),

            // ═══════════════════════════════════════════════════════════
            // ORGANISATION SCOLAIRE
            // ═══════════════════════════════════════════════════════════
            new NavTarget("plan.aps.nav.students", "aps/students", VaadinIcon.USER, "aps",
                    ApsSection.ACADEMIC.labelKey, null),
            new NavTarget("plan.aps.nav.parents", "aps/parents", VaadinIcon.USER_HEART, "aps",
                    ApsSection.ACADEMIC.labelKey, null),
            new NavTarget("plan.aps.nav.classes", "aps/school-classes", VaadinIcon.BOOK, "aps",
                    ApsSection.ACADEMIC.labelKey, null),
            new NavTarget("plan.aps.nav.teachers", "aps/teachers", VaadinIcon.USER_STAR, "aps",
                    ApsSection.ACADEMIC.labelKey, null),
            new NavTarget("plan.aps.nav.subjects", "aps/subjects", VaadinIcon.ABACUS, "aps",
                    ApsSection.ACADEMIC.labelKey, null),
            new NavTarget("plan.aps.nav.timetables", "aps/timetables", VaadinIcon.CLOCK, "aps",
                    ApsSection.ACADEMIC.labelKey, null),
            new NavTarget("plan.aps.nav.rooms", "aps/rooms", VaadinIcon.BUILDING, "aps",
                    ApsSection.ACADEMIC.labelKey, null),
            new NavTarget("plan.aps.nav.school-sites", "aps/school-sites",
                    VaadinIcon.MAP_MARKER, "aps", ApsSection.ACADEMIC.labelKey, null),
            new NavTarget("plan.aps.nav.room-utilization", "aps/room-utilization",
                    VaadinIcon.CHART_LINE, "aps", ApsSection.ACADEMIC.labelKey, null),
            new NavTarget("plan.aps.nav.enrollments", "aps/enrollments", VaadinIcon.GROUP, "aps",
                    ApsSection.ACADEMIC.labelKey, null),
            new NavTarget("plan.aps.nav.enrollment-capacity", "aps/enrollment-capacity",
                    VaadinIcon.PIE_CHART, "aps", ApsSection.ACADEMIC.labelKey, null),

            // ═══════════════════════════════════════════════════════════
            // VIE SCOLAIRE — Transport (parent + 2 sous-items)
            // ═══════════════════════════════════════════════════════════
            new NavTarget("plan.aps.nav.transport", TRANSPORT, VaadinIcon.BUS, "aps",
                    ApsSection.LIFE.labelKey, null),
            new NavTarget("plan.aps.nav.transport-address-map", TRANSPORT + "/address-map",
                    VaadinIcon.MAP_MARKER, "aps", ApsSection.LIFE.labelKey, TRANSPORT),
            new NavTarget("plan.aps.nav.transport-simulation", TRANSPORT + "/simulation",
                    VaadinIcon.PLAY, "aps", ApsSection.LIFE.labelKey, TRANSPORT),
            new NavTarget("plan.aps.nav.transport-safety", TRANSPORT + "/safety",
                    VaadinIcon.SHIELD, "aps", ApsSection.LIFE.labelKey, TRANSPORT),

            // ─── Vie scolaire — Cantine (parent + 3 sous-items) ─────────
            new NavTarget("plan.aps.nav.canteen", CANTEEN, VaadinIcon.CUTLERY, "aps",
                    ApsSection.LIFE.labelKey, null),
            new NavTarget("plan.aps.nav.canteen-menus", CANTEEN + "/menus",
                    VaadinIcon.MENU, "aps", ApsSection.LIFE.labelKey, CANTEEN),
            new NavTarget("plan.aps.nav.canteen-reservations", CANTEEN + "/reservations",
                    VaadinIcon.CALENDAR_CLOCK, "aps", ApsSection.LIFE.labelKey, CANTEEN),
            new NavTarget("plan.aps.nav.canteen-billing", CANTEEN + "/billing",
                    VaadinIcon.MONEY, "aps", ApsSection.LIFE.labelKey, CANTEEN),

            // ─── Vie scolaire — autres (items plats) ────────────────────
            new NavTarget("plan.aps.nav.attendance", "aps/attendance",
                    VaadinIcon.CLIPBOARD_CHECK, "aps", ApsSection.LIFE.labelKey, null),
            new NavTarget("plan.aps.nav.wellbeing-follow-ups", "aps/wellbeing-follow-ups",
                    VaadinIcon.HEART, "aps", ApsSection.LIFE.labelKey, null),
            new NavTarget("plan.aps.nav.discipline", "aps/discipline",
                    VaadinIcon.GAVEL, "aps", ApsSection.LIFE.labelKey, null),
            new NavTarget("plan.aps.nav.health", "aps/health",
                    VaadinIcon.HEART, "aps", ApsSection.LIFE.labelKey, null),
            new NavTarget("plan.aps.nav.trips", "aps/trips",
                    VaadinIcon.MAP_MARKER, "aps", ApsSection.LIFE.labelKey, null),
            new NavTarget("plan.aps.nav.class-councils", "aps/class-councils",
                    VaadinIcon.USERS, "aps", ApsSection.LIFE.labelKey, null),

            // ═══════════════════════════════════════════════════════════
            // APSAGE STRATÉGIQUE
            // ═══════════════════════════════════════════════════════════
            new NavTarget("plan.aps.nav.administration", "aps/administration",
                    VaadinIcon.COG, "aps", ApsSection.STRATEGY.labelKey, null),
            new NavTarget("plan.aps.nav.resources", "aps/resources",
                    VaadinIcon.CUBE, "aps", ApsSection.STRATEGY.labelKey, null),
            new NavTarget("plan.aps.nav.budget", "aps/budget",
                    VaadinIcon.MONEY, "aps", ApsSection.STRATEGY.labelKey, null),
            new NavTarget("plan.aps.nav.staff", "aps/staff",
                    VaadinIcon.USERS, "aps", ApsSection.STRATEGY.labelKey, null),
            new NavTarget("plan.aps.nav.compliance", "aps/compliance",
                    VaadinIcon.SHIELD, "aps", ApsSection.STRATEGY.labelKey, null),

            // ═══════════════════════════════════════════════════════════
            // ANALYSE & DÉCISION
            // ═══════════════════════════════════════════════════════════
            new NavTarget("plan.aps.nav.reports", "aps/reports",
                    VaadinIcon.FILE_TREE, "aps", ApsSection.ANALYSIS.labelKey, null),
            new NavTarget("plan.aps.nav.admissions", ADMISSIONS,
                    VaadinIcon.USER_CHECK, "aps", ApsSection.ANALYSIS.labelKey, null),
            new NavTarget("plan.aps.nav.admissions-groups", ADMISSIONS + "/groups",
                    VaadinIcon.GROUP, "aps", ApsSection.ANALYSIS.labelKey, ADMISSIONS),
            new NavTarget("plan.aps.nav.performance", "aps/performance",
                    VaadinIcon.CHART_LINE, "aps", ApsSection.ANALYSIS.labelKey, null),
            new NavTarget("plan.aps.nav.projects", "aps/projects",
                    VaadinIcon.ROCKET, "aps", ApsSection.ANALYSIS.labelKey, null),
            new NavTarget("plan.aps.nav.kpi", "aps/kpi",
                    VaadinIcon.CALC, "aps", ApsSection.ANALYSIS.labelKey, null),

            // ═══════════════════════════════════════════════════════════
            // COMMUNICATION
            // ═══════════════════════════════════════════════════════════
            new NavTarget("plan.aps.nav.recipient-groups", "aps/recipient-groups",
                    VaadinIcon.USERS, "aps", ApsSection.COMMUNICATION.labelKey, null),
            new NavTarget("plan.aps.nav.messages", "aps/messages",
                    VaadinIcon.MEGAPHONE, "aps", ApsSection.COMMUNICATION.labelKey, null),
            new NavTarget("plan.aps.nav.surveys", "aps/surveys",
                    VaadinIcon.CLIPBOARD_CHECK, "aps", ApsSection.COMMUNICATION.labelKey, null),

            // ═══════════════════════════════════════════════════════════
            // PARAMÈTRES
            // ═══════════════════════════════════════════════════════════
            new NavTarget("plan.aps.nav.settings", "aps/settings",
                    VaadinIcon.SLIDERS, "aps", ApsSection.SETTINGS.labelKey, null),
            new NavTarget("plan.aps.nav.profile", "aps/profile",
                    VaadinIcon.USER, "aps", ApsSection.SETTINGS.labelKey, null)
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