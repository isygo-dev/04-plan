package eu.isygoit.service.impl;

import eu.isygoit.enums.AvailabilityKind;
import eu.isygoit.dto.request.TimeWindow;
import eu.isygoit.model.Employee;
import eu.isygoit.model.EmployeeAvailability;
import eu.isygoit.model.EmployeeAvailabilityBlock;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

final class EmployeeAvailabilityPolicy {

    private EmployeeAvailabilityPolicy() {
    }

    static boolean mandatoryAvailabilityCovers(Employee employee, Instant shiftStart, Instant shiftEnd,
                                                 List<EmployeeAvailability> availabilities,
                                                 List<EmployeeAvailabilityBlock> blocks, ZoneId zone) {
        List<EmployeeAvailability> mandatoryWindows = availabilities.stream()
                .filter(value -> value.getEmployee() != null
                        && Objects.equals(value.getEmployee().getId(), employee.getId()))
                .filter(value -> value.getKind() == AvailabilityKind.AVAILABLE
                        && Boolean.TRUE.equals(value.getMandatory()))
                .toList();
        List<EmployeeAvailabilityBlock> mandatoryBlocks = blocks.stream()
                .filter(value -> value.getEmployee() != null
                        && Objects.equals(value.getEmployee().getId(), employee.getId()))
                .filter(value -> value.getKind() == AvailabilityKind.AVAILABLE
                        && Boolean.TRUE.equals(value.getMandatory()))
                .toList();
        if (mandatoryWindows.isEmpty() && mandatoryBlocks.isEmpty()) {
            return true;
        }

        LocalDate firstDay = shiftStart.atZone(zone).toLocalDate().minusDays(1);
        LocalDate lastDay = shiftEnd.minusNanos(1).atZone(zone).toLocalDate();
        List<TimeWindow> windows = new ArrayList<>();
        for (EmployeeAvailability availability : mandatoryWindows) {
            for (LocalDate day = firstDay; !day.isAfter(lastDay); day = day.plusDays(1)) {
                if (day.getDayOfWeek().getValue() != availability.getDayOfWeek()
                        || (availability.getValidFrom() != null && day.isBefore(availability.getValidFrom()))
                        || (availability.getValidTo() != null && day.isAfter(availability.getValidTo()))) {
                    continue;
                }
                LocalDate endDay = availability.getEndTime().isAfter(availability.getStartTime())
                        ? day : day.plusDays(1);
                Instant start = day.atTime(availability.getStartTime()).atZone(zone).toInstant();
                Instant end = endDay.atTime(availability.getEndTime()).atZone(zone).toInstant();
                if (start.isBefore(shiftEnd) && end.isAfter(shiftStart)) {
                    windows.add(new TimeWindow(start, end));
                }
            }
        }
        for (EmployeeAvailabilityBlock block : mandatoryBlocks) {
            Instant start = block.getStartsAt().atZone(zone).toInstant();
            Instant end = block.getEndsAt().atZone(zone).toInstant();
            if (start.isBefore(shiftEnd) && end.isAfter(shiftStart)) {
                windows.add(new TimeWindow(start, end));
            }
        }
        windows.sort(Comparator.comparing(TimeWindow::start).thenComparing(TimeWindow::end));
        Instant coveredUntil = shiftStart;
        for (TimeWindow window : windows) {
            if (window.start().isAfter(coveredUntil)) {
                return false;
            }
            if (window.end().isAfter(coveredUntil)) {
                coveredUntil = window.end();
            }
            if (!coveredUntil.isBefore(shiftEnd)) {
                return true;
            }
        }
        return false;
    }
}
