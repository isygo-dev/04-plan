package eu.isygoit.dto.data;

public record ProductionImportRowDto(
        int rowNumber,
        String key,
        String action,
        boolean blocking,
        String message
) {
}
