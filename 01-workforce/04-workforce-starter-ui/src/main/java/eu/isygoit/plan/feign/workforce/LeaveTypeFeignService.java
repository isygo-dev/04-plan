package eu.isygoit.plan.feign.workforce;
import eu.isygoit.api.LeaveTypeServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
@FeignClient(configuration = FeignConfig.class, name = "workforce-service", contextId = "workforce-leave-type", path = "/api/v1/private/leave-type")
public interface LeaveTypeFeignService extends LeaveTypeServiceApi {}
