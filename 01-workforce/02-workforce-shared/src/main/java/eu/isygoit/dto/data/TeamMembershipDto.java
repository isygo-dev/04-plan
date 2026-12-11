package eu.isygoit.dto.data;

import eu.isygoit.validation.ValidDateRange;
import jakarta.validation.Valid;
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
@ValidDateRange
public class TeamMembershipDto {

    @NotNull
    @Valid
    private EmployeeMinDto employee;

    @NotNull
    private LocalDate startDate;

    private LocalDate endDate;
}
