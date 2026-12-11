package eu.isygoit.service.impl;

import eu.isygoit.enums.LeaveRequestStatus;
import eu.isygoit.exception.BadRequestException;
import eu.isygoit.model.Employee;
import eu.isygoit.model.EmployeePreference;
import eu.isygoit.model.EmployeeAvailability;
import eu.isygoit.model.EmployeeAvailabilityBlock;
import eu.isygoit.model.LeaveRequest;
import eu.isygoit.enums.AvailabilityKind;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AvailabilityAndLeaveRulesTest {
    @Test
    void acceptsInclusiveSameDayRangeAndRejectsReversedDateRange() {
        assertDoesNotThrow(() -> AvailabilityDateRules.validateRange(
                LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 10), "Leave"));
        assertThrows(BadRequestException.class, () -> AvailabilityDateRules.validateRange(
                LocalDate.of(2026, 12, 11), LocalDate.of(2026, 12, 10), "Leave"));
    }

    @Test
    void requiresDateTimeBlockEndToBeAfterStart() {
        LocalDateTime start = LocalDateTime.of(2026, 12, 10, 9, 0);
        assertDoesNotThrow(() -> AvailabilityDateRules.validateRange(start, start.plusHours(1), "Availability block"));
        assertThrows(BadRequestException.class, () -> AvailabilityDateRules.validateRange(start, start, "Availability block"));
    }

    @Test
    void enforcesPreferenceWeightCapPerEmployeeAndExcludesUpdatedRecord() {
        Employee employee = Employee.builder().id(1L).build();
        EmployeePreference existing = EmployeePreference.builder().id(10L).employee(employee).active(true).weight(80).build();
        assertDoesNotThrow(() -> PreferenceWeightPolicy.validate(20, true, 1L, null, List.of(existing)));
        assertThrows(BadRequestException.class, () -> PreferenceWeightPolicy.validate(21, true, 1L, null, List.of(existing)));
        assertDoesNotThrow(() -> PreferenceWeightPolicy.validate(80, true, 1L, 10L, List.of(existing)));
        assertDoesNotThrow(() -> PreferenceWeightPolicy.validate(100, false, 1L, null, List.of(existing)));
    }

    @Test
    void onlyRequestedLeaveCanTransitionToTerminalStates() {
        for (LeaveRequestStatus target : List.of(LeaveRequestStatus.APPROVED, LeaveRequestStatus.REJECTED, LeaveRequestStatus.CANCELLED)) {
            assertDoesNotThrow(() -> LeaveRequestTransitionPolicy.validate(LeaveRequestStatus.REQUESTED, target));
        }
        assertThrows(BadRequestException.class, () -> LeaveRequestTransitionPolicy.validate(
                LeaveRequestStatus.APPROVED, LeaveRequestStatus.CANCELLED));
        assertThrows(BadRequestException.class, () -> LeaveRequestTransitionPolicy.validate(
                LeaveRequestStatus.REQUESTED, LeaveRequestStatus.REQUESTED));
    }

    @Test
    void distinguishesHardUnavailabilityAndPreferredAvailability() {
        EmployeeAvailability hard = EmployeeAvailability.builder().kind(AvailabilityKind.UNAVAILABLE).mandatory(true).build();
        EmployeeAvailability preferred = EmployeeAvailability.builder().kind(AvailabilityKind.AVAILABLE).mandatory(false).build();
        EmployeeAvailabilityBlock hardBlock = EmployeeAvailabilityBlock.builder().kind(AvailabilityKind.UNAVAILABLE).mandatory(true).build();
        assertTrue(hard.isHardConstraint());
        assertTrue(preferred.isPreferredAvailability());
        assertTrue(hardBlock.isHardConstraint());
    }

    @Test
    void approvedLeaveBlocksPlanningOnInclusiveDatesOnly() {
        LocalDate start = LocalDate.of(2026, 12, 10);
        LeaveRequest approved = LeaveRequest.builder().status(LeaveRequestStatus.APPROVED)
                .startDate(start).endDate(start.plusDays(2)).build();
        assertTrue(approved.blocksPlanning(start));
        assertTrue(approved.blocksPlanning(start.plusDays(2)));
        assertFalse(approved.blocksPlanning(start.minusDays(1)));
        assertFalse(LeaveRequest.builder().status(LeaveRequestStatus.REQUESTED)
                .startDate(start).endDate(start.plusDays(1)).build().blocksPlanning(start));
    }
}
