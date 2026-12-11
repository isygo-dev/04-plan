package eu.isygoit.repository;

import eu.isygoit.model.ScheduleFinding;
import eu.isygoit.repository.tenancy.JpaPagingAndSortingTenantAssignableRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface ScheduleFindingRepository extends JpaPagingAndSortingTenantAssignableRepository<ScheduleFinding, Long> {
    List<ScheduleFinding> findByTenantIgnoreCaseAndScheduleId(String tenant, Long scheduleId);
    void deleteByTenantIgnoreCaseAndScheduleId(String tenant, Long scheduleId);
}
