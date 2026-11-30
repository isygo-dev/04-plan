package eu.isygoit.ui.edyra.aps.nav;

import com.vaadin.flow.component.icon.VaadinIcon;
import eu.isygoit.ui.common.component.INavRegistry;

import java.util.List;

public final class EdyraApsNavRegistry implements INavRegistry {

    private static final String TRANSPORT = "edyra-aps/transport";
    private static final String CANTEEN = "edyra-aps/canteen";
    private static final String ADMISSIONS = "edyra-aps/admissions";

    public static final List<NavTarget> ALL = List.of(
            // ═══════════════════════════════════════════════════════════
            // APERÇU (sectionKey = null → bloc non-collapsible)
            // ═══════════════════════════════════════════════════════════
            new NavTarget("edyra.aps.nav.dashboard", "edyra-aps/dashboard", VaadinIcon.HOME, "edyra-aps"),
            new NavTarget("edyra.aps.nav.calendar", "edyra-aps/calendar", VaadinIcon.CALENDAR, "edyra-aps"),

            // ═══════════════════════════════════════════════════════════
            // ORGANISATION SCOLAIRE
            // ═══════════════════════════════════════════════════════════
            new NavTarget("edyra.aps.nav.students", "edyra-aps/students", VaadinIcon.USER, "edyra-aps",
                    ApsSection.ACADEMIC.labelKey, null),
            new NavTarget("edyra.aps.nav.parents", "edyra-aps/parents", VaadinIcon.USER_HEART, "edyra-aps",
                    ApsSection.ACADEMIC.labelKey, null),
            new NavTarget("edyra.aps.nav.classes", "edyra-aps/school-classes", VaadinIcon.BOOK, "edyra-aps",
                    ApsSection.ACADEMIC.labelKey, null),
            new NavTarget("edyra.aps.nav.teachers", "edyra-aps/teachers", VaadinIcon.USER_STAR, "edyra-aps",
                    ApsSection.ACADEMIC.labelKey, null),
            new NavTarget("edyra.aps.nav.subjects", "edyra-aps/subjects", VaadinIcon.ABACUS, "edyra-aps",
                    ApsSection.ACADEMIC.labelKey, null),
            new NavTarget("edyra.aps.nav.timetables", "edyra-aps/timetables", VaadinIcon.CLOCK, "edyra-aps",
                    ApsSection.ACADEMIC.labelKey, null),
            new NavTarget("edyra.aps.nav.rooms", "edyra-aps/rooms", VaadinIcon.BUILDING, "edyra-aps",
                    ApsSection.ACADEMIC.labelKey, null),
            new NavTarget("edyra.aps.nav.school-sites", "edyra-aps/school-sites",
                    VaadinIcon.MAP_MARKER, "edyra-aps", ApsSection.ACADEMIC.labelKey, null),
            new NavTarget("edyra.aps.nav.room-utilization", "edyra-aps/room-utilization",
                    VaadinIcon.CHART_LINE, "edyra-aps", ApsSection.ACADEMIC.labelKey, null),
            new NavTarget("edyra.aps.nav.enrollments", "edyra-aps/enrollments", VaadinIcon.GROUP, "edyra-aps",
                    ApsSection.ACADEMIC.labelKey, null),
            new NavTarget("edyra.aps.nav.enrollment-capacity", "edyra-aps/enrollment-capacity",
                    VaadinIcon.PIE_CHART, "edyra-aps", ApsSection.ACADEMIC.labelKey, null),

            // ═══════════════════════════════════════════════════════════
            // VIE SCOLAIRE — Transport (parent + 2 sous-items)
            // ═══════════════════════════════════════════════════════════
            new NavTarget("edyra.aps.nav.transport", TRANSPORT, VaadinIcon.BUS, "edyra-aps",
                    ApsSection.LIFE.labelKey, null),
            new NavTarget("edyra.aps.nav.transport-address-map", TRANSPORT + "/address-map",
                    VaadinIcon.MAP_MARKER, "edyra-aps", ApsSection.LIFE.labelKey, TRANSPORT),
            new NavTarget("edyra.aps.nav.transport-simulation", TRANSPORT + "/simulation",
                    VaadinIcon.PLAY, "edyra-aps", ApsSection.LIFE.labelKey, TRANSPORT),
            new NavTarget("edyra.aps.nav.transport-safety", TRANSPORT + "/safety",
                    VaadinIcon.SHIELD, "edyra-aps", ApsSection.LIFE.labelKey, TRANSPORT),

            // ─── Vie scolaire — Cantine (parent + 3 sous-items) ─────────
            new NavTarget("edyra.aps.nav.canteen", CANTEEN, VaadinIcon.CUTLERY, "edyra-aps",
                    ApsSection.LIFE.labelKey, null),
            new NavTarget("edyra.aps.nav.canteen-menus", CANTEEN + "/menus",
                    VaadinIcon.MENU, "edyra-aps", ApsSection.LIFE.labelKey, CANTEEN),
            new NavTarget("edyra.aps.nav.canteen-reservations", CANTEEN + "/reservations",
                    VaadinIcon.CALENDAR_CLOCK, "edyra-aps", ApsSection.LIFE.labelKey, CANTEEN),
            new NavTarget("edyra.aps.nav.canteen-billing", CANTEEN + "/billing",
                    VaadinIcon.MONEY, "edyra-aps", ApsSection.LIFE.labelKey, CANTEEN),

            // ─── Vie scolaire — autres (items plats) ────────────────────
            new NavTarget("edyra.aps.nav.attendance", "edyra-aps/attendance",
                    VaadinIcon.CLIPBOARD_CHECK, "edyra-aps", ApsSection.LIFE.labelKey, null),
            new NavTarget("edyra.aps.nav.wellbeing-follow-ups", "edyra-aps/wellbeing-follow-ups",
                    VaadinIcon.HEART, "edyra-aps", ApsSection.LIFE.labelKey, null),
            new NavTarget("edyra.aps.nav.discipline", "edyra-aps/discipline",
                    VaadinIcon.GAVEL, "edyra-aps", ApsSection.LIFE.labelKey, null),
            new NavTarget("edyra.aps.nav.health", "edyra-aps/health",
                    VaadinIcon.HEART, "edyra-aps", ApsSection.LIFE.labelKey, null),
            new NavTarget("edyra.aps.nav.trips", "edyra-aps/trips",
                    VaadinIcon.MAP_MARKER, "edyra-aps", ApsSection.LIFE.labelKey, null),
            new NavTarget("edyra.aps.nav.class-councils", "edyra-aps/class-councils",
                    VaadinIcon.USERS, "edyra-aps", ApsSection.LIFE.labelKey, null),

            // ═══════════════════════════════════════════════════════════
            // APSAGE STRATÉGIQUE
            // ═══════════════════════════════════════════════════════════
            new NavTarget("edyra.aps.nav.administration", "edyra-aps/administration",
                    VaadinIcon.COG, "edyra-aps", ApsSection.STRATEGY.labelKey, null),
            new NavTarget("edyra.aps.nav.resources", "edyra-aps/resources",
                    VaadinIcon.CUBE, "edyra-aps", ApsSection.STRATEGY.labelKey, null),
            new NavTarget("edyra.aps.nav.budget", "edyra-aps/budget",
                    VaadinIcon.MONEY, "edyra-aps", ApsSection.STRATEGY.labelKey, null),
            new NavTarget("edyra.aps.nav.staff", "edyra-aps/staff",
                    VaadinIcon.USERS, "edyra-aps", ApsSection.STRATEGY.labelKey, null),
            new NavTarget("edyra.aps.nav.compliance", "edyra-aps/compliance",
                    VaadinIcon.SHIELD, "edyra-aps", ApsSection.STRATEGY.labelKey, null),

            // ═══════════════════════════════════════════════════════════
            // ANALYSE & DÉCISION
            // ═══════════════════════════════════════════════════════════
            new NavTarget("edyra.aps.nav.reports", "edyra-aps/reports",
                    VaadinIcon.FILE_TREE, "edyra-aps", ApsSection.ANALYSIS.labelKey, null),
            new NavTarget("edyra.aps.nav.admissions", ADMISSIONS,
                    VaadinIcon.USER_CHECK, "edyra-aps", ApsSection.ANALYSIS.labelKey, null),
            new NavTarget("edyra.aps.nav.admissions-groups", ADMISSIONS + "/groups",
                    VaadinIcon.GROUP, "edyra-aps", ApsSection.ANALYSIS.labelKey, ADMISSIONS),
            new NavTarget("edyra.aps.nav.performance", "edyra-aps/performance",
                    VaadinIcon.CHART_LINE, "edyra-aps", ApsSection.ANALYSIS.labelKey, null),
            new NavTarget("edyra.aps.nav.projects", "edyra-aps/projects",
                    VaadinIcon.ROCKET, "edyra-aps", ApsSection.ANALYSIS.labelKey, null),
            new NavTarget("edyra.aps.nav.kpi", "edyra-aps/kpi",
                    VaadinIcon.CALC, "edyra-aps", ApsSection.ANALYSIS.labelKey, null),

            // ═══════════════════════════════════════════════════════════
            // COMMUNICATION
            // ═══════════════════════════════════════════════════════════
            new NavTarget("edyra.aps.nav.recipient-groups", "edyra-aps/recipient-groups",
                    VaadinIcon.USERS, "edyra-aps", ApsSection.COMMUNICATION.labelKey, null),
            new NavTarget("edyra.aps.nav.messages", "edyra-aps/messages",
                    VaadinIcon.MEGAPHONE, "edyra-aps", ApsSection.COMMUNICATION.labelKey, null),
            new NavTarget("edyra.aps.nav.surveys", "edyra-aps/surveys",
                    VaadinIcon.CLIPBOARD_CHECK, "edyra-aps", ApsSection.COMMUNICATION.labelKey, null),

            // ═══════════════════════════════════════════════════════════
            // PARAMÈTRES
            // ═══════════════════════════════════════════════════════════
            new NavTarget("edyra.aps.nav.settings", "edyra-aps/settings",
                    VaadinIcon.SLIDERS, "edyra-aps", ApsSection.SETTINGS.labelKey, null),
            new NavTarget("edyra.aps.nav.profile", "edyra-aps/profile",
                    VaadinIcon.USER, "edyra-aps", ApsSection.SETTINGS.labelKey, null)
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