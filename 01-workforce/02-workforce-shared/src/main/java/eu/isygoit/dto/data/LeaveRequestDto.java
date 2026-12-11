package eu.isygoit.dto.data;

import eu.isygoit.dto.extendable.AuditableIdAssignableDto;
import eu.isygoit.enums.LeaveRequestStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Data @SuperBuilder @NoArgsConstructor @AllArgsConstructor
public class LeaveRequestDto extends AuditableIdAssignableDto<Long> {
    private Long id;
    private String code;
    @NotNull @Valid private EmployeeMinDto employee;
    @NotNull @Valid private LeaveTypeDto leaveType;
    @NotNull private LocalDate startDate;
    @NotNull private LocalDate endDate;
    @Size(max = 1000) private String reason;
    private LeaveRequestStatus status;
    private Instant submittedAt;
    @lombok.Builder.Default private List<LeaveTransitionDto> history = new ArrayList<>();
}
