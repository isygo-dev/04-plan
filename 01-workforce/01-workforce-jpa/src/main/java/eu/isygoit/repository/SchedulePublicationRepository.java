package eu.isygoit.repository;

import eu.isygoit.model.SchedulePublication;
import eu.isygoit.repository.tenancy.JpaPagingAndSortingTenantAssignableRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SchedulePublicationRepository
        extends JpaPagingAndSortingTenantAssignableRepository<SchedulePublication, Long> {
    List<SchedulePublication> findByTenantIgnoreCaseAndScheduleIdOrderByVersionAsc(String tenant, Long scheduleId);

    void deleteByTenantIgnoreCaseAndScheduleId(String tenant, Long scheduleId);

    Optional<SchedulePublication> findFirstByTenantIgnoreCaseAndScheduleIdOrderByVersionDesc(String tenant,
                                                                                              Long scheduleId);
}
