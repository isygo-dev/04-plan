package eu.isygoit.model;

import eu.isygoit.model.schema.SchemaColumnConstantName;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;

@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Embeddable
public class EmployeeProfileChange {

    @Column(name = SchemaColumnConstantName.C_CHANGED_AT, nullable = false)
    private LocalDateTime changedAt;

    @Column(name = SchemaColumnConstantName.C_CHANGED_BY, nullable = false, length = 100)
    private String changedBy;

    @Column(name = SchemaColumnConstantName.C_CHANGED_FIELDS, nullable = false, length = 1000)
    private String changedFields;
}

