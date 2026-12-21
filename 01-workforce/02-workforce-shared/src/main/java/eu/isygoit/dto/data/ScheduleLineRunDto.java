package eu.isygoit.dto.data;

import java.time.LocalDate;

public record ScheduleLineRunDto(Long lineId, String lineCode, String lineName, LocalDate workDate,
                                 Long shiftTemplateId, String shiftName, Long guaranteedQuantity,
                                 Long plannedQuantity) {
    public ScheduleLineRunDto(Long lineId, String lineCode, String lineName, LocalDate workDate,
                              Long shiftTemplateId, String shiftName, Long guaranteedQuantity) {
        this(lineId, lineCode, lineName, workDate, shiftTemplateId, shiftName, guaranteedQuantity,
                guaranteedQuantity);
    }
}
