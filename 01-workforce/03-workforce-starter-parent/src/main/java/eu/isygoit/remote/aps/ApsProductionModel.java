package eu.isygoit.remote.aps;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Consistent snapshot of the APS production data of a site, read when a schedule that includes production is built
 * (copy of the APS contract, {@code contractVersion} 1; unknown properties are ignored). Only active projects,
 * active lines and open orders are present.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class ApsProductionModel {

    /**
     * The contract version this copy understands.
     */
    public static final int SUPPORTED_CONTRACT_VERSION = 1;

    private int contractVersion;
    private Instant generatedAt;
    private String dataVersion;
    private Long siteId;
    private List<ApsProject> projects = new ArrayList<>();
    private List<ApsProductionLine> lines = new ArrayList<>();
    private List<ApsProductionOrder> orders = new ArrayList<>();
    private List<ApsMaterial> materials = new ArrayList<>();
    private List<ApsMaterialDelivery> deliveries = new ArrayList<>();
    private List<ApsProductionActual> actuals = new ArrayList<>();
    private List<ApsSetupMatrixEntry> setupMatrixEntries = new ArrayList<>();
}
