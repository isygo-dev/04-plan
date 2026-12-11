package eu.isygoit.repository;

import eu.isygoit.model.RuleSet;
import eu.isygoit.repository.tenancy.JpaPagingAndSortingTenantAndCodeAssignableRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface RuleSetRepository extends JpaPagingAndSortingTenantAndCodeAssignableRepository<RuleSet, Long> {
    Optional<RuleSet> findByTenantIgnoreCaseAndId(String tenant, Long id);
}
