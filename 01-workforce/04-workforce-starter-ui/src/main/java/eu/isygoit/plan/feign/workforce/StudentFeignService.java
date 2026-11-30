package eu.isygoit.plan.feign.workforce;

import eu.isygoit.api.StudentFacadeServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.context.annotation.Profile;

/**
 * Feign client for the Student module of the workforce service.
 * <p>
 * Mirrors {@link InstitutionFeignService} for consistency across the workforce domain.
 * Exposes the full facade surface: CRUD + Image + File + MultiFile.
 */
@Profile("dev")
@FeignClient(
        configuration = FeignConfig.class,
        name = "workforce-service",
        contextId = "workforce-student",
        path = "/api/v1/private/student"
)
public interface StudentFeignService extends StudentFacadeServiceApi {
}