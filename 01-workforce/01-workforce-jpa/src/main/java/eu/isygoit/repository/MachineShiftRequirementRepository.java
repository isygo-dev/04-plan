package eu.isygoit.repository;

import eu.isygoit.model.MachineShiftRequirement;
import eu.isygoit.repository.tenancy.JpaPagingAndSortingTenantAssignableRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface MachineShiftRequirementRepository
        extends JpaPagingAndSortingTenantAssignableRepository<MachineShiftRequirement, Long> {
    Optional<MachineShiftRequirement> findByTenantIgnoreCaseAndId(String tenant, Long id);
    List<MachineShiftRequirement> findByTenantIgnoreCase(String tenant);
}
