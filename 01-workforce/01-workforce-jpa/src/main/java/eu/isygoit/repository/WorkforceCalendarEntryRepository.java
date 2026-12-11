package eu.isygoit.repository;
import eu.isygoit.model.WorkforceCalendarEntry;
import eu.isygoit.repository.tenancy.JpaPagingAndSortingTenantAssignableRepository;
import org.springframework.stereotype.Repository;
import java.util.Optional;
@Repository
public interface WorkforceCalendarEntryRepository extends JpaPagingAndSortingTenantAssignableRepository<WorkforceCalendarEntry, Long> {
    Optional<WorkforceCalendarEntry> findByTenantIgnoreCaseAndId(String tenant, Long id);
}
