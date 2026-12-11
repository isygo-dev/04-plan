package eu.isygoit.repository;
import eu.isygoit.model.EmployeeAvailabilityBlock;
import eu.isygoit.repository.tenancy.JpaPagingAndSortingTenantAssignableRepository;
import org.springframework.stereotype.Repository;
import java.util.Optional;
@Repository
public interface EmployeeAvailabilityBlockRepository extends JpaPagingAndSortingTenantAssignableRepository<EmployeeAvailabilityBlock, Long> {
    Optional<EmployeeAvailabilityBlock> findByTenantIgnoreCaseAndId(String tenant, Long id);
}
