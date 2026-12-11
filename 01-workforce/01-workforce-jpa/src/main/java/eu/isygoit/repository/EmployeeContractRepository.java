package eu.isygoit.repository;

import eu.isygoit.model.EmployeeContract;
import eu.isygoit.repository.tenancy.JpaPagingAndSortingTenantAndCodeAssignableRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface EmployeeContractRepository
        extends JpaPagingAndSortingTenantAndCodeAssignableRepository<EmployeeContract, Long> {
    Optional<EmployeeContract> findByTenantIgnoreCaseAndId(String tenant, Long id);
}
