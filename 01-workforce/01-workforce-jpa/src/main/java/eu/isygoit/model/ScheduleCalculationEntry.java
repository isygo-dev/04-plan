package eu.isygoit.model;

import eu.isygoit.model.schema.SchemaColumnConstantName;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * One Plan Core calculation submitted for a schedule. The history survives a new generation and a return to draft,
 * so that an earlier result can be imported again.
 */
@Data
@Embeddable
@NoArgsConstructor
@AllArgsConstructor
public class ScheduleCalculationEntry {

    @Column(name = SchemaColumnConstantName.C_PLAN_JOB_ID, nullable = false)
    private Long jobId;

    /** GENERATION, ROLLING_WINDOW, REOPTIMIZATION or SCENARIO. */
    @Column(name = SchemaColumnConstantName.C_CALCULATION_KIND, nullable = false, length = 20)
    private String kind;

    /** Strategy or scenario name, or the number of the rolling window. */
    @Column(name = SchemaColumnConstantName.C_CALCULATION_LABEL, length = 200)
    private String label;

    @Column(name = SchemaColumnConstantName.C_CALCULATION_SUBMITTED_AT, nullable = false)
    private Instant submittedAt;

    @Column(name = SchemaColumnConstantName.C_CALCULATION_IMPORTED_AT)
    private Instant importedAt;
}
