package eu.isygoit.edyra.feign.aps;

import eu.isygoit.api.SurveyServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.context.annotation.Profile;

@Profile("dev")
@FeignClient(
        configuration = FeignConfig.class,
        name = "edyra-aps-service",
        contextId = "edyra-aps-survey",
        path = "/api/v1/private/survey"
)
public interface SurveyFeignService extends SurveyServiceApi {
}