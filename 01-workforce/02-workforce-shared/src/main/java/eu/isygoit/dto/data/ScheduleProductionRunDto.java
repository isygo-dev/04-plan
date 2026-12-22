package eu.isygoit.dto.data;

import java.time.LocalDate;
import java.util.List;

public record ScheduleProductionRunDto(Long lineId, String lineCode, String lineName,
                                       Long projectId, String projectName, LocalDate workDate,
                                       Long shiftTemplateId, String shiftName, Long plannedQuantity,
                                       List<Long> machineIds, List<String> machineNames,
                                       List<String> teamNames, boolean blocked) {
    public ScheduleProductionRunDto {
        machineIds = machineIds == null ? List.of() : List.copyOf(machineIds);
        machineNames = machineNames == null ? List.of() : List.copyOf(machineNames);
        teamNames = teamNames == null ? List.of() : List.copyOf(teamNames);
    }
}
