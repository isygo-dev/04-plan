package eu.isygoit.service.impl;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class FindingObjectLabelerTest {
    private final FindingObjectLabeler.Catalog catalog = new FindingObjectLabeler.Catalog(
            Map.of(70L, "Press 1 · Morning Shift"), Map.of(5L, "Nurse · Day Shift"),
            Map.of(1L, "Amira Benali (EMP-001)"), Map.of(60L, "Press 1"), Map.of(9L, "CONTRACT-EMP-001"),
            Map.of(300L, "Amira Benali · 2026-09-07 · Day Shift"), Map.of(22L, "SCH22"));

    @Test
    void combinesIdAndNameForKnownObjects() {
        assertEquals("70 – Press 1 · Morning Shift", FindingObjectLabeler.label("MachineShiftRequirement", "70", catalog));
        assertEquals("1 – Amira Benali (EMP-001)", FindingObjectLabeler.label("Employee", "1", catalog));
        assertEquals("22 – SCH22", FindingObjectLabeler.label("Schedule", "22", catalog));
        assertEquals("300 – Amira Benali · 2026-09-07 · Day Shift",
                FindingObjectLabeler.label("ScheduleAssignment", "300", catalog));
    }

    @Test
    void keepsTheDateOfCompositeIdentifiers() {
        assertEquals("70 – Press 1 · Morning Shift (2026-09-07)",
                FindingObjectLabeler.label("MachineShiftRequirement", "70:2026-09-07", catalog));
        assertEquals("5 – Nurse · Day Shift (2026-09-08)",
                FindingObjectLabeler.label("CoverageRequirement", "5:2026-09-08", catalog));
    }

    @Test
    void fallsBackToTheRawIdentifierWhenNothingIsKnown() {
        assertEquals("999", FindingObjectLabeler.label("Employee", "999", catalog));
        assertEquals("abc", FindingObjectLabeler.label("PlanningInput", "abc", catalog));
        assertEquals("7", FindingObjectLabeler.label("Unknown", "7", catalog));
        assertNull(FindingObjectLabeler.label("Employee", null, catalog));
    }
}
