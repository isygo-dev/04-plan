package eu.isygoit.repository;

import eu.isygoit.model.Employee;
import eu.isygoit.repository.tenancy.JpaPagingAndSortingTenantAndCodeAssignableRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.Set;

@Repository
public interface EmployeeRepository extends JpaPagingAndSortingTenantAndCodeAssignableRepository<Employee, Long> {
    Optional<Employee> findByTenantIgnoreCaseAndId(String tenant, Long id);

    @EntityGraph(attributePaths = {"qualifications", "qualifications.qualification"})
    List<Employee> findByTenantIgnoreCaseAndIdIn(String tenant, Set<Long> ids);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Employee e where lower(e.tenant) = lower(:tenant) and e.id = :id")
    Optional<Employee> findForPreferenceUpdate(@Param("tenant") String tenant, @Param("id") Long id);
}
