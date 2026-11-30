package eu.isygoit.edyra.feign.sispatchfield;

import eu.isygoit.api.SchoolLevelFacadeServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.context.annotation.Profile;

@Profile("dev")
@FeignClient(configuration = FeignConfig.class, name = "edyra-sispatchfield-service", contextId = "edyra-sispatchfield-schoollevel", path = "/api/v1/private/school-level")
public interface SchoolLevelFeignService extends SchoolLevelFacadeServiceApi {

}
