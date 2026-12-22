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
public class TeamMembership {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = SchemaColumnConstantName.C_EMPLOYEE_ID, nullable = false,
            foreignKey = @ForeignKey(name = SchemaFkConstantName.FK_TEAM_MEMBER_REF_EMPLOYEE))
    private Employee employee;

    @Column(name = SchemaColumnConstantName.C_START_DATE, nullable = false)
    private LocalDate startDate;

    @Column(name = SchemaColumnConstantName.C_END_DATE)
    private LocalDate endDate;
}

