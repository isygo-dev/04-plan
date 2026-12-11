package eu.isygoit.repository;

import eu.isygoit.model.Team;
import eu.isygoit.repository.tenancy.JpaPagingAndSortingTenantAndCodeAssignableRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface TeamRepository extends JpaPagingAndSortingTenantAndCodeAssignableRepository<Team, Long> {
    Optional<Team> findByTenantIgnoreCaseAndId(String tenant, Long id);
}
