package eu.isygoit.plan.feign.maintenance;

import eu.isygoit.api.StudentFacadeServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.context.annotation.Profile;

/**
 * Feign client for the Student module of the maintenance service.
 * <p>
 * Mirrors {@link InstitutionFeignService} for consistency across the maintenance domain.
 * Exposes the full facade surface: CRUD + Image + File + MultiFile.
 */

@FeignClient(
        configuration = FeignConfig.class,
        name = "maintenance-supply-service",
        contextId = "maintenance-supply-student",
        path = "/api/v1/private/student"
)
public interface StudentFeignService extends StudentFacadeServiceApi {
}