package eu.isygoit.remote.workforce;

import eu.isygoit.api.ShiftTemplateServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;

/**
 * Read access to the Workforce shift-template objects ({@code GET /api/v1/private/shift-template/id/{id}}).
 */
@FeignClient(configuration = FeignConfig.class, name = "workforce-service",
        contextId = "aps-workforce-shift-template", path = "/api/v1/private/shift-template")
public interface ShiftTemplateFeignService extends ShiftTemplateServiceApi {

}
