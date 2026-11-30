package eu.isygoit.edyra.feign.sispatchfield;

import eu.isygoit.api.CanteenReservationServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.context.annotation.Profile;

@Profile("dev")
@FeignClient(configuration = FeignConfig.class, name = "edyra-sispatchfield-service",
        contextId = "edyra-sispatchfield-canteen-reservation", path = "/api/v1/private/canteen-reservation")
public interface CanteenReservationFeignService extends CanteenReservationServiceApi {
}
