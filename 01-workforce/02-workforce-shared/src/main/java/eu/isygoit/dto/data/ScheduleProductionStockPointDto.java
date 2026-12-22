package eu.isygoit.dto.data;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ScheduleProductionStockPointDto(LocalDate workDate, Long shiftTemplateId, String shiftName,
                                              BigDecimal stockAtStart, BigDecimal stockAtEnd,
                                              BigDecimal deliveredQuantity, BigDecimal consumedQuantity,
                                              BigDecimal producedQuantity) {
}
