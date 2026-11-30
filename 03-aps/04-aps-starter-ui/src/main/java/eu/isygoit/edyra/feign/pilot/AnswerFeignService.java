package eu.isygoit.edyra.feign.aps;

import eu.isygoit.api.AnswerServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.context.annotation.Profile;

@Profile("dev")
@FeignClient(
        configuration = FeignConfig.class,
        name = "edyra-aps-service",
        contextId = "edyra-aps-answer",
        path = "/api/v1/private/survey-question-answer"
)
public interface AnswerFeignService extends AnswerServiceApi {
}