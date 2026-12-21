package eu.isygoit.service;

import eu.isygoit.com.rest.service.tenancy.ICrudTenantServiceOperations;
import eu.isygoit.model.OptimizationProfile;

import java.util.List;

public interface IOptimizationProfileService extends ICrudTenantServiceOperations<Long, OptimizationProfile> {
    List<OptimizationProfile> presets(String tenant);

    OptimizationProfile defaultProfile(String tenant);

    OptimizationProfile profile(String tenant, Long id);
}
