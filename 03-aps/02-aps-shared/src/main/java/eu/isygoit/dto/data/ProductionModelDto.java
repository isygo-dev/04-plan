package eu.isygoit.dto.data;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Consistent snapshot of the production data of one site, read by the Workforce service when it builds a planning
 * request. It is fully denormalised (no further call is needed) and read in a single transaction. Only active projects
 * and active lines are included, with the open orders (planned or in progress). The lists of materials, deliveries,
 * flows, setup matrix and actuals are added by the lots that introduce those entities; {@code contractVersion} changes only when a field is removed or renamed.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProductionModelDto {

    public static final int CONTRACT_VERSION = 1;

    @Builder.Default
    private int contractVersion = CONTRACT_VERSION;
    private Instant generatedAt;
    /**
     * Changes whenever a project or a line of the site is created, modified or deactivated.
     */
    private String dataVersion;
    private Long siteId;

    @Builder.Default
    private List<ProjectDto> projects = new ArrayList<>();

    @Builder.Default
    private List<ProductionLineDto> lines = new ArrayList<>();

    @Builder.Default
    private List<ProductionOrderDto> orders = new ArrayList<>();

    @Builder.Default
    private List<MaterialDto> materials = new ArrayList<>();

    @Builder.Default
    private List<MaterialDeliveryDto> deliveries = new ArrayList<>();

    @Builder.Default
    private List<ProductionActualDto> actuals = new ArrayList<>();

    @Builder.Default
    private List<SetupMatrixEntryDto> setupMatrixEntries = new ArrayList<>();
}
