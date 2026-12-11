package eu.isygoit.plan.feign.workforce;
import eu.isygoit.api.EmployeeAvailabilityServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
@FeignClient(configuration = FeignConfig.class, name = "workforce-service", contextId = "workforce-availability", path = "/api/v1/private/employee-availability")
public interface EmployeeAvailabilityFeignService extends EmployeeAvailabilityServiceApi {}
