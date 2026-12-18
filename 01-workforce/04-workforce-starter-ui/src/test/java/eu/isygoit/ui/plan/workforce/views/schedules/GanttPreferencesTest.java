package eu.isygoit.ui.plan.workforce.views.schedules;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class GanttPreferencesTest {

    @Test
    void roundTripsEveryPreference() {
        var preferences = new GanttPreferences(ScheduleGanttModel.GroupBy.TEAM,
                ScheduleGanttChart.ColorBy.ORIGIN, ScheduleGanttChart.Density.COMPACT, 6, 22, true);

        assertEquals(preferences, GanttPreferences.decode(preferences.encode()));
    }

    @Test
    void unknownOrMalformedContentFallsBackToNoPreference() {
        var decoded = GanttPreferences.decode("groupBy=BOGUS;fromHour=abc;;=;colorBy");

        assertNull(decoded.groupBy());
        assertNull(decoded.fromHour());
        assertNull(decoded.colorBy());
        assertNull(GanttPreferences.decode(null).density());
    }

    @Test
    void invalidHourRangeIsDiscarded() {
        var decoded = GanttPreferences.decode("fromHour=20;toHour=8");

        assertNull(decoded.fromHour());
        assertNull(decoded.toHour());
        assertEquals(0, GanttPreferences.decode("fromHour=-3;toHour=10").fromHour());
    }
}
