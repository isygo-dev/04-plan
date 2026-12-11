package eu.isygoit.dto.data;

import eu.isygoit.dto.extendable.AuditableIdAssignableDto;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;
import lombok.experimental.SuperBuilder;

@Data @SuperBuilder @NoArgsConstructor @AllArgsConstructor
public class EmployeePreferenceDto extends AuditableIdAssignableDto<Long> {
    private Long id;
    @NotNull @Valid private EmployeeMinDto employee;
    @NotNull @Min(1) @Max(7) private Integer dayOfWeek;
    @Size(max = 50) private String shiftCode;
    @NotNull @lombok.Builder.Default private Boolean avoid = false;
    @NotNull @Min(1) @Max(100) private Integer weight;
    @NotNull @lombok.Builder.Default private Boolean active = true;
}
