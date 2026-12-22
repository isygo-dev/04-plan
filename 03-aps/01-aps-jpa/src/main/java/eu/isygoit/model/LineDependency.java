package eu.isygoit.model;

import eu.isygoit.enums.LineDependencyType;
import eu.isygoit.model.schema.SchemaColumnConstantName;
import eu.isygoit.model.schema.SchemaConstantSize;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * A dependency of a production line on an upstream line (same service: identifier plus captured labels that are
 * refreshed when the upstream line is renamed). Which parameters apply depends on the type; the others stay null.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Embeddable
public class LineDependency {

    @Column(name = SchemaColumnConstantName.C_UPSTREAM_LINE_ID, nullable = false)
    private Long upstreamLineId;

    @Column(name = SchemaColumnConstantName.C_UPSTREAM_LINE_CODE, length = SchemaConstantSize.CODE)
    private String upstreamLineCode;

    @Column(name = SchemaColumnConstantName.C_UPSTREAM_LINE_NAME, length = SchemaConstantSize.S_NAME)
    private String upstreamLineName;

    @Enumerated(EnumType.STRING)
    @Column(name = SchemaColumnConstantName.C_DEPENDENCY_TYPE, length = 20, nullable = false)
    private LineDependencyType type;

    @Column(name = SchemaColumnConstantName.C_SHIFT_OFFSET)
    private Integer shiftOffset;

    @Column(name = SchemaColumnConstantName.C_QUANTITY_THRESHOLD)
    private Long quantityThreshold;

    @Column(name = SchemaColumnConstantName.C_CONDITION_LABEL, length = SchemaConstantSize.S_NAME)
    private String conditionLabel;

    @Column(name = SchemaColumnConstantName.C_CONDITION_SATISFIED)
    private Boolean conditionSatisfied;
}

