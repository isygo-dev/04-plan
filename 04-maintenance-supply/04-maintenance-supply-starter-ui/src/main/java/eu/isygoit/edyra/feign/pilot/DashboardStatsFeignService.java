package eu.isygoit.edyra.feign.maintenancesupply;

import eu.isygoit.api.DashboardStatsServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.context.annotation.Profile;

@Profile("dev")
@FeignClient(
        configuration = FeignConfig.class,
        name = "edyra-maintenancesupply-service",
        contextId = "edyra-maintenancesupply-dashboard-stats",
        path = "/api/v1/private/dashboard/stats"
)
public interface DashboardStatsFeignService extends DashboardStatsServiceApi {
}