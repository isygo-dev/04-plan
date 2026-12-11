package eu.isygoit.repository;
import eu.isygoit.model.EmployeeAvailability;
import eu.isygoit.repository.tenancy.JpaPagingAndSortingTenantAssignableRepository;
import org.springframework.stereotype.Repository;
import java.util.Optional;
@Repository
public interface EmployeeAvailabilityRepository extends JpaPagingAndSortingTenantAssignableRepository<EmployeeAvailability, Long> {
    Optional<EmployeeAvailability> findByTenantIgnoreCaseAndId(String tenant, Long id);
}
