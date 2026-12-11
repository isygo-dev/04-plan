package eu.isygoit.repository;
import eu.isygoit.model.LeaveType;
import eu.isygoit.repository.tenancy.JpaPagingAndSortingTenantAndCodeAssignableRepository;
import org.springframework.stereotype.Repository;
import java.util.Optional;
@Repository
public interface LeaveTypeRepository extends JpaPagingAndSortingTenantAndCodeAssignableRepository<LeaveType, Long> {
    Optional<LeaveType> findByTenantIgnoreCaseAndId(String tenant, Long id);
}
