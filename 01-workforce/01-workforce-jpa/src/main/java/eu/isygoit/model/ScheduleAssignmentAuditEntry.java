package eu.isygoit.model;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Embeddable
@NoArgsConstructor
@AllArgsConstructor
public class ScheduleAssignmentAuditEntry {

    @Column(name = "assignment_id")
    private Long assignmentId;

    @Column(name = "action", nullable = false, length = 20)
    private String action;

    @Column(name = "before_state", length = 2000)
    private String beforeState;

    @Column(name = "after_state", length = 2000)
    private String afterState;

    @Column(name = "changed_at", nullable = false)
    private Instant changedAt;
}
