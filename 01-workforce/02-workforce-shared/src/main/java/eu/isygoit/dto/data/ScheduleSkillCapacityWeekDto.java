package eu.isygoit.dto.data;

import java.time.LocalDate;

/**
 * Staff load against staff capacity for one skill and one week (G2-S1). {@code loadHours} is the paid time of the
 * assignments on machines that require the skill (shared equally between the skills a machine requires);
 * {@code capacityHours} is the weekly contract time of the site's employees holding the skill at the required level.
 * An employee counts for every skill held, so capacities of different skills overlap.
 */
public record ScheduleSkillCapacityWeekDto(Long skillId, String skillCode, String skillName, LocalDate weekStart,
                                           double loadHours, double capacityHours, double utilizationPercent,
                                           boolean highestUtilization) {
}
