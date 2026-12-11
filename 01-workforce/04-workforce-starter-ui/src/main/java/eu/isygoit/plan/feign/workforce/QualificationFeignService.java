package eu.isygoit.plan.feign.workforce;

import eu.isygoit.api.QualificationServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;

@FeignClient(
        configuration = FeignConfig.class,
        name = "workforce-service",
        contextId = "workforce-qualification",
        path = "/api/v1/private/qualification"
)
public interface QualificationFeignService extends QualificationServiceApi {
}
