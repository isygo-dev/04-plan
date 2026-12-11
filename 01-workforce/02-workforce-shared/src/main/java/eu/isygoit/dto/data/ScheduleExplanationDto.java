package eu.isygoit.dto.data;

import java.util.List;

public record ScheduleExplanationDto(Long jobId, String summary, List<Item> items) {
    public ScheduleExplanationDto {
        items = items == null ? List.of() : List.copyOf(items);
    }

    public record Item(String kind, String code, String message, String suggestedAction) {
    }
}
