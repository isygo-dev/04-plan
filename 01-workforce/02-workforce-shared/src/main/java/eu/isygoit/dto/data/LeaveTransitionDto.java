package eu.isygoit.dto.data;

import eu.isygoit.enums.LeaveRequestStatus;
import lombok.*;

import java.time.Instant;

@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class LeaveTransitionDto {
    private LeaveRequestStatus fromStatus;
    private LeaveRequestStatus toStatus;
    private Instant changedAt;
    private String changedBy;
    private String comment;
}
