package eu.isygoit.dto.data;

import java.time.LocalDate;
import java.util.List;

public record MyScheduleDto(Long scheduleId, String scheduleCode, String siteName,
                            LocalDate startDate, LocalDate endDate, int totalPaidMinutes,
                            List<ScheduleAssignmentDto> assignments) {
    public MyScheduleDto {
        assignments = assignments == null ? List.of() : List.copyOf(assignments);
    }
}
