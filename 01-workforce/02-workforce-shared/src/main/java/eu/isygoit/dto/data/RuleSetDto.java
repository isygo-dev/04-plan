package eu.isygoit.dto.data;

import eu.isygoit.dto.extendable.AuditableIdAssignableDto;
import eu.isygoit.enums.BreakCoveragePolicy;
import eu.isygoit.enums.BreakLoadMode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.util.ArrayList;
import java.util.List;

@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor

public class RuleSetDto extends AuditableIdAssignableDto<Long> {

    private Long id;
    private String code;

    @NotBlank
    private String name;

    @Positive
    private Integer version;

    @NotNull
    private Boolean indicative;

    private Boolean locked;

    @NotNull
    private Boolean active;

    @Valid
    @lombok.Builder.Default
    private List<WorkforceRuleDto> rules = new ArrayList<>();

    /** Default break handling in the hour limits of the schedules built with this rule set (null = IGNORE). */
    private BreakLoadMode breakLoadMode;

    /** Default machine coverage policy during breaks (null = MACHINE_STOPS). */
    private BreakCoveragePolicy breakCoveragePolicy;

    /** Default stagger window in minutes, 0 to 180 (null = 30). */
    private Integer breakStaggerWindowMinutes;

    /** Default share of operators that stay present during breaks, 0 to 100 (null = 50). */
    private Integer breakMinPresentPercent;
}
