package eu.isygoit.dto.data;

import jakarta.validation.constraints.Size;

public record SchedulePublishRequest(@Size(max = 1000) String comment) {
}
