package eu.isygoit.edyra.feign.aps;

import eu.isygoit.api.ResourceServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.context.annotation.Profile;

@Profile("dev")
@FeignClient(configuration = FeignConfig.class, name = "edyra-aps-service", contextId = "edyra-aps-resource", path = "/api/v1/private/resource")
public interface ResourceFeignService extends ResourceServiceApi {

}
