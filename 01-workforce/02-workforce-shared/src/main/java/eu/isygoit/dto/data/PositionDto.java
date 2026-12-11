package eu.isygoit.dto.data;

import eu.isygoit.dto.extendable.AuditableIdAssignableDto;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.util.LinkedHashSet;
import java.util.Set;

@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class PositionDto extends AuditableIdAssignableDto<Long> {

    private Long id;
    private String code;

    @NotBlank
    private String name;

    @NotNull
    @Valid
    private SiteDto site;

    @Pattern(regexp = "^#[0-9A-Fa-f]{6}$")
    private String color;

    @Valid
    private Set<SkillDto> requiredSkills = new LinkedHashSet<>();

    @NotNull
    private Boolean active;
}
