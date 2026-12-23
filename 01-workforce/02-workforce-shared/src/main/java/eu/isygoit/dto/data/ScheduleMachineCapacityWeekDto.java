package eu.isygoit.dto.data;

import java.time.LocalDate;

public record ScheduleMachineCapacityWeekDto(Long machineId, String machineCode, String machineName,
                                             LocalDate weekStart, int load, int capacity,
                                             double utilizationPercent, boolean highestUtilization) {
}
