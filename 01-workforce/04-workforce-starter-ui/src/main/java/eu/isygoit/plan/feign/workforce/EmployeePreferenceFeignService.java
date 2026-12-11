package eu.isygoit.plan.feign.workforce;
import eu.isygoit.api.EmployeePreferenceServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
@FeignClient(configuration = FeignConfig.class, name = "workforce-service", contextId = "workforce-preference", path = "/api/v1/private/employee-preference")
public interface EmployeePreferenceFeignService extends EmployeePreferenceServiceApi {}
