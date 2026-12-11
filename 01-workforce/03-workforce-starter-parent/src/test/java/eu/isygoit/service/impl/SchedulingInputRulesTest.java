package eu.isygoit.service.impl;

import eu.isygoit.model.CoverageCountPolicy;
import eu.isygoit.model.ShiftDurationCalculator;
import org.junit.jupiter.api.Test;

import java.time.LocalTime;

import static org.junit.jupiter.api.Assertions.*;

class SchedulingInputRulesTest {
    @Test
    void calculatesOvernightNetDurationAfterPause() {
        assertEquals(7 * 60 + 30, ShiftDurationCalculator.netMinutes(
                LocalTime.of(22, 0), LocalTime.of(6, 0), 30));
    }

    @Test
    void rejectsPauseThatConsumesEntireShift() {
        assertThrows(IllegalArgumentException.class, () -> ShiftDurationCalculator.netMinutes(
                LocalTime.of(22, 0), LocalTime.of(6, 0), 8 * 60));
    }

    @Test
    void validatesCoverageMinimumTargetAndMaximumOrdering() {
        assertDoesNotThrow(() -> CoverageCountPolicy.validate(1, 3, 5));
        assertThrows(IllegalArgumentException.class, () -> CoverageCountPolicy.validate(3, 2, 5));
        assertThrows(IllegalArgumentException.class, () -> CoverageCountPolicy.validate(1, 5, 4));
        assertThrows(IllegalArgumentException.class, () -> CoverageCountPolicy.validate(-1, 1, 2));
    }
}
