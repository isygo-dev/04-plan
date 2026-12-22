package eu.isygoit.model;

import eu.isygoit.model.extendable.NextCodeModel;
import eu.isygoit.model.schema.SchemaColumnConstantName;
import eu.isygoit.model.schema.SchemaSequenceConstantName;
import eu.isygoit.model.schema.SchemaTableConstantName;
import eu.isygoit.model.schema.SchemaUcConstantName;

import jakarta.persistence.*;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.SuperBuilder;

import org.hibernate.annotations.DynamicUpdate;

/**
 * The type App next code.
 */
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@DynamicUpdate
@Entity
@Table(name = SchemaTableConstantName.T_APP_NEXT_CODE
        , uniqueConstraints = {@UniqueConstraint(name = SchemaUcConstantName.UC_NEXT_CODE_ENTITY
        , columnNames = {SchemaColumnConstantName.C_ENTITY, SchemaColumnConstantName.C_ATTRIBUTE, SchemaColumnConstantName.C_TENANT})})
@ToString(callSuper = true)
public class AppNextCode extends NextCodeModel<Long> {

    @Id
    @SequenceGenerator(name = SchemaSequenceConstantName.GEN_NEXT_CODE, sequenceName = SchemaSequenceConstantName.SEQ_NEXT_CODE, allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = SchemaSequenceConstantName.GEN_NEXT_CODE)
    @Column(name = SchemaColumnConstantName.C_ID, updatable = false, nullable = false)
    @Setter(AccessLevel.NONE)
    private Long id;

    @Override
    public void setId(Long id) {
        this.id = id;
    }
}

