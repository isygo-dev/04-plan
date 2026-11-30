package eu.isygoit.edyra.feign.maintenancesupply;

import eu.isygoit.api.RegulationServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.context.annotation.Profile;

@Profile("dev")
@FeignClient(configuration = FeignConfig.class, name = "edyra-maintenancesupply-service", contextId = "edyra-maintenancesupply-regulation", path = "/api/v1/private/regulation")
public interface RegulationFeignService extends RegulationServiceApi {

}
