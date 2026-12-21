package eu.isygoit.repository;

import eu.isygoit.model.ScheduleLineRun;
import eu.isygoit.repository.tenancy.JpaPagingAndSortingTenantAssignableRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ScheduleLineRunRepository extends JpaPagingAndSortingTenantAssignableRepository<ScheduleLineRun, Long> {

    List<ScheduleLineRun> findByTenantIgnoreCaseAndScheduleId(String tenant, Long scheduleId);

    void deleteByTenantIgnoreCaseAndScheduleId(String tenant, Long scheduleId);
}
