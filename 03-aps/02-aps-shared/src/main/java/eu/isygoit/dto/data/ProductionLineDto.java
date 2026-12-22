package eu.isygoit.dto.data;

import eu.isygoit.dto.extendable.AuditableIdAssignableDto;
import eu.isygoit.enums.TargetPeriod;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.util.ArrayList;
import java.util.List;

/**
 * A production line (chain) of a project. The site, machines, skill and shifts belong to the Workforce service and are
 * referenced by identifier; the {@code *Name}/{@code *Code} fields are labels captured when the line is saved. The
 * whole line (needs, machines, shifts) is saved atomically.
 */
@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class ProductionLineDto extends AuditableIdAssignableDto<Long> {

    private Long id;
    private String code;

    @NotNull
    @Valid
    private ProjectDto project;

    private Long siteId;
    private String siteCode;
    private String siteName;

    @NotBlank
    @Size(max = 100)
    private String name;

    @Size(max = 100)
    private String outputLabel;

    @Size(max = 30)
    private String unit;

    @NotNull
    @Min(1)
    private Integer ratePerShift;

    @Min(1)
    private Long targetQuantity;
    private TargetPeriod targetPeriod;

    @Min(1)
    @Max(100)
    @lombok.Builder.Default
    private Integer yieldPercent = 100;

    @Size(max = 50)
    private String setupClass;

    private Long supervisorSkillId;
    private String supervisorSkillName;

    @Min(1)
    @Max(5)
    private Integer supervisorMinLevel;

    @NotNull
    @lombok.Builder.Default
    private Boolean qualityControl = false;

    @Valid
    @lombok.Builder.Default
    private List<LineShiftDto> allowedShifts = new ArrayList<>();

    @Valid
    @lombok.Builder.Default
    private List<LineMachineNeedDto> machineNeeds = new ArrayList<>();

    @Valid
    @lombok.Builder.Default
    private List<LineNeedMachineDto> needMachines = new ArrayList<>();

    @Valid
    @lombok.Builder.Default
    private List<LineDependencyDto> dependencies = new ArrayList<>();

    @Valid
    @lombok.Builder.Default
    private List<LineMaterialFlowDto> materialFlows = new ArrayList<>();

    @NotNull
    private Boolean active;
}
