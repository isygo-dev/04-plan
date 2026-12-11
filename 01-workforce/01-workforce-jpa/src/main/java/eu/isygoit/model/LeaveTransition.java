package eu.isygoit.model;

import eu.isygoit.enums.LeaveRequestStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Embeddable
public class LeaveTransition {
    @Enumerated(EnumType.STRING)
    @Column(name = "from_status", length = 20)
    private LeaveRequestStatus fromStatus;
    @Enumerated(EnumType.STRING)
    @Column(name = "to_status", length = 20, nullable = false)
    private LeaveRequestStatus toStatus;
    @Column(name = "changed_at", nullable = false)
    private Instant changedAt;
    @Column(name = "changed_by", length = 150, nullable = false)
    private String changedBy;
    @Column(name = "comment", length = 500)
    private String comment;
}
