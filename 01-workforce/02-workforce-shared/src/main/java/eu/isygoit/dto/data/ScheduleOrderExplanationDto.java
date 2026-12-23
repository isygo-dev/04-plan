package eu.isygoit.dto.data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record ScheduleOrderExplanationDto(Long orderId, String orderReference, Long lineId, String lineName,
                                          Long requestedQuantity, Long plannedQuantity, LocalDate dueDate,
                                          LocalDate plannedFinishDate, Long lateDays, String rootCause,
                                          String summaryCode, List<ScheduleLineSlotExplanationDto.Cause> causes,
                                          List<RunPegging> runs) {
    public ScheduleOrderExplanationDto {
        causes = causes == null ? List.of() : List.copyOf(causes);
        runs = runs == null ? List.of() : List.copyOf(runs);
    }

    public record RunPegging(LocalDate workDate, Long shiftTemplateId, String shiftName, Long quantity,
                             List<String> machineNames, List<String> teamNames, List<MaterialPegging> materials) {
        public RunPegging {
            machineNames = machineNames == null ? List.of() : List.copyOf(machineNames);
            teamNames = teamNames == null ? List.of() : List.copyOf(teamNames);
            materials = materials == null ? List.of() : List.copyOf(materials);
        }
    }

    public record MaterialPegging(Long materialId, String materialCode, String materialName,
                                  String direction, BigDecimal allocatedQuantity) {
    }
}
