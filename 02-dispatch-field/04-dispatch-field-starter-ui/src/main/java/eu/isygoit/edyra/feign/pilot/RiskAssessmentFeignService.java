package eu.isygoit.edyra.feign.sispatchfield;

import eu.isygoit.api.RiskAssessmentServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.context.annotation.Profile;

@Profile("dev")
@FeignClient(
        configuration = FeignConfig.class,
        name = "edyra-sispatchfield-service",
        contextId = "edyra-sispatchfield-riskassessment",
        path = "/api/v1/private/risk-assessment"
)
public interface RiskAssessmentFeignService extends RiskAssessmentServiceApi {
}