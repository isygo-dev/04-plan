package eu.isygoit.dto.data;

import eu.isygoit.dto.extendable.AuditableIdAssignableDto;
import eu.isygoit.enums.CoverageDayType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class MachineShiftRequirementDto extends AuditableIdAssignableDto<Long> {

    private Long id;

    @NotNull
    @Valid
    private MachineDto machine;

    @NotNull
    @Valid
    private ShiftTemplateDto shiftTemplate;

    private CoverageDayType dayType;
    private LocalDate startDate;
    private LocalDate endDate;

    @NotNull
    @Min(1)
    private Integer operatorCount;

    @Valid
    @lombok.Builder.Default
    private List<CoverageSkillNeedDto> skillNeeds = new ArrayList<>();

    @Valid
    @lombok.Builder.Default
    private List<MachineQualificationNeedDto> qualificationNeeds = new ArrayList<>();

    @NotNull
    @lombok.Builder.Default
    private Boolean active = true;
}
