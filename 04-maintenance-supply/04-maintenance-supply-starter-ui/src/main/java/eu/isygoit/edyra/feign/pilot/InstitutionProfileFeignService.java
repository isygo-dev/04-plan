package eu.isygoit.edyra.feign.maintenancesupply;

import eu.isygoit.api.InstitutionProfileServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.context.annotation.Profile;

@Profile("dev")
@FeignClient(
        configuration = FeignConfig.class,
        name = "edyra-maintenancesupply-service",
        contextId = "edyra-maintenancesupply-institutionprofile",
        path = "/api/v1/private/institution-profile"
)
public interface InstitutionProfileFeignService extends InstitutionProfileServiceApi {
}