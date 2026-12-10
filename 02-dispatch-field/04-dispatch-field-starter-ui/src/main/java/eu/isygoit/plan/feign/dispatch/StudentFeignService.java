package eu.isygoit.plan.feign.dispatch;

import eu.isygoit.api.StudentFacadeServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.context.annotation.Profile;

/**
 * Feign client for the Student module of the dispatch service.
 * <p>
 * Mirrors {@link InstitutionFeignService} for consistency across the dispatch domain.
 * Exposes the full facade surface: CRUD + Image + File + MultiFile.
 */

@FeignClient(
        configuration = FeignConfig.class,
        name = "dispatch-field-service",
        contextId = "dispatch-field-student",
        path = "/api/v1/private/student"
)
public interface StudentFeignService extends StudentFacadeServiceApi {
}