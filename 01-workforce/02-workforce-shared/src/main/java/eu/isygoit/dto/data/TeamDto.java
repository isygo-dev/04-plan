package eu.isygoit.dto.data;

import eu.isygoit.dto.extendable.AuditableIdAssignableDto;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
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
public class TeamDto extends AuditableIdAssignableDto<Long> {

    private Long id;
    private String code;

    @NotBlank
    private String name;

    @NotNull
    @Valid
    private SiteDto site;

    @Valid
    private EmployeeMinDto manager;

    @Valid
    private List<TeamMembershipDto> members = new ArrayList<>();

    /**
     * Identifier of the production project (APS) the team normally works for, if any.
     */
    private Long homeProjectId;

    @NotNull
    private Boolean active;
}
