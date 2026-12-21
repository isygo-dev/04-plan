package eu.isygoit.repository;

import eu.isygoit.model.ScheduleProductionLineSnapshot;
import eu.isygoit.repository.tenancy.JpaPagingAndSortingTenantAssignableRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ScheduleProductionLineSnapshotRepository
        extends JpaPagingAndSortingTenantAssignableRepository<ScheduleProductionLineSnapshot, Long> {

    List<ScheduleProductionLineSnapshot> findByTenantIgnoreCaseAndScheduleId(String tenant, Long scheduleId);

    void deleteByTenantIgnoreCaseAndScheduleId(String tenant, Long scheduleId);
}
