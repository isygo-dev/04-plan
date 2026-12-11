package eu.isygoit.service.impl;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ContractPeriodOverlapTest {

    @Test
    void treatsContractEndDatesAsInclusive() {
        LocalDate firstStart = LocalDate.of(2026, 1, 1);
        LocalDate firstEnd = LocalDate.of(2026, 1, 31);

        assertTrue(ContractPeriodOverlap.overlaps(firstStart, firstEnd,
                LocalDate.of(2026, 1, 31), LocalDate.of(2026, 2, 28)));
        assertFalse(ContractPeriodOverlap.overlaps(firstStart, firstEnd,
                LocalDate.of(2026, 2, 1), LocalDate.of(2026, 2, 28)));
    }

    @Test
    void treatsMissingEndDateAsOpenEnded() {
        assertTrue(ContractPeriodOverlap.overlaps(LocalDate.of(2026, 1, 1), null,
                LocalDate.of(2027, 1, 1), LocalDate.of(2027, 1, 31)));
    }
}
