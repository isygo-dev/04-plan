package eu.isygoit.dto.data;

import java.util.List;

public record ScheduleProductionDashboardDto(ScheduleProductionGlobalDto global,
                                             List<ScheduleFindingDto> alerts,
                                             List<ScheduleSetupChecklistDto> checklist) {
    public ScheduleProductionDashboardDto {
        alerts = alerts == null ? List.of() : List.copyOf(alerts);
        checklist = checklist == null ? List.of() : List.copyOf(checklist);
    }
}
