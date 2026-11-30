package eu.isygoit.ui.edyra.sispatchfield.nav;

import com.vaadin.flow.component.icon.VaadinIcon;
import eu.isygoit.ui.common.component.INavRegistry;

import java.util.List;

public final class EdyraDispatchFieldNavRegistry implements INavRegistry {

    private static final String TRANSPORT = "edyra-sispatchfield/transport";
    private static final String CANTEEN = "edyra-sispatchfield/canteen";
    private static final String ADMISSIONS = "edyra-sispatchfield/admissions";

    public static final List<NavTarget> ALL = List.of(
            // ═══════════════════════════════════════════════════════════
            // APERÇU (sectionKey = null → bloc non-collapsible)
            // ═══════════════════════════════════════════════════════════
            new NavTarget("edyra.sispatchfield.nav.dashboard", "edyra-sispatchfield/dashboard", VaadinIcon.HOME, "edyra-sispatchfield"),
            new NavTarget("edyra.sispatchfield.nav.calendar", "edyra-sispatchfield/calendar", VaadinIcon.CALENDAR, "edyra-sispatchfield"),

            // ═══════════════════════════════════════════════════════════
            // ORGANISATION SCOLAIRE
            // ═══════════════════════════════════════════════════════════
            new NavTarget("edyra.sispatchfield.nav.students", "edyra-sispatchfield/students", VaadinIcon.USER, "edyra-sispatchfield",
                    DispatchFieldSection.ACADEMIC.labelKey, null),
            new NavTarget("edyra.sispatchfield.nav.parents", "edyra-sispatchfield/parents", VaadinIcon.USER_HEART, "edyra-sispatchfield",
                    DispatchFieldSection.ACADEMIC.labelKey, null),
            new NavTarget("edyra.sispatchfield.nav.classes", "edyra-sispatchfield/school-classes", VaadinIcon.BOOK, "edyra-sispatchfield",
                    DispatchFieldSection.ACADEMIC.labelKey, null),
            new NavTarget("edyra.sispatchfield.nav.teachers", "edyra-sispatchfield/teachers", VaadinIcon.USER_STAR, "edyra-sispatchfield",
                    DispatchFieldSection.ACADEMIC.labelKey, null),
            new NavTarget("edyra.sispatchfield.nav.subjects", "edyra-sispatchfield/subjects", VaadinIcon.ABACUS, "edyra-sispatchfield",
                    DispatchFieldSection.ACADEMIC.labelKey, null),
            new NavTarget("edyra.sispatchfield.nav.timetables", "edyra-sispatchfield/timetables", VaadinIcon.CLOCK, "edyra-sispatchfield",
                    DispatchFieldSection.ACADEMIC.labelKey, null),
            new NavTarget("edyra.sispatchfield.nav.rooms", "edyra-sispatchfield/rooms", VaadinIcon.BUILDING, "edyra-sispatchfield",
                    DispatchFieldSection.ACADEMIC.labelKey, null),
            new NavTarget("edyra.sispatchfield.nav.school-sites", "edyra-sispatchfield/school-sites",
                    VaadinIcon.MAP_MARKER, "edyra-sispatchfield", DispatchFieldSection.ACADEMIC.labelKey, null),
            new NavTarget("edyra.sispatchfield.nav.room-utilization", "edyra-sispatchfield/room-utilization",
                    VaadinIcon.CHART_LINE, "edyra-sispatchfield", DispatchFieldSection.ACADEMIC.labelKey, null),
            new NavTarget("edyra.sispatchfield.nav.enrollments", "edyra-sispatchfield/enrollments", VaadinIcon.GROUP, "edyra-sispatchfield",
                    DispatchFieldSection.ACADEMIC.labelKey, null),
            new NavTarget("edyra.sispatchfield.nav.enrollment-capacity", "edyra-sispatchfield/enrollment-capacity",
                    VaadinIcon.PIE_CHART, "edyra-sispatchfield", DispatchFieldSection.ACADEMIC.labelKey, null),

            // ═══════════════════════════════════════════════════════════
            // VIE SCOLAIRE — Transport (parent + 2 sous-items)
            // ═══════════════════════════════════════════════════════════
            new NavTarget("edyra.sispatchfield.nav.transport", TRANSPORT, VaadinIcon.BUS, "edyra-sispatchfield",
                    DispatchFieldSection.LIFE.labelKey, null),
            new NavTarget("edyra.sispatchfield.nav.transport-address-map", TRANSPORT + "/address-map",
                    VaadinIcon.MAP_MARKER, "edyra-sispatchfield", DispatchFieldSection.LIFE.labelKey, TRANSPORT),
            new NavTarget("edyra.sispatchfield.nav.transport-simulation", TRANSPORT + "/simulation",
                    VaadinIcon.PLAY, "edyra-sispatchfield", DispatchFieldSection.LIFE.labelKey, TRANSPORT),
            new NavTarget("edyra.sispatchfield.nav.transport-safety", TRANSPORT + "/safety",
                    VaadinIcon.SHIELD, "edyra-sispatchfield", DispatchFieldSection.LIFE.labelKey, TRANSPORT),

            // ─── Vie scolaire — Cantine (parent + 3 sous-items) ─────────
            new NavTarget("edyra.sispatchfield.nav.canteen", CANTEEN, VaadinIcon.CUTLERY, "edyra-sispatchfield",
                    DispatchFieldSection.LIFE.labelKey, null),
            new NavTarget("edyra.sispatchfield.nav.canteen-menus", CANTEEN + "/menus",
                    VaadinIcon.MENU, "edyra-sispatchfield", DispatchFieldSection.LIFE.labelKey, CANTEEN),
            new NavTarget("edyra.sispatchfield.nav.canteen-reservations", CANTEEN + "/reservations",
                    VaadinIcon.CALENDAR_CLOCK, "edyra-sispatchfield", DispatchFieldSection.LIFE.labelKey, CANTEEN),
            new NavTarget("edyra.sispatchfield.nav.canteen-billing", CANTEEN + "/billing",
                    VaadinIcon.MONEY, "edyra-sispatchfield", DispatchFieldSection.LIFE.labelKey, CANTEEN),

            // ─── Vie scolaire — autres (items plats) ────────────────────
            new NavTarget("edyra.sispatchfield.nav.attendance", "edyra-sispatchfield/attendance",
                    VaadinIcon.CLIPBOARD_CHECK, "edyra-sispatchfield", DispatchFieldSection.LIFE.labelKey, null),
            new NavTarget("edyra.sispatchfield.nav.wellbeing-follow-ups", "edyra-sispatchfield/wellbeing-follow-ups",
                    VaadinIcon.HEART, "edyra-sispatchfield", DispatchFieldSection.LIFE.labelKey, null),
            new NavTarget("edyra.sispatchfield.nav.discipline", "edyra-sispatchfield/discipline",
                    VaadinIcon.GAVEL, "edyra-sispatchfield", DispatchFieldSection.LIFE.labelKey, null),
            new NavTarget("edyra.sispatchfield.nav.health", "edyra-sispatchfield/health",
                    VaadinIcon.HEART, "edyra-sispatchfield", DispatchFieldSection.LIFE.labelKey, null),
            new NavTarget("edyra.sispatchfield.nav.trips", "edyra-sispatchfield/trips",
                    VaadinIcon.MAP_MARKER, "edyra-sispatchfield", DispatchFieldSection.LIFE.labelKey, null),
            new NavTarget("edyra.sispatchfield.nav.class-councils", "edyra-sispatchfield/class-councils",
                    VaadinIcon.USERS, "edyra-sispatchfield", DispatchFieldSection.LIFE.labelKey, null),

            // ═══════════════════════════════════════════════════════════
            // DISPATCH-FIELDAGE STRATÉGIQUE
            // ═══════════════════════════════════════════════════════════
            new NavTarget("edyra.sispatchfield.nav.administration", "edyra-sispatchfield/administration",
                    VaadinIcon.COG, "edyra-sispatchfield", DispatchFieldSection.STRATEGY.labelKey, null),
            new NavTarget("edyra.sispatchfield.nav.resources", "edyra-sispatchfield/resources",
                    VaadinIcon.CUBE, "edyra-sispatchfield", DispatchFieldSection.STRATEGY.labelKey, null),
            new NavTarget("edyra.sispatchfield.nav.budget", "edyra-sispatchfield/budget",
                    VaadinIcon.MONEY, "edyra-sispatchfield", DispatchFieldSection.STRATEGY.labelKey, null),
            new NavTarget("edyra.sispatchfield.nav.staff", "edyra-sispatchfield/staff",
                    VaadinIcon.USERS, "edyra-sispatchfield", DispatchFieldSection.STRATEGY.labelKey, null),
            new NavTarget("edyra.sispatchfield.nav.compliance", "edyra-sispatchfield/compliance",
                    VaadinIcon.SHIELD, "edyra-sispatchfield", DispatchFieldSection.STRATEGY.labelKey, null),

            // ═══════════════════════════════════════════════════════════
            // ANALYSE & DÉCISION
            // ═══════════════════════════════════════════════════════════
            new NavTarget("edyra.sispatchfield.nav.reports", "edyra-sispatchfield/reports",
                    VaadinIcon.FILE_TREE, "edyra-sispatchfield", DispatchFieldSection.ANALYSIS.labelKey, null),
            new NavTarget("edyra.sispatchfield.nav.admissions", ADMISSIONS,
                    VaadinIcon.USER_CHECK, "edyra-sispatchfield", DispatchFieldSection.ANALYSIS.labelKey, null),
            new NavTarget("edyra.sispatchfield.nav.admissions-groups", ADMISSIONS + "/groups",
                    VaadinIcon.GROUP, "edyra-sispatchfield", DispatchFieldSection.ANALYSIS.labelKey, ADMISSIONS),
            new NavTarget("edyra.sispatchfield.nav.performance", "edyra-sispatchfield/performance",
                    VaadinIcon.CHART_LINE, "edyra-sispatchfield", DispatchFieldSection.ANALYSIS.labelKey, null),
            new NavTarget("edyra.sispatchfield.nav.projects", "edyra-sispatchfield/projects",
                    VaadinIcon.ROCKET, "edyra-sispatchfield", DispatchFieldSection.ANALYSIS.labelKey, null),
            new NavTarget("edyra.sispatchfield.nav.kpi", "edyra-sispatchfield/kpi",
                    VaadinIcon.CALC, "edyra-sispatchfield", DispatchFieldSection.ANALYSIS.labelKey, null),

            // ═══════════════════════════════════════════════════════════
            // COMMUNICATION
            // ═══════════════════════════════════════════════════════════
            new NavTarget("edyra.sispatchfield.nav.recipient-groups", "edyra-sispatchfield/recipient-groups",
                    VaadinIcon.USERS, "edyra-sispatchfield", DispatchFieldSection.COMMUNICATION.labelKey, null),
            new NavTarget("edyra.sispatchfield.nav.messages", "edyra-sispatchfield/messages",
                    VaadinIcon.MEGAPHONE, "edyra-sispatchfield", DispatchFieldSection.COMMUNICATION.labelKey, null),
            new NavTarget("edyra.sispatchfield.nav.surveys", "edyra-sispatchfield/surveys",
                    VaadinIcon.CLIPBOARD_CHECK, "edyra-sispatchfield", DispatchFieldSection.COMMUNICATION.labelKey, null),

            // ═══════════════════════════════════════════════════════════
            // PARAMÈTRES
            // ═══════════════════════════════════════════════════════════
            new NavTarget("edyra.sispatchfield.nav.settings", "edyra-sispatchfield/settings",
                    VaadinIcon.SLIDERS, "edyra-sispatchfield", DispatchFieldSection.SETTINGS.labelKey, null),
            new NavTarget("edyra.sispatchfield.nav.profile", "edyra-sispatchfield/profile",
                    VaadinIcon.USER, "edyra-sispatchfield", DispatchFieldSection.SETTINGS.labelKey, null)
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