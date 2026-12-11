package eu.isygoit.plan.feign.workforce;
import eu.isygoit.api.LeaveRequestServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
@FeignClient(configuration = FeignConfig.class, name = "workforce-service", contextId = "workforce-leave-request", path = "/api/v1/private/leave-request")
public interface LeaveRequestFeignService extends LeaveRequestServiceApi {}
