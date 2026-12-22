package eu.isygoit.model;

import eu.isygoit.enums.WorkforceRuleType;
import eu.isygoit.model.schema.SchemaColumnConstantName;
import eu.isygoit.model.schema.SchemaConstantSize;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Embeddable
public class WorkforceRule {

    @Enumerated(EnumType.STRING)
    @Column(name = SchemaColumnConstantName.C_RULE_TYPE,
            length = SchemaConstantSize.RULE_TYPE, nullable = false)
    private WorkforceRuleType type;

    @Column(name = SchemaColumnConstantName.C_RULE_VALUE, nullable = false)
    private Integer value;
}

