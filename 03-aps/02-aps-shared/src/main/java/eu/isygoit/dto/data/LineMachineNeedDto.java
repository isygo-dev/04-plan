package eu.isygoit.dto.data;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * A machine need of a production line: "{@code machineCount} machine(s) among the compatible machines of this need".
 * The compatible machines are the {@link LineNeedMachineDto} rows carrying the same {@code needLabel}.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class LineMachineNeedDto {
    @NotBlank
    private String label;

    @NotNull
    @Min(1)
    private Integer machineCount;
}
