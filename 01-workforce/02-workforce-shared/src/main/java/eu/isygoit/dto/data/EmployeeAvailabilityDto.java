package eu.isygoit.dto.data;

import eu.isygoit.dto.extendable.AuditableIdAssignableDto;
import eu.isygoit.enums.AvailabilityKind;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalDate;
import java.time.LocalTime;

@Data @SuperBuilder @NoArgsConstructor @AllArgsConstructor
public class EmployeeAvailabilityDto extends AuditableIdAssignableDto<Long> {
    private Long id;
    @NotNull @Valid private EmployeeMinDto employee;
    @NotNull @Min(1) @Max(7) private Integer dayOfWeek;
    @NotNull private LocalTime startTime;
    @NotNull private LocalTime endTime;
    @NotNull private AvailabilityKind kind;
    @NotNull @lombok.Builder.Default private Boolean mandatory = false;
    private LocalDate validFrom;
    private LocalDate validTo;
}
