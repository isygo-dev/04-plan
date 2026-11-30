package eu.isygoit.edyra.feign.aps;

import eu.isygoit.api.ServiceFacadeServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.context.annotation.Profile;

/**
 * Feign client for the Service module of the edyra-aps service.
 * <p>Mirrors {@link StudentFeignService} for consistency across the aps domain.
 * Exposes the full facade surface: CRUD + Image + File + MultiFile.
 */
@Profile("dev")
@FeignClient(
        configuration = FeignConfig.class,
        name = "edyra-aps-service",
        contextId = "edyra-aps-service",
        path = "/api/v1/private/service"
)
public interface ServiceFeignService extends ServiceFacadeServiceApi {
}