package eu.isygoit.service.impl;

import eu.isygoit.remote.aps.ApsLineUsage;
import eu.isygoit.remote.aps.ApsProductionFeignService;
import eu.isygoit.remote.aps.ApsProductionModel;
import eu.isygoit.remote.aps.ApsProductionModelSummary;
import eu.isygoit.remote.aps.ApsUnavailableException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.function.Supplier;

/**
 * Reads the production data owned by the APS service. Every failure (service down, timeout, error status, empty body,
 * unsupported contract version) becomes an {@link ApsUnavailableException}: the caller decides whether the missing
 * production data blocks its operation.
 */
@Slf4j
@Service
public class ProductionModelClient {

    private final ApsProductionFeignService aps;

    public ProductionModelClient(ApsProductionFeignService aps) {
        this.aps = aps;
    }

    /**
     * @param siteId the site
     * @return the counters of the production data of the site
     * @throws ApsUnavailableException when APS cannot answer
     */
    public ApsProductionModelSummary summary(Long siteId) {
        return call("summary of site " + siteId, () -> aps.getSummary(siteId));
    }

    /**
     * @param siteId the site
     * @return the consistent snapshot of the production data of the site (active projects and lines)
     * @throws ApsUnavailableException when APS cannot answer or speaks an unsupported contract version
     */
    public ApsProductionModel snapshot(Long siteId) {
        ApsProductionModel model = call("snapshot of site " + siteId, () -> aps.getModel(siteId));
        if (model.getContractVersion() != ApsProductionModel.SUPPORTED_CONTRACT_VERSION) {
            throw new ApsUnavailableException("APS answers with the production contract version "
                    + model.getContractVersion() + " but this Workforce understands version "
                    + ApsProductionModel.SUPPORTED_CONTRACT_VERSION + ".", null);
        }
        return model;
    }

    /**
     * @param machineId the Workforce machine
     * @return the active production lines that use the machine (empty when none)
     * @throws ApsUnavailableException when APS cannot answer
     */
    public List<ApsLineUsage> machineUsage(Long machineId) {
        return call("use of machine " + machineId, () -> aps.getMachineUsage(machineId));
    }

    private <T> T call(String what, Supplier<ResponseEntity<T>> request) {
        try {
            ResponseEntity<T> response = request.get();
            if (response == null || response.getBody() == null) {
                throw new ApsUnavailableException("APS returned no data for the " + what + ".", null);
            }
            return response.getBody();
        } catch (ApsUnavailableException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            log.warn("APS request failed ({}): {}", what, exception.toString());
            throw new ApsUnavailableException("The APS service is unavailable (" + what + ").", exception);
        }
    }
}
