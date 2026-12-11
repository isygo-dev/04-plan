package eu.isygoit.repository;

import eu.isygoit.model.Site;
import eu.isygoit.repository.tenancy.JpaPagingAndSortingTenantAndCodeAssignableRepository;
import org.springframework.stereotype.Repository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

import java.util.Optional;

@Repository
public interface SiteRepository extends JpaPagingAndSortingTenantAndCodeAssignableRepository<Site, Long> {
    Optional<Site> findByTenantIgnoreCaseAndId(String tenant, Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Site s where lower(s.tenant) = lower(:tenant) and s.id = :id")
    Optional<Site> findForScheduleUpdate(@Param("tenant") String tenant, @Param("id") Long id);
}
