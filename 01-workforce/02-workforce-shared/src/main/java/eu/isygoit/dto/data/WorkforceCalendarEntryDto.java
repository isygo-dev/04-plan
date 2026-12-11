package eu.isygoit.dto.data;

import eu.isygoit.dto.extendable.AuditableIdAssignableDto;
import eu.isygoit.enums.CalendarEntryType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data @SuperBuilder @NoArgsConstructor @AllArgsConstructor
public class WorkforceCalendarEntryDto extends AuditableIdAssignableDto<Long> {
    private Long id;
    @Valid private SiteDto site;
    @NotBlank @Size(max = 150) private String name;
    @NotNull private CalendarEntryType type;
    @NotNull private LocalDate startDate;
    @NotNull private LocalDate endDate;
    @NotNull @lombok.Builder.Default private Boolean excludeFromPlanning = true;
    @DecimalMin("0.00") @DecimalMax("10.00") private BigDecimal demandMultiplier;
}
