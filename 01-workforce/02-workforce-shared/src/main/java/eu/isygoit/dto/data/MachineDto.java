package eu.isygoit.dto.data;

import eu.isygoit.dto.extendable.AuditableIdAssignableDto;
import jakarta.validation.Valid;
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
public class MachineDto extends AuditableIdAssignableDto<Long> {

    private Long id;
    private String code;

    @NotBlank
    private String name;

    private String category;

    @NotNull
    @Valid
    private SiteDto site;

    @NotNull
    private Boolean active;
}
