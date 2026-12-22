package eu.isygoit.model;

import eu.isygoit.model.extendable.AnnexModel;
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
import lombok.experimental.SuperBuilder;

import org.hibernate.annotations.DynamicUpdate;

/**
 * The type Annex.
 */
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@DynamicUpdate
@Entity
@Table(name = SchemaTableConstantName.T_ANNEX, uniqueConstraints = {
        @UniqueConstraint(name = SchemaUcConstantName.UC_CODE_TABLE_VALUE_AND_LANGUAGE,
                columnNames = {SchemaColumnConstantName.C_TENANT,
                        SchemaColumnConstantName.C_ANNEX_CODE,
                        SchemaColumnConstantName.C_VALUE,
                        SchemaColumnConstantName.C_LANGUAGE_CODE})})
public class Annex extends AnnexModel<Long> {

    @Id
    @SequenceGenerator(name = SchemaSequenceConstantName.GEN_ANNEX, sequenceName = SchemaSequenceConstantName.SEQ_ANNEX, allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = SchemaSequenceConstantName.GEN_ANNEX)
    @Column(name = SchemaColumnConstantName.C_ID, updatable = false, nullable = false)
    @Setter(AccessLevel.NONE)
    private Long id;

    @Override
    public void setId(Long id) {
        this.id = id;
    }
}

