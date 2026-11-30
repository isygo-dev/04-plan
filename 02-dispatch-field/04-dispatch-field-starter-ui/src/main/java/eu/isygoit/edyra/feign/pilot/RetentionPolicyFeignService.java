package eu.isygoit.edyra.feign.sispatchfield;

import eu.isygoit.api.RetentionPolicyServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.context.annotation.Profile;

@Profile("dev")
@FeignClient(
        configuration = FeignConfig.class,
        name = "edyra-sispatchfield-service",
        contextId = "edyra-sispatchfield-retentionpolicy",
        path = "/api/v1/private/retention-policy"
)
public interface RetentionPolicyFeignService extends RetentionPolicyServiceApi {
}