package eu.isygoit.plan.feign.aps;

import eu.isygoit.api.AnnexServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.context.annotation.Profile;


@FeignClient(configuration = FeignConfig.class, name = "aps-service", contextId = "aps-annex", path = "/api/v1/private/annex")
public interface AnnexFeignService extends AnnexServiceApi {

}
