package eu.isygoit.dto.data;

import java.time.LocalDate;

public record ScheduleProductionActualDto(Long actualId, Long lineId, String lineName, LocalDate workDate,
                                          Long shiftTemplateId, String shiftName, Long producedQuantity,
                                          Long scrapQuantity) {
}
