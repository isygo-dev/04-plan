package eu.isygoit.plan.feign.workforce;

import eu.isygoit.api.SkillServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;

@FeignClient(
        configuration = FeignConfig.class,
        name = "workforce-service",
        contextId = "workforce-skill",
        path = "/api/v1/private/skill"
)
public interface SkillFeignService extends SkillServiceApi {
}
