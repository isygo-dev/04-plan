package eu.isygoit.edyra.feign.maintenancesupply;

import eu.isygoit.api.ParentFacadeServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.context.annotation.Profile;

/**
 * Feign client for the Parent module of the edyra-maintenancesupply service.
 * <p>
 * Mirrors {@link InstitutionFeignService} for consistency across the maintenancesupply domain.
 * Exposes the full facade surface: CRUD + Image + File + MultiFile.
 */
@Profile("dev")
@FeignClient(
        configuration = FeignConfig.class,
        name = "edyra-maintenancesupply-service",
        contextId = "edyra-maintenancesupply-parent",
        path = "/api/v1/private/parent"
)
public interface ParentFeignService extends ParentFacadeServiceApi {
}