package eu.isygoit.service.impl;

import eu.isygoit.exception.BadRequestException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

final class AvailabilityDateRules {
    private AvailabilityDateRules() {}

    static void validateRange(LocalDate start, LocalDate end, String label) {
        if (start == null || end == null || end.isBefore(start)) {
            throw new BadRequestException(label + " end date cannot be before its start date.");
        }
    }

    static void validateRange(LocalDateTime start, LocalDateTime end, String label) {
        if (start == null || end == null || !end.isAfter(start)) {
            throw new BadRequestException(label + " end must be after its start.");
        }
    }

    static void validateRange(LocalTime start, LocalTime end) {
        if (start == null || end == null || !end.isAfter(start)) {
            throw new BadRequestException("Availability end time must be after its start time.");
        }
    }

    static void validatePeriod(LocalDate start, LocalDate end, String label) {
        if (start != null && end != null && end.isBefore(start)) {
            throw new BadRequestException(label + " end date cannot be before its start date.");
        }
    }
}
