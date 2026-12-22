package eu.isygoit.dto.data;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.util.ArrayList;
import java.util.List;

@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class EmployeeDto extends EmployeeMinDto {

    private List<EmployeeLinkedFileDto> additionalFiles;

    @lombok.Builder.Default
    private List<EmployeeSkillAssignmentDto> skills = new ArrayList<>();

    @lombok.Builder.Default
    private List<EmployeeQualificationAssignmentDto> qualifications = new ArrayList<>();

    @lombok.Builder.Default
    private List<Long> forbiddenMachineIds = new ArrayList<>();

    @lombok.Builder.Default
    private List<EmployeeTeamMembershipDto> teamMemberships = new ArrayList<>();

    @lombok.Builder.Default
    private List<EmployeeProfileChangeDto> profileHistory = new ArrayList<>();
}
