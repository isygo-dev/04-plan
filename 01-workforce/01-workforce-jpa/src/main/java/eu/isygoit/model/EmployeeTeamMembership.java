package eu.isygoit.model;

import eu.isygoit.model.schema.SchemaColumnConstantName;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Transient;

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
public class EmployeeTeamMembership {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = SchemaColumnConstantName.C_TEAM_ID)
    private Team team;

    @Column(name = SchemaColumnConstantName.C_START_DATE)
    private LocalDate startDate;

    @Column(name = SchemaColumnConstantName.C_END_DATE)
    private LocalDate endDate;
}

