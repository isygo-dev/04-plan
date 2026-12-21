package eu.isygoit.repository;

import eu.isygoit.model.ScheduleProductionActualSnapshot;
import eu.isygoit.repository.tenancy.JpaPagingAndSortingTenantAssignableRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ScheduleProductionActualSnapshotRepository
        extends JpaPagingAndSortingTenantAssignableRepository<ScheduleProductionActualSnapshot, Long> {

    List<ScheduleProductionActualSnapshot> findByTenantIgnoreCaseAndScheduleId(String tenant, Long scheduleId);

    void deleteByTenantIgnoreCaseAndScheduleId(String tenant, Long scheduleId);
}
