package eu.isygoit.edyra.feign.sispatchfield;

import eu.isygoit.api.ServiceFacadeServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.context.annotation.Profile;

/**
 * Feign client for the Service module of the edyra-sispatchfield service.
 * <p>Mirrors {@link StudentFeignService} for consistency across the sispatchfield domain.
 * Exposes the full facade surface: CRUD + Image + File + MultiFile.
 */
@Profile("dev")
@FeignClient(
        configuration = FeignConfig.class,
        name = "edyra-sispatchfield-service",
        contextId = "edyra-sispatchfield-service",
        path = "/api/v1/private/service"
)
public interface ServiceFeignService extends ServiceFacadeServiceApi {
}