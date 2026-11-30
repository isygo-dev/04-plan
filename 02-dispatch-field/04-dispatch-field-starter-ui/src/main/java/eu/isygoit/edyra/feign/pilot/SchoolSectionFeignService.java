package eu.isygoit.edyra.feign.sispatchfield;

import eu.isygoit.api.SchoolSectionServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.context.annotation.Profile;

@Profile("dev")
@FeignClient(
        configuration = FeignConfig.class,
        name = "edyra-sispatchfield-service",
        contextId = "edyra-sispatchfield-school-section",
        path = "/api/v1/private/school-section"
)
public interface SchoolSectionFeignService extends SchoolSectionServiceApi {
}