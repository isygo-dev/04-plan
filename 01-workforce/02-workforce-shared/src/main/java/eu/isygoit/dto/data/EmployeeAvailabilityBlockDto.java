package eu.isygoit.dto.data;

import eu.isygoit.dto.extendable.AuditableIdAssignableDto;
import eu.isygoit.enums.AvailabilityKind;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;

@Data @SuperBuilder @NoArgsConstructor @AllArgsConstructor
public class EmployeeAvailabilityBlockDto extends AuditableIdAssignableDto<Long> {
    private Long id;
    @NotNull @Valid private EmployeeMinDto employee;
    @NotNull private LocalDateTime startsAt;
    @NotNull private LocalDateTime endsAt;
    @NotNull private AvailabilityKind kind;
    @NotNull @lombok.Builder.Default private Boolean mandatory = false;
    @Size(max = 500) private String note;
}
