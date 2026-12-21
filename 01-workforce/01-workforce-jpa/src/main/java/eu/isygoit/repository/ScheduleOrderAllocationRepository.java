package eu.isygoit.repository;

import eu.isygoit.model.ScheduleOrderAllocation;
import eu.isygoit.repository.tenancy.JpaPagingAndSortingTenantAssignableRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ScheduleOrderAllocationRepository
        extends JpaPagingAndSortingTenantAssignableRepository<ScheduleOrderAllocation, Long> {

    List<ScheduleOrderAllocation> findByTenantIgnoreCaseAndScheduleId(String tenant, Long scheduleId);

    void deleteByTenantIgnoreCaseAndScheduleId(String tenant, Long scheduleId);
}
