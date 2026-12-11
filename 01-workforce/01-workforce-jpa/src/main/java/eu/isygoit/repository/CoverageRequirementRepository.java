package eu.isygoit.repository;

import eu.isygoit.model.CoverageRequirement;
import eu.isygoit.repository.tenancy.JpaPagingAndSortingTenantAssignableRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CoverageRequirementRepository
        extends JpaPagingAndSortingTenantAssignableRepository<CoverageRequirement, Long> {
    Optional<CoverageRequirement> findByTenantIgnoreCaseAndId(String tenant, Long id);
    List<CoverageRequirement> findByTenantIgnoreCase(String tenant);
}
