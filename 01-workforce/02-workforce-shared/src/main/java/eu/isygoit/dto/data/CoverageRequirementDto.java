package eu.isygoit.dto.data;

import eu.isygoit.dto.extendable.AuditableIdAssignableDto;
import eu.isygoit.enums.CoverageDayType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Data @SuperBuilder @NoArgsConstructor @AllArgsConstructor
public class CoverageRequirementDto extends AuditableIdAssignableDto<Long> {
    private Long id;
    @NotNull @Valid private SiteDto site;
    @NotNull @Valid private PositionDto position;
    @NotNull @Valid private ShiftTemplateDto shiftTemplate;
    private CoverageDayType dayType;
    private LocalDate startDate;
    private LocalDate endDate;
    @NotNull @Min(0) private Integer minimum;
    @NotNull @Min(0) private Integer target;
    @NotNull @Min(0) private Integer maximum;
    @Valid @lombok.Builder.Default private List<CoverageSkillNeedDto> skillNeeds = new ArrayList<>();
    @NotNull @lombok.Builder.Default private Boolean active = true;
    private Integer qualifiedEmployeeCount;
    private Boolean qualifiedEmployeeWarning;
}
