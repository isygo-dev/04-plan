package eu.isygoit.dto.data;

import java.util.List;

public record ScheduleProductionLineDto(Long lineId, String lineCode, String lineName,
                                        Long projectId, String projectName,
                                        List<Long> machineIds, List<Long> allowedShiftIds) {
    public ScheduleProductionLineDto {
        machineIds = machineIds == null ? List.of() : List.copyOf(machineIds);
        allowedShiftIds = allowedShiftIds == null ? List.of() : List.copyOf(allowedShiftIds);
    }
}
