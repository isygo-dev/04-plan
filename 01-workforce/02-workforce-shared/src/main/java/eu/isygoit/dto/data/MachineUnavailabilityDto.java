package eu.isygoit.dto.data;

import eu.isygoit.enums.MachineUnavailabilityType;

import java.time.LocalDateTime;

public record MachineUnavailabilityDto(Long id, Long machineId, String machineCode, String machineName,
                                       LocalDateTime startsAt, LocalDateTime endsAt,
                                       MachineUnavailabilityType type, String comment) {
}
