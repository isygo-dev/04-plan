package eu.isygoit.edyra.feign.maintenancesupply;

import eu.isygoit.api.PaymentServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.context.annotation.Profile;

@Profile("dev")
@FeignClient(
        configuration = FeignConfig.class,
        name = "edyra-maintenancesupply-service",
        contextId = "edyra-maintenancesupply-payment",
        path = "/api/v1/private/payment"
)
public interface PaymentFeignService extends PaymentServiceApi {
}