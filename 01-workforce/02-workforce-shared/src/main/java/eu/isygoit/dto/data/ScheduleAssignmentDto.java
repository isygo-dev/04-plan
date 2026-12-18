package eu.isygoit.dto.data;

import eu.isygoit.enums.ScheduleAssignmentOrigin;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record ScheduleAssignmentDto(Long id, Long employeeId, String employeeCode, String firstName, String lastName,
                                    Long positionId, String positionName, Long shiftTemplateId, String shiftName,
                                    Long machineId, String machineCode, String machineName,
                                    Long teamId, String teamCode, String teamName,
                                    LocalDate workDate, Instant startAt, Instant endAt, int paidMinutes, boolean locked,
                                    ScheduleAssignmentOrigin origin, List<ScheduleAssignmentBreakDto> breaks) {

    public ScheduleAssignmentDto {
        breaks = breaks == null ? List.of() : List.copyOf(breaks);
    }

    /** Assignment without breaks (breaks are optional display data). */
    public ScheduleAssignmentDto(Long id, Long employeeId, String employeeCode, String firstName, String lastName,
                                 Long positionId, String positionName, Long shiftTemplateId, String shiftName,
                                 Long machineId, String machineCode, String machineName,
                                 Long teamId, String teamCode, String teamName,
                                 LocalDate workDate, Instant startAt, Instant endAt, int paidMinutes, boolean locked,
                                 ScheduleAssignmentOrigin origin) {
        this(id, employeeId, employeeCode, firstName, lastName, positionId, positionName, shiftTemplateId, shiftName,
                machineId, machineCode, machineName, teamId, teamCode, teamName, workDate, startAt, endAt,
                paidMinutes, locked, origin, List.of());
    }
}
