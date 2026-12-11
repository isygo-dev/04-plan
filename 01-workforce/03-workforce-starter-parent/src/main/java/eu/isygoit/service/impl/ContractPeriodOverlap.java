package eu.isygoit.service.impl;

import java.time.LocalDate;

final class ContractPeriodOverlap {

    private ContractPeriodOverlap() {
    }

    static boolean overlaps(LocalDate leftStart, LocalDate leftEnd, LocalDate rightStart, LocalDate rightEnd) {
        LocalDate leftEffectiveEnd = leftEnd == null ? LocalDate.MAX : leftEnd;
        LocalDate rightEffectiveEnd = rightEnd == null ? LocalDate.MAX : rightEnd;
        return !leftStart.isAfter(rightEffectiveEnd) && !leftEffectiveEnd.isBefore(rightStart);
    }
}
