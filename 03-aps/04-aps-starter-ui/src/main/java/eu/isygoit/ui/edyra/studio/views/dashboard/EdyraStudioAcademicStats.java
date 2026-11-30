package eu.isygoit.ui.edyra.aps.views.dashboard;

import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import eu.isygoit.dto.data.AcademicStatsDto;
import eu.isygoit.ui.common.component.AbstractStatSection;
import eu.isygoit.ui.common.component.StatCard;

/**
 * Academic management statistics section.
 * Displays: total subjects, timetables, rooms, enrollments.
 */
public class EdyraApsAcademicStats extends AbstractStatSection {

    private StatCard totalSubjectsCard;
    private StatCard timetablesCard;
    private StatCard roomsCard;
    private StatCard enrollmentsCard;

    public EdyraApsAcademicStats() {
        super("edyra.aps.stats.section.academic");
        EdyraApsDashboardStyles.applySectionHeader(this, VaadinIcon.ACADEMY_CAP);
        HorizontalLayout kpis = (HorizontalLayout) getComponentAt(1);
        kpis.addClassName("dashboard-kpis");
        kpis.setWidthFull();

        totalSubjectsCard = addCard(VaadinIcon.BOOK, StatCard.Variant.PRIMARY,
                "edyra.aps.stats.total.subjects", null);
        timetablesCard = addCard(VaadinIcon.CALENDAR_CLOCK, StatCard.Variant.SUCCESS,
                "edyra.aps.stats.timetables", null);
        roomsCard = addCard(VaadinIcon.BUILDING, StatCard.Variant.WARNING,
                "edyra.aps.stats.rooms", null);
        enrollmentsCard = addCard(VaadinIcon.GROUP, StatCard.Variant.PRIMARY,
                "edyra.aps.stats.enrollments", null);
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