package eu.isygoit.model;

import eu.isygoit.model.schema.SchemaColumnConstantName;
import eu.isygoit.model.schema.SchemaFkConstantName;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.time.LocalDate;

@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Embeddable
public class EmployeeQualificationAssignment {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = SchemaColumnConstantName.C_QUALIFICATION_ID, nullable = false,
            foreignKey = @ForeignKey(name = SchemaFkConstantName.FK_EMPLOYEE_QUALIFICATION_REF_QUALIFICATION))
    private Qualification qualification;

    @Column(name = SchemaColumnConstantName.C_OBTAINED_DATE, nullable = false)
    private LocalDate obtainedOn;

    @Column(name = SchemaColumnConstantName.C_EXPIRY_DATE)
    private LocalDate expiresOn;

    @Column(name = SchemaColumnConstantName.C_JUSTIFICATION, length = 500)
    private String justification;
}

