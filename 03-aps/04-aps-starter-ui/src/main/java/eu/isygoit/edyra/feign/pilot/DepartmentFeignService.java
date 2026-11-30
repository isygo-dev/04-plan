package eu.isygoit.edyra.feign.aps;

import eu.isygoit.api.DepartmentFacadeServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.context.annotation.Profile;

/**
 * Feign client for the Department module of the edyra-aps service.
 * <p>Mirrors {@link StudentFeignService} for consistency across the aps domain.
 * Exposes the full facade surface: CRUD + Image + File + MultiFile.
 */
@Profile("dev")
@FeignClient(
        configuration = FeignConfig.class,
        name = "edyra-aps-service",
        contextId = "edyra-aps-department",
        path = "/api/v1/private/department"
)
public interface DepartmentFeignService extends DepartmentFacadeServiceApi {
}