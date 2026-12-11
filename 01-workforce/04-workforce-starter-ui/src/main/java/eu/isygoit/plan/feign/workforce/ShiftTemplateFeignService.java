package eu.isygoit.plan.feign.workforce;

import eu.isygoit.api.ShiftTemplateServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;

@FeignClient(configuration = FeignConfig.class, name = "workforce-service",
        contextId = "workforce-shift-template", path = "/api/v1/private/shift-template")
public interface ShiftTemplateFeignService extends ShiftTemplateServiceApi {
}
