package eu.isygoit.ui.edyra.maintenancesupply.views.dashboard;

import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import eu.isygoit.dto.data.AcademicStatsDto;
import eu.isygoit.ui.common.component.AbstractStatSection;
import eu.isygoit.ui.common.component.StatCard;

/**
 * Academic management statistics section.
 * Displays: total subjects, timetables, rooms, enrollments.
 */
public class EdyraMaintenanceSupplyAcademicStats extends AbstractStatSection {

    private StatCard totalSubjectsCard;
    private StatCard timetablesCard;
    private StatCard roomsCard;
    private StatCard enrollmentsCard;

    public EdyraMaintenanceSupplyAcademicStats() {
        super("edyra.maintenancesupply.stats.section.academic");
        EdyraMaintenanceSupplyDashboardStyles.applySectionHeader(this, VaadinIcon.ACADEMY_CAP);
        HorizontalLayout kpis = (HorizontalLayout) getComponentAt(1);
        kpis.addClassName("dashboard-kpis");
        kpis.setWidthFull();

        totalSubjectsCard = addCard(VaadinIcon.BOOK, StatCard.Variant.PRIMARY,
                "edyra.maintenancesupply.stats.total.subjects", null);
        timetablesCard = addCard(VaadinIcon.CALENDAR_CLOCK, StatCard.Variant.SUCCESS,
                "edyra.maintenancesupply.stats.timetables", null);
        roomsCard = addCard(VaadinIcon.BUILDING, StatCard.Variant.WARNING,
                "edyra.maintenancesupply.stats.rooms", null);
        enrollmentsCard = addCard(VaadinIcon.GROUP, StatCard.Variant.PRIMARY,
                "edyra.maintenancesupply.stats.enrollments", null);
    }

    @Override
    public void loadStatistics() {
        // Now loaded via parent panel
    }

    public void loadStatistics(AcademicStatsDto stats) {
        setCardValue(totalSubjectsCard, formatCount(stats.getTotalSubjects()));
        setCardValue(timetablesCard, formatCount(stats.getActiveTimetables()));
        setCardValue(roomsCard, formatCount(stats.getTotalRooms()));
        setCardValue(enrollmentsCard, formatCount(stats.getActiveEnrollments()));
    }

    private String formatCount(long value) {
        return eu.isygoit.ui.common.component.NumberStyle.integerFormat().format(value);
    }
}