package eu.isygoit.repository;

import eu.isygoit.model.ShiftTemplate;
import eu.isygoit.repository.tenancy.JpaPagingAndSortingTenantAssignableRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ShiftTemplateRepository extends JpaPagingAndSortingTenantAssignableRepository<ShiftTemplate, Long> {
    Optional<ShiftTemplate> findByTenantIgnoreCaseAndId(String tenant, Long id);
}
