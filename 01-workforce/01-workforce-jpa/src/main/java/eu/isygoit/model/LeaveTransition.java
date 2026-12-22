package eu.isygoit.model;

import eu.isygoit.enums.LeaveRequestStatus;
import eu.isygoit.model.schema.SchemaColumnConstantName;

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
    @Column(name = SchemaColumnConstantName.C_FROM_STATUS, length = 20)
    private LeaveRequestStatus fromStatus;
    @Enumerated(EnumType.STRING)
    @Column(name = SchemaColumnConstantName.C_TO_STATUS, length = 20, nullable = false)
    private LeaveRequestStatus toStatus;
    @Column(name = SchemaColumnConstantName.C_CHANGED_AT, nullable = false)
    private Instant changedAt;
    @Column(name = SchemaColumnConstantName.C_CHANGED_BY, length = 150, nullable = false)
    private String changedBy;
    @Column(name = SchemaColumnConstantName.C_COMMENT, length = 500)
    private String comment;
}

