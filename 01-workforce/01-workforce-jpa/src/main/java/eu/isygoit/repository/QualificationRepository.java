package eu.isygoit.repository;

import eu.isygoit.model.Qualification;
import eu.isygoit.repository.tenancy.JpaPagingAndSortingTenantAndCodeAssignableRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface QualificationRepository extends JpaPagingAndSortingTenantAndCodeAssignableRepository<Qualification, Long> {
    Optional<Qualification> findByTenantIgnoreCaseAndId(String tenant, Long id);
}
