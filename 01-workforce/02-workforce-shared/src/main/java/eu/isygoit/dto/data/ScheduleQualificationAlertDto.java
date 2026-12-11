package eu.isygoit.dto.data;

import java.time.LocalDate;

public record ScheduleQualificationAlertDto(Long employeeId, String employeeCode, String employeeName,
                                            String qualificationName, LocalDate expiresOn,
                                            String status, Long daysUntilExpiry) {
}
