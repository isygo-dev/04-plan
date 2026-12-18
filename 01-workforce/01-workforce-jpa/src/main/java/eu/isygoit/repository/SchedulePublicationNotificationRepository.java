package eu.isygoit.repository;

import eu.isygoit.model.SchedulePublicationNotification;
import eu.isygoit.repository.tenancy.JpaPagingAndSortingTenantAssignableRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SchedulePublicationNotificationRepository
        extends JpaPagingAndSortingTenantAssignableRepository<SchedulePublicationNotification, Long> {
    void deleteByTenantIgnoreCaseAndPublicationScheduleId(String tenant, Long scheduleId);

    List<SchedulePublicationNotification> findByTenantIgnoreCaseAndEmployeeIdOrderByCreatedAtDesc(
            String tenant, Long employeeId);

    Optional<SchedulePublicationNotification> findByTenantIgnoreCaseAndEmployeeIdAndId(
            String tenant, Long employeeId, Long id);
}
