package eu.isygoit.dto.data;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.time.LocalDate;

@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class EmployeeSkillAssignmentDto {

    @NotNull
    private SkillDto skill;

    @NotNull
    @Min(1)
    @Max(5)
    private Integer level;

    @NotNull
    private LocalDate validFrom;

    private LocalDate validTo;
}
