package eu.isygoit.dto.data;

import eu.isygoit.dto.extendable.AuditableIdAssignableDto;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class OptimizationProfileDto extends AuditableIdAssignableDto<Long> {
    private Long id;
    private String code;

    @NotBlank
    private String name;

    private String presetKey;

    @NotNull
    private Boolean defaultProfile;

    @NotNull
    @Min(0)
    @Max(10)
    private Integer deadlines;

    @NotNull
    @Min(0)
    @Max(10)
    private Integer targets;

    @NotNull
    @Min(0)
    @Max(10)
    private Integer machineUse;

    @NotNull
    @Min(0)
    @Max(10)
    private Integer skillUse;

    @NotNull
    @Min(0)
    @Max(10)
    private Integer workloadBalance;

    @NotNull
    @Min(0)
    @Max(10)
    private Integer overtime;

    @NotNull
    @Min(0)
    @Max(10)
    private Integer setups;

    @NotNull
    @Min(0)
    @Max(10)
    private Integer preferences;

    @NotNull
    @Min(0)
    @Max(10)
    private Integer cost;
}
