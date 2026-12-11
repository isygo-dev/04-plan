package eu.isygoit.dto.data;

import eu.isygoit.dto.extendable.AuditableIdAssignableDto;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class EmployeeContractDto extends AuditableIdAssignableDto<Long> {

    private Long id;
    private String code;

    @NotNull
    @Valid
    private EmployeeMinDto employee;

    @NotNull
    @Valid
    private RuleSetDto ruleSet;

    @NotBlank
    @Size(max = 30)
    private String contractType;

    @NotNull
    @DecimalMin("0.001")
    @DecimalMax("1.000")
    private BigDecimal fte;

    @PositiveOrZero
    @DecimalMax("168.00")
    private BigDecimal minimumHoursPerWeek;

    @PositiveOrZero
    @DecimalMax("168.00")
    private BigDecimal maximumHoursPerWeek;

    @PositiveOrZero
    private BigDecimal hourlyRate;

    @NotNull
    private LocalDate startDate;

    private LocalDate endDate;

    @NotNull
    @lombok.Builder.Default
    private Boolean active = true;
}
