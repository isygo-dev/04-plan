package eu.isygoit.dto.data;

import eu.isygoit.dto.extendable.AuditableIdAssignableDto;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;
import lombok.experimental.SuperBuilder;

@Data @SuperBuilder @NoArgsConstructor @AllArgsConstructor
public class LeaveTypeDto extends AuditableIdAssignableDto<Long> {
    private Long id;
    private String code;
    @NotBlank @Size(max = 120) private String name;
    @NotNull @lombok.Builder.Default private Boolean paid = false;
    @NotNull @lombok.Builder.Default private Boolean active = true;
}
