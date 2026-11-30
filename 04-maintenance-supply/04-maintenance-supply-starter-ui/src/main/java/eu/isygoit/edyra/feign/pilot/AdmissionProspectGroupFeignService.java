package eu.isygoit.edyra.feign.maintenancesupply;

import eu.isygoit.api.AdmissionProspectGroupServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.context.annotation.Profile;

@Profile("dev")
@FeignClient(
        configuration = FeignConfig.class,
        name = "edyra-maintenancesupply-service",
        contextId = "edyra-maintenancesupply-admission-prospect-group",
        path = "/api/v1/private/admission-prospect-group"
)
public interface AdmissionProspectGroupFeignService extends AdmissionProspectGroupServiceApi {
}
