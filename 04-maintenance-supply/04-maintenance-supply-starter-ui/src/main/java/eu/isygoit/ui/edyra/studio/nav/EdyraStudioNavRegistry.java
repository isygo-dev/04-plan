package eu.isygoit.ui.edyra.maintenancesupply.nav;

import com.vaadin.flow.component.icon.VaadinIcon;
import eu.isygoit.ui.common.component.INavRegistry;

import java.util.List;

public final class EdyraMaintenanceSupplyNavRegistry implements INavRegistry {

    private static final String TRANSPORT = "edyra-maintenancesupply/transport";
    private static final String CANTEEN = "edyra-maintenancesupply/canteen";
    private static final String ADMISSIONS = "edyra-maintenancesupply/admissions";

    public static final List<NavTarget> ALL = List.of(
            // ═══════════════════════════════════════════════════════════
            // APERÇU (sectionKey = null → bloc non-collapsible)
            // ═══════════════════════════════════════════════════════════
            new NavTarget("edyra.maintenancesupply.nav.dashboard", "edyra-maintenancesupply/dashboard", VaadinIcon.HOME, "edyra-maintenancesupply"),
            new NavTarget("edyra.maintenancesupply.nav.calendar", "edyra-maintenancesupply/calendar", VaadinIcon.CALENDAR, "edyra-maintenancesupply"),

            // ═══════════════════════════════════════════════════════════
            // ORGANISATION SCOLAIRE
            // ═══════════════════════════════════════════════════════════
            new NavTarget("edyra.maintenancesupply.nav.students", "edyra-maintenancesupply/students", VaadinIcon.USER, "edyra-maintenancesupply",
                    MaintenanceSupplySection.ACADEMIC.labelKey, null),
            new NavTarget("edyra.maintenancesupply.nav.parents", "edyra-maintenancesupply/parents", VaadinIcon.USER_HEART, "edyra-maintenancesupply",
                    MaintenanceSupplySection.ACADEMIC.labelKey, null),
            new NavTarget("edyra.maintenancesupply.nav.classes", "edyra-maintenancesupply/school-classes", VaadinIcon.BOOK, "edyra-maintenancesupply",
                    MaintenanceSupplySection.ACADEMIC.labelKey, null),
            new NavTarget("edyra.maintenancesupply.nav.teachers", "edyra-maintenancesupply/teachers", VaadinIcon.USER_STAR, "edyra-maintenancesupply",
                    MaintenanceSupplySection.ACADEMIC.labelKey, null),
            new NavTarget("edyra.maintenancesupply.nav.subjects", "edyra-maintenancesupply/subjects", VaadinIcon.ABACUS, "edyra-maintenancesupply",
                    MaintenanceSupplySection.ACADEMIC.labelKey, null),
            new NavTarget("edyra.maintenancesupply.nav.timetables", "edyra-maintenancesupply/timetables", VaadinIcon.CLOCK, "edyra-maintenancesupply",
                    MaintenanceSupplySection.ACADEMIC.labelKey, null),
            new NavTarget("edyra.maintenancesupply.nav.rooms", "edyra-maintenancesupply/rooms", VaadinIcon.BUILDING, "edyra-maintenancesupply",
                    MaintenanceSupplySection.ACADEMIC.labelKey, null),
            new NavTarget("edyra.maintenancesupply.nav.school-sites", "edyra-maintenancesupply/school-sites",
                    VaadinIcon.MAP_MARKER, "edyra-maintenancesupply", MaintenanceSupplySection.ACADEMIC.labelKey, null),
            new NavTarget("edyra.maintenancesupply.nav.room-utilization", "edyra-maintenancesupply/room-utilization",
                    VaadinIcon.CHART_LINE, "edyra-maintenancesupply", MaintenanceSupplySection.ACADEMIC.labelKey, null),
            new NavTarget("edyra.maintenancesupply.nav.enrollments", "edyra-maintenancesupply/enrollments", VaadinIcon.GROUP, "edyra-maintenancesupply",
                    MaintenanceSupplySection.ACADEMIC.labelKey, null),
            new NavTarget("edyra.maintenancesupply.nav.enrollment-capacity", "edyra-maintenancesupply/enrollment-capacity",
                    VaadinIcon.PIE_CHART, "edyra-maintenancesupply", MaintenanceSupplySection.ACADEMIC.labelKey, null),

            // ═══════════════════════════════════════════════════════════
            // VIE SCOLAIRE — Transport (parent + 2 sous-items)
            // ═══════════════════════════════════════════════════════════
            new NavTarget("edyra.maintenancesupply.nav.transport", TRANSPORT, VaadinIcon.BUS, "edyra-maintenancesupply",
                    MaintenanceSupplySection.LIFE.labelKey, null),
            new NavTarget("edyra.maintenancesupply.nav.transport-address-map", TRANSPORT + "/address-map",
                    VaadinIcon.MAP_MARKER, "edyra-maintenancesupply", MaintenanceSupplySection.LIFE.labelKey, TRANSPORT),
            new NavTarget("edyra.maintenancesupply.nav.transport-simulation", TRANSPORT + "/simulation",
                    VaadinIcon.PLAY, "edyra-maintenancesupply", MaintenanceSupplySection.LIFE.labelKey, TRANSPORT),
            new NavTarget("edyra.maintenancesupply.nav.transport-safety", TRANSPORT + "/safety",
                    VaadinIcon.SHIELD, "edyra-maintenancesupply", MaintenanceSupplySection.LIFE.labelKey, TRANSPORT),

            // ─── Vie scolaire — Cantine (parent + 3 sous-items) ─────────
            new NavTarget("edyra.maintenancesupply.nav.canteen", CANTEEN, VaadinIcon.CUTLERY, "edyra-maintenancesupply",
                    MaintenanceSupplySection.LIFE.labelKey, null),
            new NavTarget("edyra.maintenancesupply.nav.canteen-menus", CANTEEN + "/menus",
                    VaadinIcon.MENU, "edyra-maintenancesupply", MaintenanceSupplySection.LIFE.labelKey, CANTEEN),
            new NavTarget("edyra.maintenancesupply.nav.canteen-reservations", CANTEEN + "/reservations",
                    VaadinIcon.CALENDAR_CLOCK, "edyra-maintenancesupply", MaintenanceSupplySection.LIFE.labelKey, CANTEEN),
            new NavTarget("edyra.maintenancesupply.nav.canteen-billing", CANTEEN + "/billing",
                    VaadinIcon.MONEY, "edyra-maintenancesupply", MaintenanceSupplySection.LIFE.labelKey, CANTEEN),

            // ─── Vie scolaire — autres (items plats) ────────────────────
            new NavTarget("edyra.maintenancesupply.nav.attendance", "edyra-maintenancesupply/attendance",
                    VaadinIcon.CLIPBOARD_CHECK, "edyra-maintenancesupply", MaintenanceSupplySection.LIFE.labelKey, null),
            new NavTarget("edyra.maintenancesupply.nav.wellbeing-follow-ups", "edyra-maintenancesupply/wellbeing-follow-ups",
                    VaadinIcon.HEART, "edyra-maintenancesupply", MaintenanceSupplySection.LIFE.labelKey, null),
            new NavTarget("edyra.maintenancesupply.nav.discipline", "edyra-maintenancesupply/discipline",
                    VaadinIcon.GAVEL, "edyra-maintenancesupply", MaintenanceSupplySection.LIFE.labelKey, null),
            new NavTarget("edyra.maintenancesupply.nav.health", "edyra-maintenancesupply/health",
                    VaadinIcon.HEART, "edyra-maintenancesupply", MaintenanceSupplySection.LIFE.labelKey, null),
            new NavTarget("edyra.maintenancesupply.nav.trips", "edyra-maintenancesupply/trips",
                    VaadinIcon.MAP_MARKER, "edyra-maintenancesupply", MaintenanceSupplySection.LIFE.labelKey, null),
            new NavTarget("edyra.maintenancesupply.nav.class-councils", "edyra-maintenancesupply/class-councils",
                    VaadinIcon.USERS, "edyra-maintenancesupply", MaintenanceSupplySection.LIFE.labelKey, null),

            // ═══════════════════════════════════════════════════════════
            // MAINTENANCE-SUPPLYAGE STRATÉGIQUE
            // ═══════════════════════════════════════════════════════════
            new NavTarget("edyra.maintenancesupply.nav.administration", "edyra-maintenancesupply/administration",
                    VaadinIcon.COG, "edyra-maintenancesupply", MaintenanceSupplySection.STRATEGY.labelKey, null),
            new NavTarget("edyra.maintenancesupply.nav.resources", "edyra-maintenancesupply/resources",
                    VaadinIcon.CUBE, "edyra-maintenancesupply", MaintenanceSupplySection.STRATEGY.labelKey, null),
            new NavTarget("edyra.maintenancesupply.nav.budget", "edyra-maintenancesupply/budget",
                    VaadinIcon.MONEY, "edyra-maintenancesupply", MaintenanceSupplySection.STRATEGY.labelKey, null),
            new NavTarget("edyra.maintenancesupply.nav.staff", "edyra-maintenancesupply/staff",
                    VaadinIcon.USERS, "edyra-maintenancesupply", MaintenanceSupplySection.STRATEGY.labelKey, null),
            new NavTarget("edyra.maintenancesupply.nav.compliance", "edyra-maintenancesupply/compliance",
                    VaadinIcon.SHIELD, "edyra-maintenancesupply", MaintenanceSupplySection.STRATEGY.labelKey, null),

            // ═══════════════════════════════════════════════════════════
            // ANALYSE & DÉCISION
            // ═══════════════════════════════════════════════════════════
            new NavTarget("edyra.maintenancesupply.nav.reports", "edyra-maintenancesupply/reports",
                    VaadinIcon.FILE_TREE, "edyra-maintenancesupply", MaintenanceSupplySection.ANALYSIS.labelKey, null),
            new NavTarget("edyra.maintenancesupply.nav.admissions", ADMISSIONS,
                    VaadinIcon.USER_CHECK, "edyra-maintenancesupply", MaintenanceSupplySection.ANALYSIS.labelKey, null),
            new NavTarget("edyra.maintenancesupply.nav.admissions-groups", ADMISSIONS + "/groups",
                    VaadinIcon.GROUP, "edyra-maintenancesupply", MaintenanceSupplySection.ANALYSIS.labelKey, ADMISSIONS),
            new NavTarget("edyra.maintenancesupply.nav.performance", "edyra-maintenancesupply/performance",
                    VaadinIcon.CHART_LINE, "edyra-maintenancesupply", MaintenanceSupplySection.ANALYSIS.labelKey, null),
            new NavTarget("edyra.maintenancesupply.nav.projects", "edyra-maintenancesupply/projects",
                    VaadinIcon.ROCKET, "edyra-maintenancesupply", MaintenanceSupplySection.ANALYSIS.labelKey, null),
            new NavTarget("edyra.maintenancesupply.nav.kpi", "edyra-maintenancesupply/kpi",
                    VaadinIcon.CALC, "edyra-maintenancesupply", MaintenanceSupplySection.ANALYSIS.labelKey, null),

            // ═══════════════════════════════════════════════════════════
            // COMMUNICATION
            // ═══════════════════════════════════════════════════════════
            new NavTarget("edyra.maintenancesupply.nav.recipient-groups", "edyra-maintenancesupply/recipient-groups",
                    VaadinIcon.USERS, "edyra-maintenancesupply", MaintenanceSupplySection.COMMUNICATION.labelKey, null),
            new NavTarget("edyra.maintenancesupply.nav.messages", "edyra-maintenancesupply/messages",
                    VaadinIcon.MEGAPHONE, "edyra-maintenancesupply", MaintenanceSupplySection.COMMUNICATION.labelKey, null),
            new NavTarget("edyra.maintenancesupply.nav.surveys", "edyra-maintenancesupply/surveys",
                    VaadinIcon.CLIPBOARD_CHECK, "edyra-maintenancesupply", MaintenanceSupplySection.COMMUNICATION.labelKey, null),

            // ═══════════════════════════════════════════════════════════
            // PARAMÈTRES
            // ═══════════════════════════════════════════════════════════
            new NavTarget("edyra.maintenancesupply.nav.settings", "edyra-maintenancesupply/settings",
                    VaadinIcon.SLIDERS, "edyra-maintenancesupply", MaintenanceSupplySection.SETTINGS.labelKey, null),
            new NavTarget("edyra.maintenancesupply.nav.profile", "edyra-maintenancesupply/profile",
                    VaadinIcon.USER, "edyra-maintenancesupply", MaintenanceSupplySection.SETTINGS.labelKey, null)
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