package eu.isygoit.plan.feign.workforce;

import eu.isygoit.api.RuleSetServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;

@FeignClient(configuration = FeignConfig.class, name = "workforce-service",
        contextId = "workforce-ruleset", path = "/api/v1/private/workforce/rule-sets")
public interface RuleSetFeignService extends RuleSetServiceApi {
}
