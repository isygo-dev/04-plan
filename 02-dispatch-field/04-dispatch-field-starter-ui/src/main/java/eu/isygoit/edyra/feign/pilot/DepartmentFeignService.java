package eu.isygoit.edyra.feign.sispatchfield;

import eu.isygoit.api.DepartmentFacadeServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.context.annotation.Profile;

/**
 * Feign client for the Department module of the edyra-sispatchfield service.
 * <p>Mirrors {@link StudentFeignService} for consistency across the sispatchfield domain.
 * Exposes the full facade surface: CRUD + Image + File + MultiFile.
 */
@Profile("dev")
@FeignClient(
        configuration = FeignConfig.class,
        name = "edyra-sispatchfield-service",
        contextId = "edyra-sispatchfield-department",
        path = "/api/v1/private/department"
)
public interface DepartmentFeignService extends DepartmentFacadeServiceApi {
}