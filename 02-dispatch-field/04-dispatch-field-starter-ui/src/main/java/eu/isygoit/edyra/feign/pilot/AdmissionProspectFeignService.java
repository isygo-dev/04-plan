package eu.isygoit.edyra.feign.sispatchfield;

import eu.isygoit.api.AdmissionProspectServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.context.annotation.Profile;

@Profile("dev")
@FeignClient(
        configuration = FeignConfig.class,
        name = "edyra-sispatchfield-service",
        contextId = "edyra-sispatchfield-admission-prospect",
        path = "/api/v1/private/admission-prospect"
)
public interface AdmissionProspectFeignService extends AdmissionProspectServiceApi {
}
