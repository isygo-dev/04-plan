package eu.isygoit.repository;
import eu.isygoit.model.EmployeePreference;
import eu.isygoit.repository.tenancy.JpaPagingAndSortingTenantAssignableRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;
@Repository
public interface EmployeePreferenceRepository extends JpaPagingAndSortingTenantAssignableRepository<EmployeePreference, Long> {
    Optional<EmployeePreference> findByTenantIgnoreCaseAndId(String tenant, Long id);
    List<EmployeePreference> findByTenantIgnoreCase(String tenant);
}
