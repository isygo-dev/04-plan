package eu.isygoit.model;

import eu.isygoit.model.extendable.FileModel;
import eu.isygoit.model.schema.SchemaColumnConstantName;
import eu.isygoit.model.schema.SchemaSequenceConstantName;
import eu.isygoit.model.schema.SchemaTableConstantName;

import jakarta.persistence.*;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import org.hibernate.annotations.DynamicUpdate;

/**
 * Employee single attached file.
 * <p>
 * Mirrors {@link InstitutionFile} and {@link StaffFile} for consistency across
 * the workforce domain. Backed by the {@code T_EMPLOYEE_FILE} secondary table
 * declared on {@link Employee}.
 * <p>
 * Typical content: the primary document of the employee — most often the
 * registration form, but could also be the ID card, birth certificate, or any
 * single "master" document the institution chooses to keep as the canonical
 * attachment.
 */
@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@DynamicUpdate
@Entity
@Table(name = SchemaTableConstantName.T_EMPLOYEE_FILE)
public class EmployeeFile extends FileModel<Long> implements ISingleFileEntity {

    @Id
    @SequenceGenerator(
            name = SchemaSequenceConstantName.GEN_EMPLOYEE_FILE,
            sequenceName = SchemaSequenceConstantName.SEQ_EMPLOYEE_FILE,
            allocationSize = 1
    )
    @GeneratedValue(
            strategy = GenerationType.SEQUENCE,
            generator = SchemaSequenceConstantName.GEN_EMPLOYEE_FILE
    )
    @Column(name = SchemaColumnConstantName.C_ID, updatable = false, nullable = false)
    private Long id;
}
