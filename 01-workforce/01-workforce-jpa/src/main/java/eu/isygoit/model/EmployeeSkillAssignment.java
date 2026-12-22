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
public class EmployeeSkillAssignment {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = SchemaColumnConstantName.C_SKILL_ID, nullable = false,
            foreignKey = @ForeignKey(name = SchemaFkConstantName.FK_EMPLOYEE_SKILL_REF_SKILL))
    private Skill skill;

    @Column(name = SchemaColumnConstantName.C_LEVEL, nullable = false)
    private Integer level;

    @Column(name = SchemaColumnConstantName.C_VALID_FROM, nullable = false)
    private LocalDate validFrom;

    @Column(name = SchemaColumnConstantName.C_VALID_TO)
    private LocalDate validTo;
}

