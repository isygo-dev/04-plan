package eu.isygoit.dto.data;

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
public class EmployeeTeamMembershipDto {

    @NotNull
    private Long teamId;

    private String teamCode;
    private String teamName;

    @NotNull
    private LocalDate startDate;

    private LocalDate endDate;
}
