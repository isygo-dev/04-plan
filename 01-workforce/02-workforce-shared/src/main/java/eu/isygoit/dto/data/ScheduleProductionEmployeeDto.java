package eu.isygoit.dto.data;

import java.time.LocalDate;

public record ScheduleProductionEmployeeDto(Long employeeId, String employeeCode, String employeeName,
                                            Long lineId, String lineName, Long projectId, String projectName, Long machineId,
                                            String machineName, LocalDate workDate, Long shiftTemplateId,
                                            String shiftName, long assignmentCount, double plannedHours,
                                            double overtimeHours, double estimatedCost, boolean transferred,
                                            String transferFromProject, String transferToProject) {
}
