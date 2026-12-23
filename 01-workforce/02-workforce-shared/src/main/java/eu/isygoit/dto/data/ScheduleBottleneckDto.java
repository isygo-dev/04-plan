package eu.isygoit.dto.data;

/**
 * A machine that blocks production slots because it is saturated (G2-S1). {@code blockedSlots} counts the line slots
 * without a run whose machine need could not be met because every candidate machine was at full capacity and this
 * machine was one of them; {@code blockedQuantity} is the guaranteed output those slots would have produced
 * (rate per shift x yield). Slots whose demand ceiling is already reached are not counted.
 */
public record ScheduleBottleneckDto(Long machineId, String machineCode, String machineName,
                                    int blockedSlots, long blockedQuantity, double peakUtilizationPercent) {
}
