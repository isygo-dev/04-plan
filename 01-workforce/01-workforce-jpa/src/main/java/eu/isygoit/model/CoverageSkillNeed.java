package eu.isygoit.model;

import eu.isygoit.model.schema.SchemaColumnConstantName;

import jakarta.persistence.*;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Embeddable
public class CoverageSkillNeed {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = SchemaColumnConstantName.C_SKILL_ID, nullable = false)
    private Skill skill;

    @Column(name = SchemaColumnConstantName.C_MINIMUM_SKILL_LEVEL, nullable = false)
    private Integer minimumLevel;
}

