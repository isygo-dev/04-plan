package eu.isygoit.remote.workforce;

import eu.isygoit.api.SkillServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;

/**
 * Read access to the Workforce skill objects ({@code GET /api/v1/private/skill/id/{id}}).
 */
@FeignClient(configuration = FeignConfig.class, name = "workforce-service",
        contextId = "aps-workforce-skill", path = "/api/v1/private/skill")
public interface SkillFeignService extends SkillServiceApi {

}
