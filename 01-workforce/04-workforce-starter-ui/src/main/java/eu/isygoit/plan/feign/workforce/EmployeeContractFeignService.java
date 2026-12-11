package eu.isygoit.plan.feign.workforce;

import eu.isygoit.api.EmployeeContractServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;

@FeignClient(configuration = FeignConfig.class, name = "workforce-service",
        contextId = "workforce-employee-contract", path = "/api/v1/private/workforce/contracts")
public interface EmployeeContractFeignService extends EmployeeContractServiceApi {
}
