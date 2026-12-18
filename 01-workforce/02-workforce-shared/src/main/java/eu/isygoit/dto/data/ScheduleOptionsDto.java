package eu.isygoit.dto.data;

public record ScheduleOptionsDto(String engine, Integer maxTimeSeconds, Long seed,
                                 Boolean allowUncoveredNeeds) {
}
