package eu.isygoit.dto.data;

import java.math.BigDecimal;
import java.util.List;

public record ScheduleProductionStockSeriesDto(Long materialId, String materialCode, String materialName,
                                                String unit, BigDecimal minStock, BigDecimal maxStock,
                                                List<ScheduleProductionStockPointDto> points) {
    public ScheduleProductionStockSeriesDto {
        points = points == null ? List.of() : List.copyOf(points);
    }
}
