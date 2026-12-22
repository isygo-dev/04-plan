package eu.isygoit.repository;

import eu.isygoit.model.ScheduleMaterialReservation;
import eu.isygoit.repository.tenancy.JpaPagingAndSortingTenantAssignableRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ScheduleMaterialReservationRepository
        extends JpaPagingAndSortingTenantAssignableRepository<ScheduleMaterialReservation, Long> {

    List<ScheduleMaterialReservation> findByTenantIgnoreCaseAndScheduleIdOrderByReservationDateAsc(
            String tenant, Long scheduleId);

    Optional<ScheduleMaterialReservation> findByTenantIgnoreCaseAndId(String tenant, Long id);

    Optional<ScheduleMaterialReservation> findByTenantIgnoreCaseAndScheduleIdAndProjectIdAndMaterialIdAndReservationDate(
            String tenant, Long scheduleId, Long projectId, Long materialId, java.time.LocalDate reservationDate);
}
