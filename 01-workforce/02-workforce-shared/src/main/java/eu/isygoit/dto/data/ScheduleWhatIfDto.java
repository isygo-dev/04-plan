package eu.isygoit.dto.data;

import eu.isygoit.enums.MaterialShortagePolicy;

import java.time.LocalDate;
import java.util.List;

/**
 * Typed modifications of a what-if scenario (G8-S1). They are applied to a copy of the planning request sent to Plan
 * Core: neither APS data nor the published schedule change. Every field is optional; an empty object changes nothing.
 *
 * @param demandPercent          demand scaling in percent (100 = unchanged), 10 to 500
 * @param machineChanges         machine capacity changes; a delta that removes all capacity makes the machine
 *                               unavailable for the whole horizon
 * @param absentEmployeeIds      employees absent from {@code absenceStart} to {@code absenceEnd} (inclusive)
 * @param infiniteMachineCapacity same demand without the machine capacity limit
 * @param materialShortage       material shortage treatment, {@code HARD} when null
 */
public record ScheduleWhatIfDto(Integer demandPercent, List<MachineChange> machineChanges,
                                List<Long> absentEmployeeIds, LocalDate absenceStart, LocalDate absenceEnd,
                                Boolean infiniteMachineCapacity, MaterialShortagePolicy materialShortage) {

    public static final int MIN_DEMAND_PERCENT = 10;
    public static final int MAX_DEMAND_PERCENT = 500;
    public static final int MAX_CAPACITY_DELTA = 50;

    public ScheduleWhatIfDto {
        machineChanges = machineChanges == null ? List.of() : List.copyOf(machineChanges);
        absentEmployeeIds = absentEmployeeIds == null ? List.of() : List.copyOf(absentEmployeeIds);
    }

    /** A machine added (positive delta) or removed (negative delta) in the scenario. */
    public record MachineChange(Long machineId, int capacityDelta) {
    }

    /** True when at least one modification is requested. */
    public boolean hasChanges() {
        return demandPercent != null && demandPercent != 100 || !machineChanges.isEmpty()
                || !absentEmployeeIds.isEmpty() || Boolean.TRUE.equals(infiniteMachineCapacity)
                || materialShortage != null && materialShortage != MaterialShortagePolicy.HARD;
    }
}
