package eu.isygoit.repository;

import eu.isygoit.model.OptimizationProfile;
import eu.isygoit.repository.tenancy.JpaPagingAndSortingTenantAndCodeAssignableRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface OptimizationProfileRepository
        extends JpaPagingAndSortingTenantAndCodeAssignableRepository<OptimizationProfile, Long> {
    Optional<OptimizationProfile> findByTenantIgnoreCaseAndId(String tenant, Long id);

    Optional<OptimizationProfile> findByTenantIgnoreCaseAndDefaultProfileTrue(String tenant);

    Optional<OptimizationProfile> findByTenantIgnoreCaseAndPresetKey(String tenant, String presetKey);

    List<OptimizationProfile> findAllByTenantIgnoreCaseOrderByNameAsc(String tenant);

    boolean existsByTenantIgnoreCaseAndId(String tenant, Long id);
}
