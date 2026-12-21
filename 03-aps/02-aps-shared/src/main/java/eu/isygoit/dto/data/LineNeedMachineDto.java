package eu.isygoit.dto.data;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * One compatible machine (owned by Workforce) of a machine need. {@code machineCode} and {@code machineName} are
 * labels captured when the line is saved; {@code speedPercent} is the speed of this machine relative to the nominal
 * rate of the line.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class LineNeedMachineDto {
    @NotBlank
    private String needLabel;

    @NotNull
    private Long machineId;
    private String machineCode;
    private String machineName;

    @NotNull
    @Min(1)
    @Max(200)
    private Integer speedPercent;
}
