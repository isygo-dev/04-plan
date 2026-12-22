package eu.isygoit.dto.data;

import java.time.LocalDate;
import java.util.List;

public record ScheduleProductionMachineSlotDto(Long machineId, String machineCode, String machineName,
                                               LocalDate workDate, Long shiftTemplateId, String shiftName,
                                               String status, List<Long> projectIds, List<String> projectNames,
                                               List<Long> lineIds, List<String> lineNames,
                                               int usedCapacity, int capacity, double utilizationPercent) {
    public ScheduleProductionMachineSlotDto {
        projectIds = projectIds == null ? List.of() : List.copyOf(projectIds);
        projectNames = projectNames == null ? List.of() : List.copyOf(projectNames);
        lineIds = lineIds == null ? List.of() : List.copyOf(lineIds);
        lineNames = lineNames == null ? List.of() : List.copyOf(lineNames);
    }
}
