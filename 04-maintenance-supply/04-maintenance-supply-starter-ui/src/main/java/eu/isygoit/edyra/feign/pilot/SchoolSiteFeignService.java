package eu.isygoit.edyra.feign.maintenancesupply;

import eu.isygoit.api.SchoolSiteServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.context.annotation.Profile;

@Profile("dev")
@FeignClient(configuration = FeignConfig.class, name = "edyra-maintenancesupply-service",
        contextId = "edyra-maintenancesupply-school-site", path = "/api/v1/private/school-site")
public interface SchoolSiteFeignService extends SchoolSiteServiceApi {
}
