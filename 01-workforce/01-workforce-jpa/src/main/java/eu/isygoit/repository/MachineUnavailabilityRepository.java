package eu.isygoit.repository;

import eu.isygoit.model.MachineUnavailability;
import eu.isygoit.repository.tenancy.JpaPagingAndSortingTenantAssignableRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface MachineUnavailabilityRepository
        extends JpaPagingAndSortingTenantAssignableRepository<MachineUnavailability, Long> {

    List<MachineUnavailability> findByTenantIgnoreCaseOrderByStartsAtAsc(String tenant);

    Optional<MachineUnavailability> findByTenantIgnoreCaseAndId(String tenant, Long id);
}
