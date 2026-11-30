package eu.isygoit.edyra.feign.sispatchfield;

import eu.isygoit.api.StaffFacadeServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.context.annotation.Profile;

/**
 * Feign client for the Staff module of the edyra-sispatchfield service.
 * <p>
 * Mirrors {@link InstitutionFeignService} for consistency across the sispatchfield domain.
 * Exposes the full facade surface: CRUD + Image + File + MultiFile.
 */
@Profile("dev")
@FeignClient(
        configuration = FeignConfig.class,
        name = "edyra-sispatchfield-service",
        contextId = "edyra-sispatchfield-staff",
        path = "/api/v1/private/staff"
)
public interface StaffFeignService extends StaffFacadeServiceApi {
}