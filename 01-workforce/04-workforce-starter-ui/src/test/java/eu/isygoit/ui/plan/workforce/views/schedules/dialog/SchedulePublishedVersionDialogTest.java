package eu.isygoit.ui.plan.workforce.views.schedules.dialog;

import eu.isygoit.dto.data.ScheduleAssignmentDto;
import eu.isygoit.dto.data.ScheduleDto;
import eu.isygoit.dto.data.SchedulePublicationDto;
import eu.isygoit.enums.ScheduleStatus;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SchedulePublishedVersionDialogTest {

    private ScheduleAssignmentDto assignment(long id, String employee) {
        return new ScheduleAssignmentDto(id, id, "E" + id, employee, "Last", null, null, 50L, "Day", 60L, "M1",
                "Press", 80L, "T1", "Team", LocalDate.of(2026, 12, 21), Instant.parse("2026-12-21T06:00:00Z"),
                Instant.parse("2026-12-21T14:00:00Z"), 450, false, null);
    }

    private ScheduleDto current() {
        // The schedule was reopened and changed: it now holds a different assignment than the published version.
        return new ScheduleDto(3L, "FAC-WEEK-20261221", 10L, "Plant", 7L, "Rules", LocalDate.of(2026, 12, 21),
                LocalDate.of(2026, 12, 27), ScheduleStatus.GENERATED, "cp_sat", 60, 0L, 105L, "SUCCEEDED",
                List.of(), List.of(assignment(2, "Current")), List.of(5L), true, "Europe/Paris");
    }

    private SchedulePublicationDto version() {
        return new SchedulePublicationDto(9L, 1, "first", Instant.parse("2026-12-18T09:00:00Z"), 2, 1, 1, 0, 0,
                List.of(assignment(1, "Published")));
    }

    @Test
    void theReadOnlyScheduleShowsTheAssignmentsOfThePublishedVersionNotTheCurrentOnes() {
        ScheduleDto view = SchedulePublishedVersionDialog.readOnlySchedule(current(), version());

        assertEquals(1, view.assignments().size());
        assertEquals("Published", view.assignments().get(0).firstName());
    }

    @Test
    void theReadOnlyScheduleKeepsTheIdentityAndTheTimeZoneOfTheSchedule() {
        ScheduleDto view = SchedulePublishedVersionDialog.readOnlySchedule(current(), version());

        assertEquals("FAC-WEEK-20261221", view.code());
        assertEquals("Europe/Paris", view.siteTimezone());
        assertEquals(LocalDate.of(2026, 12, 21), view.startDate());
        assertEquals(ScheduleStatus.PUBLISHED, view.status());
    }

    @Test
    void theReadOnlyScheduleCarriesNoFindingsAndNoScenarios() {
        ScheduleDto view = SchedulePublishedVersionDialog.readOnlySchedule(current(), version());

        assertTrue(view.findings().isEmpty());
        assertTrue(view.scenarioJobIds().isEmpty());
    }
}
