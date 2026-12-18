package eu.isygoit.repository;

import eu.isygoit.model.ScheduleAssignment;
import eu.isygoit.repository.tenancy.JpaPagingAndSortingTenantAssignableRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface ScheduleAssignmentRepository
        extends JpaPagingAndSortingTenantAssignableRepository<ScheduleAssignment, Long> {
    List<ScheduleAssignment> findByTenantIgnoreCaseAndScheduleId(String tenant, Long scheduleId);
    boolean existsByTenantIgnoreCaseAndScheduleIdAndSourceJobId(String tenant, Long scheduleId, Long sourceJobId);
    void deleteByTenantIgnoreCaseAndScheduleIdAndLockedFalse(String tenant, Long scheduleId);

    void deleteByTenantIgnoreCaseAndScheduleId(String tenant, Long scheduleId);
}
