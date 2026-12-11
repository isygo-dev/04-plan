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
public class EmployeeQualificationAssignmentDto {

    @NotNull
    private QualificationDto qualification;

    @NotNull
    private LocalDate obtainedOn;

    private LocalDate expiresOn;
    private String justification;
}
