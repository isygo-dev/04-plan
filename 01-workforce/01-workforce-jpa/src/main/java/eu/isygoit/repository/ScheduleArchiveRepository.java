package eu.isygoit.repository;

import eu.isygoit.model.ScheduleArchive;
import eu.isygoit.repository.tenancy.JpaPagingAndSortingTenantAssignableRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ScheduleArchiveRepository
        extends JpaPagingAndSortingTenantAssignableRepository<ScheduleArchive, Long> {
    List<ScheduleArchive> findByTenantIgnoreCaseOrderByArchivedAtDesc(String tenant);

    Optional<ScheduleArchive> findByTenantIgnoreCaseAndId(String tenant, Long id);
}
