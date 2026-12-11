package eu.isygoit.plan.feign.workforce;
import eu.isygoit.api.EmployeeAvailabilityBlockServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
@FeignClient(configuration = FeignConfig.class, name = "workforce-service", contextId = "workforce-availability-block", path = "/api/v1/private/employee-availability-block")
public interface EmployeeAvailabilityBlockFeignService extends EmployeeAvailabilityBlockServiceApi {}
