package eu.isygoit.dto.data;

import eu.isygoit.enums.ProductionImportType;

import java.util.List;

public record ProductionImportReportDto(
        ProductionImportType type,
        boolean simulation,
        int totalRows,
        int created,
        int updated,
        int rejected,
        List<ProductionImportRowDto> rows
) {
    public ProductionImportReportDto {
        rows = rows == null ? List.of() : List.copyOf(rows);
    }

    public boolean hasBlockingErrors() {
        return rows.stream().anyMatch(row -> row.blocking() && "REJECTED".equals(row.action()));
    }
}
