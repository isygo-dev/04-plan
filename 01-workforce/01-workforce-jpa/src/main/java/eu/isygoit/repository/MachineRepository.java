package eu.isygoit.repository;

import eu.isygoit.model.Machine;
import eu.isygoit.repository.tenancy.JpaPagingAndSortingTenantAndCodeAssignableRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface MachineRepository extends JpaPagingAndSortingTenantAndCodeAssignableRepository<Machine, Long> {
    Optional<Machine> findByTenantIgnoreCaseAndId(String tenant, Long id);
}
