package eu.isygoit.dto.data;

import eu.isygoit.dto.extendable.AuditableIdAssignableDto;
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

    @NotNull
    private Boolean locked;

    @NotNull
    private Boolean active;

    @Valid
    @lombok.Builder.Default
    private List<WorkforceRuleDto> rules = new ArrayList<>();
}
