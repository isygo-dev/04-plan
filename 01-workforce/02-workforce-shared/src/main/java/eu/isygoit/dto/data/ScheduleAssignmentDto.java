package eu.isygoit.dto.data;

import eu.isygoit.enums.ScheduleAssignmentOrigin;

import java.time.Instant;
import java.time.LocalDate;

public record ScheduleAssignmentDto(Long id, Long employeeId, String employeeCode, String firstName, String lastName,
                                    Long positionId, String positionName, Long shiftTemplateId, String shiftName,
                                    LocalDate workDate, Instant startAt, Instant endAt, int paidMinutes, boolean locked,
                                    ScheduleAssignmentOrigin origin) {
}
