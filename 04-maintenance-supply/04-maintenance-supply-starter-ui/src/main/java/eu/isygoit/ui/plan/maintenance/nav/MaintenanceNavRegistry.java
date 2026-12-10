package eu.isygoit.ui.plan.maintenance.nav;

import com.vaadin.flow.component.icon.VaadinIcon;
import eu.isygoit.ui.common.component.INavRegistry;

import java.util.List;

public final class MaintenanceNavRegistry implements INavRegistry {

    private static final String TRANSPORT = "maintenance/transport";
    private static final String CANTEEN = "maintenance/canteen";
    private static final String ADMISSIONS = "maintenance/admissions";

    public static final List<NavTarget> ALL = List.of(
            // ═══════════════════════════════════════════════════════════
            // APERÇU (sectionKey = null → bloc non-collapsible)
            // ═══════════════════════════════════════════════════════════
            new NavTarget("plan.maintenance.nav.dashboard", "maintenance/dashboard", VaadinIcon.HOME, "maintenance"),
            new NavTarget("plan.maintenance.nav.calendar", "maintenance/calendar", VaadinIcon.CALENDAR, "maintenance"),

            // ═══════════════════════════════════════════════════════════
            // ORGANISATION SCOLAIRE
            // ═══════════════════════════════════════════════════════════
            new NavTarget("plan.maintenance.nav.students", "maintenance/students", VaadinIcon.USER, "maintenance",
                    MaintenanceSection.ACADEMIC.labelKey, null),
            new NavTarget("plan.maintenance.nav.parents", "maintenance/parents", VaadinIcon.USER_HEART, "maintenance",
                    MaintenanceSection.ACADEMIC.labelKey, null),
            new NavTarget("plan.maintenance.nav.classes", "maintenance/school-classes", VaadinIcon.BOOK, "maintenance",
                    MaintenanceSection.ACADEMIC.labelKey, null),
            new NavTarget("plan.maintenance.nav.teachers", "maintenance/teachers", VaadinIcon.USER_STAR, "maintenance",
                    MaintenanceSection.ACADEMIC.labelKey, null),
            new NavTarget("plan.maintenance.nav.subjects", "maintenance/subjects", VaadinIcon.ABACUS, "maintenance",
                    MaintenanceSection.ACADEMIC.labelKey, null),
            new NavTarget("plan.maintenance.nav.timetables", "maintenance/timetables", VaadinIcon.CLOCK, "maintenance",
                    MaintenanceSection.ACADEMIC.labelKey, null),
            new NavTarget("plan.maintenance.nav.rooms", "maintenance/rooms", VaadinIcon.BUILDING, "maintenance",
                    MaintenanceSection.ACADEMIC.labelKey, null),
            new NavTarget("plan.maintenance.nav.school-sites", "maintenance/school-sites",
                    VaadinIcon.MAP_MARKER, "maintenance", MaintenanceSection.ACADEMIC.labelKey, null),
            new NavTarget("plan.maintenance.nav.room-utilization", "maintenance/room-utilization",
                    VaadinIcon.CHART_LINE, "maintenance", MaintenanceSection.ACADEMIC.labelKey, null),
            new NavTarget("plan.maintenance.nav.enrollments", "maintenance/enrollments", VaadinIcon.GROUP, "maintenance",
                    MaintenanceSection.ACADEMIC.labelKey, null),
            new NavTarget("plan.maintenance.nav.enrollment-capacity", "maintenance/enrollment-capacity",
                    VaadinIcon.PIE_CHART, "maintenance", MaintenanceSection.ACADEMIC.labelKey, null),

            // ═══════════════════════════════════════════════════════════
            // VIE SCOLAIRE — Transport (parent + 2 sous-items)
            // ═══════════════════════════════════════════════════════════
            new NavTarget("plan.maintenance.nav.transport", TRANSPORT, VaadinIcon.BUS, "maintenance",
                    MaintenanceSection.LIFE.labelKey, null),
            new NavTarget("plan.maintenance.nav.transport-address-map", TRANSPORT + "/address-map",
                    VaadinIcon.MAP_MARKER, "maintenance", MaintenanceSection.LIFE.labelKey, TRANSPORT),
            new NavTarget("plan.maintenance.nav.transport-simulation", TRANSPORT + "/simulation",
                    VaadinIcon.PLAY, "maintenance", MaintenanceSection.LIFE.labelKey, TRANSPORT),
            new NavTarget("plan.maintenance.nav.transport-safety", TRANSPORT + "/safety",
                    VaadinIcon.SHIELD, "maintenance", MaintenanceSection.LIFE.labelKey, TRANSPORT),

            // ─── Vie scolaire — Cantine (parent + 3 sous-items) ─────────
            new NavTarget("plan.maintenance.nav.canteen", CANTEEN, VaadinIcon.CUTLERY, "maintenance",
                    MaintenanceSection.LIFE.labelKey, null),
            new NavTarget("plan.maintenance.nav.canteen-menus", CANTEEN + "/menus",
                    VaadinIcon.MENU, "maintenance", MaintenanceSection.LIFE.labelKey, CANTEEN),
            new NavTarget("plan.maintenance.nav.canteen-reservations", CANTEEN + "/reservations",
                    VaadinIcon.CALENDAR_CLOCK, "maintenance", MaintenanceSection.LIFE.labelKey, CANTEEN),
            new NavTarget("plan.maintenance.nav.canteen-billing", CANTEEN + "/billing",
                    VaadinIcon.MONEY, "maintenance", MaintenanceSection.LIFE.labelKey, CANTEEN),

            // ─── Vie scolaire — autres (items plats) ────────────────────
            new NavTarget("plan.maintenance.nav.attendance", "maintenance/attendance",
                    VaadinIcon.CLIPBOARD_CHECK, "maintenance", MaintenanceSection.LIFE.labelKey, null),
            new NavTarget("plan.maintenance.nav.wellbeing-follow-ups", "maintenance/wellbeing-follow-ups",
                    VaadinIcon.HEART, "maintenance", MaintenanceSection.LIFE.labelKey, null),
            new NavTarget("plan.maintenance.nav.discipline", "maintenance/discipline",
                    VaadinIcon.GAVEL, "maintenance", MaintenanceSection.LIFE.labelKey, null),
            new NavTarget("plan.maintenance.nav.health", "maintenance/health",
                    VaadinIcon.HEART, "maintenance", MaintenanceSection.LIFE.labelKey, null),
            new NavTarget("plan.maintenance.nav.trips", "maintenance/trips",
                    VaadinIcon.MAP_MARKER, "maintenance", MaintenanceSection.LIFE.labelKey, null),
            new NavTarget("plan.maintenance.nav.class-councils", "maintenance/class-councils",
                    VaadinIcon.USERS, "maintenance", MaintenanceSection.LIFE.labelKey, null),

            // ═══════════════════════════════════════════════════════════
            // MAINTENANCEAGE STRATÉGIQUE
            // ═══════════════════════════════════════════════════════════
            new NavTarget("plan.maintenance.nav.administration", "maintenance/administration",
                    VaadinIcon.COG, "maintenance", MaintenanceSection.STRATEGY.labelKey, null),
            new NavTarget("plan.maintenance.nav.resources", "maintenance/resources",
                    VaadinIcon.CUBE, "maintenance", MaintenanceSection.STRATEGY.labelKey, null),
            new NavTarget("plan.maintenance.nav.budget", "maintenance/budget",
                    VaadinIcon.MONEY, "maintenance", MaintenanceSection.STRATEGY.labelKey, null),
            new NavTarget("plan.maintenance.nav.staff", "maintenance/staff",
                    VaadinIcon.USERS, "maintenance", MaintenanceSection.STRATEGY.labelKey, null),
            new NavTarget("plan.maintenance.nav.compliance", "maintenance/compliance",
                    VaadinIcon.SHIELD, "maintenance", MaintenanceSection.STRATEGY.labelKey, null),

            // ═══════════════════════════════════════════════════════════
            // ANALYSE & DÉCISION
            // ═══════════════════════════════════════════════════════════
            new NavTarget("plan.maintenance.nav.reports", "maintenance/reports",
                    VaadinIcon.FILE_TREE, "maintenance", MaintenanceSection.ANALYSIS.labelKey, null),
            new NavTarget("plan.maintenance.nav.admissions", ADMISSIONS,
                    VaadinIcon.USER_CHECK, "maintenance", MaintenanceSection.ANALYSIS.labelKey, null),
            new NavTarget("plan.maintenance.nav.admissions-groups", ADMISSIONS + "/groups",
                    VaadinIcon.GROUP, "maintenance", MaintenanceSection.ANALYSIS.labelKey, ADMISSIONS),
            new NavTarget("plan.maintenance.nav.performance", "maintenance/performance",
                    VaadinIcon.CHART_LINE, "maintenance", MaintenanceSection.ANALYSIS.labelKey, null),
            new NavTarget("plan.maintenance.nav.projects", "maintenance/projects",
                    VaadinIcon.ROCKET, "maintenance", MaintenanceSection.ANALYSIS.labelKey, null),
            new NavTarget("plan.maintenance.nav.kpi", "maintenance/kpi",
                    VaadinIcon.CALC, "maintenance", MaintenanceSection.ANALYSIS.labelKey, null),

            // ═══════════════════════════════════════════════════════════
            // COMMUNICATION
            // ═══════════════════════════════════════════════════════════
            new NavTarget("plan.maintenance.nav.recipient-groups", "maintenance/recipient-groups",
                    VaadinIcon.USERS, "maintenance", MaintenanceSection.COMMUNICATION.labelKey, null),
            new NavTarget("plan.maintenance.nav.messages", "maintenance/messages",
                    VaadinIcon.MEGAPHONE, "maintenance", MaintenanceSection.COMMUNICATION.labelKey, null),
            new NavTarget("plan.maintenance.nav.surveys", "maintenance/surveys",
                    VaadinIcon.CLIPBOARD_CHECK, "maintenance", MaintenanceSection.COMMUNICATION.labelKey, null),

            // ═══════════════════════════════════════════════════════════
            // PARAMÈTRES
            // ═══════════════════════════════════════════════════════════
            new NavTarget("plan.maintenance.nav.settings", "maintenance/settings",
                    VaadinIcon.SLIDERS, "maintenance", MaintenanceSection.SETTINGS.labelKey, null),
            new NavTarget("plan.maintenance.nav.profile", "maintenance/profile",
                    VaadinIcon.USER, "maintenance", MaintenanceSection.SETTINGS.labelKey, null)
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