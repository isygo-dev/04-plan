package eu.isygoit.model;

import eu.isygoit.annotation.Criteria;
import eu.isygoit.constants.TenantConstants;
import eu.isygoit.enums.IEnumEmployeeStatus;
import eu.isygoit.model.jakarta.AuditableEntity;
import eu.isygoit.model.schema.*;

import jakarta.persistence.*;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import org.hibernate.annotations.ColumnDefault;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@DynamicUpdate
@Entity
@Table(
        name = SchemaTableConstantName.T_EMPLOYEE,
        uniqueConstraints = {
                @UniqueConstraint(
                        name = SchemaUcConstantName.UC_EMPLOYEE_TENANT_CODE,
                        columnNames = {SchemaColumnConstantName.C_TENANT, SchemaColumnConstantName.C_CODE}
                )
        },
        indexes = {
                @Index(name = SchemaIndexConstantName.IDX_EMPLOYEE_TENANT,
                        columnList = SchemaColumnConstantName.C_TENANT),
                @Index(name = SchemaIndexConstantName.IDX_EMPLOYEE_STATUS,
                        columnList = SchemaColumnConstantName.C_STATUS)
        }
)
@SecondaryTable(
        name = SchemaTableConstantName.T_EMPLOYEE_FILE,
        pkJoinColumns = @PrimaryKeyJoinColumn(
                name = SchemaColumnConstantName.C_ID,
                referencedColumnName = SchemaColumnConstantName.C_ID,
                foreignKey = @ForeignKey(name = SchemaFkConstantName.FK_EMPLOYEE_FILE_REF_FILE)
        )
)
public class Employee extends AuditableEntity<Long>
        implements ITenantAssignable, ICodeAssignable, IImageEntity, ISingleFileEntity,
        IMultiFileEntity<EmployeeLinkedFile>, IStatusAssignable<IEnumEmployeeStatus.Types> {

    @Id
    @SequenceGenerator(name = SchemaSequenceConstantName.GEN_EMPLOYEE, sequenceName = SchemaSequenceConstantName.SEQ_EMPLOYEE, allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = SchemaSequenceConstantName.GEN_EMPLOYEE)
    @Column(name = SchemaColumnConstantName.C_ID, updatable = false, nullable = false)
    private Long id;

    @ColumnDefault("'" + TenantConstants.DEFAULT_TENANT_NAME + "'")
    @Column(name = SchemaColumnConstantName.C_TENANT,
            length = SchemaConstantSize.TENANT, updatable = false, nullable = false)
    private String tenant;

    @Criteria
    @Column(name = SchemaColumnConstantName.C_CODE,
            length = SchemaConstantSize.CODE, updatable = false, nullable = false)
    private String code;

    @Column(name = SchemaColumnConstantName.C_TITLE, length = 20)
    private String title;

    @Criteria
    @Column(name = SchemaColumnConstantName.C_FIRST_NAME, nullable = false, length = 50)
    private String firstName;

    @Criteria
    @Column(name = SchemaColumnConstantName.C_LAST_NAME, nullable = false, length = 50)
    private String lastName;

    @Column(name = SchemaColumnConstantName.C_EMAIL, length = 100)
    private String email;

    @Column(name = SchemaColumnConstantName.C_PHONE, length = 20)
    private String phone;

    @Criteria
    @Enumerated(EnumType.STRING)
    @Column(name = SchemaColumnConstantName.C_STATUS,
            length = IEnumEmployeeStatus.STR_ENUM_SIZE, nullable = false)
    private IEnumEmployeeStatus.Types status;

    @Criteria
    @Column(name = SchemaColumnConstantName.C_START_DATE)
    private LocalDate entryDate;

    @Criteria
    @Column(name = SchemaColumnConstantName.C_END_DATE)
    private LocalDate exitDate;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = SchemaColumnConstantName.C_SITE_ID,
            foreignKey = @ForeignKey(name = SchemaFkConstantName.FK_EMPLOYEE_REF_SITE))
    private Site site;

    @lombok.Builder.Default
    @ElementCollection
    @CollectionTable(name = SchemaTableConstantName.T_EMPLOYEE_SKILL,
            joinColumns = @JoinColumn(name = SchemaColumnConstantName.C_EMPLOYEE_ID,
                    foreignKey = @ForeignKey(name = SchemaFkConstantName.FK_EMPLOYEE_SKILL_REF_EMPLOYEE)))
    private List<EmployeeSkillAssignment> skills = new ArrayList<>();

    @lombok.Builder.Default
    @ElementCollection
    @CollectionTable(name = SchemaTableConstantName.T_EMPLOYEE_QUALIFICATION,
            joinColumns = @JoinColumn(name = SchemaColumnConstantName.C_EMPLOYEE_ID,
                    foreignKey = @ForeignKey(name = SchemaFkConstantName.FK_EMPLOYEE_QUALIFICATION_REF_EMPLOYEE)))
    private List<EmployeeQualificationAssignment> qualifications = new ArrayList<>();

    @lombok.Builder.Default
    @ElementCollection
    @CollectionTable(name = SchemaTableConstantName.T_EMPLOYEE_FORBIDDEN_MACHINE,
            joinColumns = @JoinColumn(name = SchemaColumnConstantName.C_EMPLOYEE_ID,
                    foreignKey = @ForeignKey(name = SchemaFkConstantName.FK_EMPLOYEE_FORBIDDEN_MACHINE_REF_EMPLOYEE)))
    @Column(name = SchemaColumnConstantName.C_MACHINE_ID, nullable = false)
    private List<Long> forbiddenMachineIds = new ArrayList<>();

    @lombok.Builder.Default
    @ElementCollection
    @CollectionTable(name = SchemaTableConstantName.T_EMPLOYEE_PROFILE_HISTORY,
            joinColumns = @JoinColumn(name = SchemaColumnConstantName.C_EMPLOYEE_ID,
                    foreignKey = @ForeignKey(name = SchemaFkConstantName.FK_EMPLOYEE_HISTORY_REF_EMPLOYEE)))
    @OrderColumn(name = SchemaColumnConstantName.C_ORDER_INDEX)
    private List<EmployeeProfileChange> profileHistory = new ArrayList<>();

    @Column(name = SchemaColumnConstantName.C_IMAGE_PATH)
    private String imagePath;

    @Column(name = SchemaColumnConstantName.C_FILE_NAME, table = SchemaTableConstantName.T_EMPLOYEE_FILE)
    private String fileName;

    @Column(name = SchemaColumnConstantName.C_ORIGINAL_FILE_NAME, table = SchemaTableConstantName.T_EMPLOYEE_FILE)
    private String originalFileName;

    @ColumnDefault("'NA'")
    @Column(name = SchemaColumnConstantName.C_PATH, table = SchemaTableConstantName.T_EMPLOYEE_FILE)
    private String path;

    @Column(name = SchemaColumnConstantName.C_EXTENSION, table = SchemaTableConstantName.T_EMPLOYEE_FILE)
    private String extension;

    @Column(name = SchemaColumnConstantName.C_TYPE, table = SchemaTableConstantName.T_EMPLOYEE_FILE)
    private String mimetype;

    @Column(name = ComSchemaColumnConstantName.C_CRC_16, table = SchemaTableConstantName.T_EMPLOYEE_FILE)
    private Long crc16;

    @Column(name = ComSchemaColumnConstantName.C_CRC_32, table = SchemaTableConstantName.T_EMPLOYEE_FILE)
    private Long crc32;

    @Column(name = ComSchemaColumnConstantName.C_SIZE, table = SchemaTableConstantName.T_EMPLOYEE_FILE)
    private Long size;

    @Column(name = ComSchemaColumnConstantName.C_VERSION, table = SchemaTableConstantName.T_EMPLOYEE_FILE)
    private Long version;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = ComSchemaColumnConstantName.C_TAG, table = SchemaTableConstantName.T_EMPLOYEE_FILE)
    private Map<String, String> tags;

    @Column(name = ComSchemaColumnConstantName.C_CATEGORY, table = SchemaTableConstantName.T_EMPLOYEE_FILE)
    private String fileCategory;

    @CreatedDate
    @Column(name = ComSchemaColumnConstantName.C_CREATE_DATE, table = SchemaTableConstantName.T_EMPLOYEE_FILE)
    private LocalDateTime fileCreateDate;

    @LastModifiedDate
    @Column(name = ComSchemaColumnConstantName.C_UPDATE_DATE, table = SchemaTableConstantName.T_EMPLOYEE_FILE)
    private LocalDateTime fileUpdateDate;

    @OneToMany(fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    @JoinColumn(
            name = SchemaColumnConstantName.C_EMPLOYEE,
            referencedColumnName = SchemaColumnConstantName.C_CODE,
            foreignKey = @ForeignKey(name = SchemaFkConstantName.FK_ADD_FILES_REF_EMPLOYEE)
    )
    private List<EmployeeLinkedFile> additionalFiles;

    @Transient
    private List<EmployeeTeamMembership> teamMemberships;

    public boolean isEligibleForPlanning(LocalDate planningDate) {
        return planningDate != null
                && (status == IEnumEmployeeStatus.Types.ACTIVE || status == IEnumEmployeeStatus.Types.PROBATION)
                && (entryDate == null || !planningDate.isBefore(entryDate))
                && (exitDate == null || !planningDate.isAfter(exitDate));
    }
}
