package eu.isygoit.model;

import eu.isygoit.model.schema.SchemaColumnConstantName;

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

    @Column(name = SchemaColumnConstantName.C_ASSIGNMENT_ID)
    private Long assignmentId;

    @Column(name = SchemaColumnConstantName.C_ACTION_CODE, nullable = false, length = 20)
    private String action;

    @Column(name = SchemaColumnConstantName.C_BEFORE_STATE, length = 2000)
    private String beforeState;

    @Column(name = SchemaColumnConstantName.C_AFTER_STATE, length = 2000)
    private String afterState;

    @Column(name = SchemaColumnConstantName.C_CHANGED_AT, nullable = false)
    private Instant changedAt;
}

