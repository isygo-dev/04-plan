package eu.isygoit.repository;
import eu.isygoit.model.LeaveRequest;
import eu.isygoit.repository.tenancy.JpaPagingAndSortingTenantAndCodeAssignableRepository;
import org.springframework.stereotype.Repository;
import java.util.Optional;
@Repository
public interface LeaveRequestRepository extends JpaPagingAndSortingTenantAndCodeAssignableRepository<LeaveRequest, Long> {
    Optional<LeaveRequest> findByTenantIgnoreCaseAndId(String tenant, Long id);
}
