package eu.isygoit.model;

import eu.isygoit.annotation.Criteria;
import eu.isygoit.constants.TenantConstants;
import eu.isygoit.model.jakarta.AuditableEntity;
import eu.isygoit.model.schema.SchemaColumnConstantName;
import eu.isygoit.model.schema.SchemaConstantSize;
import eu.isygoit.model.schema.SchemaFkConstantName;
import eu.isygoit.model.schema.SchemaIndexConstantName;
import eu.isygoit.model.schema.SchemaSequenceConstantName;
import eu.isygoit.model.schema.SchemaTableConstantName;
import eu.isygoit.model.schema.SchemaUcConstantName;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import org.hibernate.annotations.ColumnDefault;
import org.hibernate.annotations.DynamicUpdate;

import java.util.ArrayList;
import java.util.List;

@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@DynamicUpdate
@Entity
@Table(
        name = SchemaTableConstantName.T_TEAM,
        uniqueConstraints = @UniqueConstraint(
                name = SchemaUcConstantName.UC_TEAM_TENANT_CODE,
                columnNames = {SchemaColumnConstantName.C_TENANT, SchemaColumnConstantName.C_CODE}
        ),
        indexes = {
                @Index(name = SchemaIndexConstantName.IDX_TEAM_TENANT,
                        columnList = SchemaColumnConstantName.C_TENANT),
                @Index(name = SchemaIndexConstantName.IDX_TEAM_SITE,
                        columnList = SchemaColumnConstantName.C_SITE_ID)
        }
)
public class Team extends AuditableEntity<Long> implements ITenantAssignable, ICodeAssignable {

    @Id
    @SequenceGenerator(name = SchemaSequenceConstantName.GEN_TEAM, sequenceName = SchemaSequenceConstantName.SEQ_TEAM, allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = SchemaSequenceConstantName.GEN_TEAM)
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

    @Criteria
    @Column(name = SchemaColumnConstantName.C_NAME, length = SchemaConstantSize.S_NAME, nullable = false)
    private String name;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = SchemaColumnConstantName.C_SITE_ID, nullable = false,
            foreignKey = @ForeignKey(name = SchemaFkConstantName.FK_TEAM_REF_SITE))
    private Site site;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = SchemaColumnConstantName.C_MANAGER_ID,
            foreignKey = @ForeignKey(name = SchemaFkConstantName.FK_TEAM_REF_MANAGER))
    private Employee manager;

    @Builder.Default
    @ElementCollection
    @CollectionTable(
            name = SchemaTableConstantName.T_TEAM_MEMBER,
            joinColumns = @JoinColumn(name = SchemaColumnConstantName.C_TEAM_ID,
                    foreignKey = @ForeignKey(name = SchemaFkConstantName.FK_TEAM_MEMBER_REF_TEAM)),
            uniqueConstraints = @UniqueConstraint(
                    name = SchemaUcConstantName.UC_TEAM_MEMBER_EMPLOYEE_START,
                    columnNames = {SchemaColumnConstantName.C_TEAM_ID,
                            SchemaColumnConstantName.C_EMPLOYEE_ID, SchemaColumnConstantName.C_START_DATE}
            )
    )
    @OrderColumn(name = SchemaColumnConstantName.C_ORDER_INDEX)
    private List<TeamMembership> members = new ArrayList<>();

    /**
     * Identifier of the production project (APS service) the team normally works for; used to spot staff lent to
     * another project. No foreign key: the project lives in another service.
     */
    @Column(name = SchemaColumnConstantName.C_HOME_PROJECT_ID)
    private Long homeProjectId;

    @Builder.Default
    @ColumnDefault("true")
    @Criteria
    @Column(name = SchemaColumnConstantName.C_ACTIVE, nullable = false)
    private Boolean active = true;
}
