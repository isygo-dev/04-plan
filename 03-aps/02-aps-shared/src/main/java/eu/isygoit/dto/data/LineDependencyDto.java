package eu.isygoit.dto.data;

import eu.isygoit.enums.LineDependencyType;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * A dependency of a production line (the downstream line carrying it) on an upstream line. Which parameters apply
 * depends on the type (see {@link LineDependencyType}); the others are cleared when the line is saved.
 * {@code upstreamLineCode} and {@code upstreamLineName} are labels captured when the line is saved.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class LineDependencyDto {

    @NotNull
    private Long upstreamLineId;
    private String upstreamLineCode;
    private String upstreamLineName;

    @NotNull
    private LineDependencyType type;

    @Min(0)
    private Integer shiftOffset;

    @Min(1)
    private Long quantityThreshold;

    @Size(max = 100)
    private String conditionLabel;
    private Boolean conditionSatisfied;
}
