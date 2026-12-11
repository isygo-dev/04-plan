package eu.isygoit.repository;

import eu.isygoit.model.Schedule;
import eu.isygoit.repository.tenancy.JpaPagingAndSortingTenantAndCodeAssignableRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface ScheduleRepository extends JpaPagingAndSortingTenantAndCodeAssignableRepository<Schedule, Long> {
    Optional<Schedule> findByTenantIgnoreCaseAndId(String tenant, Long id);
    List<Schedule> findByTenantIgnoreCase(String tenant);

    @Query("select s from Schedule s where lower(s.tenant) = lower(:tenant) and s.site.id = :siteId "
            + "and s.startDate <= :endDate and s.endDate >= :startDate")
    List<Schedule> findActiveOverlapping(@Param("tenant") String tenant, @Param("siteId") Long siteId,
                                         @Param("startDate") LocalDate startDate,
                                         @Param("endDate") LocalDate endDate);
}
