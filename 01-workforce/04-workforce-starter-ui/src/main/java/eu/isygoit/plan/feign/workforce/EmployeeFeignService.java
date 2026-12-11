package eu.isygoit.plan.feign.workforce;

import eu.isygoit.api.EmployeeFacadeServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.context.annotation.Profile;

/**
 * Feign client for the Employee module of the workforce service.
 * <p>
 * Mirrors {@link InstitutionFeignService} for consistency across the workforce domain.
 * Exposes the full facade surface: CRUD + Image + File + MultiFile.
 */

@FeignClient(
        configuration = FeignConfig.class,
        name = "workforce-service",
        contextId = "workforce-employee",
        path = "/api/v1/private/employee"
)
public interface EmployeeFeignService extends EmployeeFacadeServiceApi {
}