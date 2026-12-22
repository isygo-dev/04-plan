package eu.isygoit.model;

import eu.isygoit.model.extendable.ApiPermissionModel;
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
 * The type Api permission.
 */
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@DynamicUpdate
@Entity
@Table(name = SchemaTableConstantName.T_API_PERMISSION, uniqueConstraints = {
        @UniqueConstraint(name = SchemaUcConstantName.UC_API_PERMISSION_KEY
                , columnNames = {SchemaColumnConstantName.C_SERVICE
                , SchemaColumnConstantName.C_OBJECT
                , SchemaColumnConstantName.C_METHOD
                , SchemaColumnConstantName.C_RQ_TYPE
                , SchemaColumnConstantName.C_PATH})
})
public class ApiPermission extends ApiPermissionModel<Long> {

    @Id
    @SequenceGenerator(name = SchemaSequenceConstantName.GEN_API_PERMISSION, sequenceName = SchemaSequenceConstantName.SEQ_API_PERMISSION, allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = SchemaSequenceConstantName.GEN_API_PERMISSION)
    @Column(name = SchemaColumnConstantName.C_ID, updatable = false, nullable = false)
    @Setter(AccessLevel.NONE)
    private Long id;

    @Override
    public void setId(Long id) {
        this.id = id;
    }
}

